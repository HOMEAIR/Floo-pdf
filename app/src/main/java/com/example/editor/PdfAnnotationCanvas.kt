package com.example.editor

import android.graphics.Bitmap
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.NormalizedPoint
import com.example.core.database.ReaderColorFilterMode
import com.example.core.display.LocalRefreshRateBooster
import com.example.core.sound.PhysicalSoundEngine
import com.example.core.sound.WritingSoundType
import com.example.pdf.engine.PdfEngine
import com.example.pdf.engine.PositionedTextLine
import com.example.reader.curl.createReaderColorFilter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.random.Random

private data class LaserTrailPoint(
    val xNorm: Float,
    val yNorm: Float,
    val createdAtMs: Long
)

private data class EraserCrumb(
    var xNorm: Float,
    var yNorm: Float,
    var vx: Float,
    var vy: Float,
    val sizePx: Float,
    var angleDeg: Float,
    val spinVel: Float,
    val colorArgb: Int,
    val bornAtMs: Long,
    val lifeMs: Long = 760L
)

private fun pointToSegmentDistAspect(
    px: Float,
    py: Float,
    ax: Float,
    ay: Float,
    bx: Float,
    by: Float,
    aspectRatio: Float
): Float {
    val sx = aspectRatio
    val apx = (px - ax) * sx
    val apy = py - ay
    val abx = (bx - ax) * sx
    val aby = by - ay
    val abLenSq = abx * abx + aby * aby
    if (abLenSq <= 1e-9f) return hypot(apx, apy)
    val t = ((apx * abx + apy * aby) / abLenSq).coerceIn(0f, 1f)
    val cx = ax + (bx - ax) * t
    val cy = ay + (by - ay) * t
    return hypot((px - cx) * sx, py - cy)
}

/**
 * Physical Rubber Eraser Part-by-Part Stroke Splitter:
 * Densifies segments near the eraser sweep, rubs away ONLY points inside the rubber contact radius,
 * feathers edge pressure slightly ("aktu aktu kore mushe"), and returns surviving stroke fragments!
 * Returns Pair(wasModified, survivingFragments).
 */
private fun rubStrokeWithPhysicalEraser(
    ann: AnnotationEntity,
    segA: NormalizedPoint,
    segB: NormalizedPoint,
    radiusNormY: Float,
    aspectRatio: Float
): Pair<Boolean, List<AnnotationEntity>> {
    val tool = runCatching { AnnotationToolType.valueOf(ann.toolType) }.getOrNull()
        ?: return false to listOf(ann)

    val isSplittableStroke = tool in setOf(
        AnnotationToolType.PEN,
        AnnotationToolType.PENCIL,
        AnnotationToolType.HIGHLIGHTER,
        AnnotationToolType.MARKER,
        AnnotationToolType.UNDERLINE,
        AnnotationToolType.LINE,
        AnnotationToolType.ARROW,
        AnnotationToolType.RECTANGLE,
        AnnotationToolType.CIRCLE
    )
    if (!isSplittableStroke) return false to listOf(ann)

    val rawPts = ann.getPoints()
    if (rawPts.isEmpty()) return false to emptyList()

    // Fast AABB rejection for 120Hz zero-lag erasing across hundreds of strokes
    val radiusNormX = radiusNormY / aspectRatio.coerceAtLeast(0.35f)
    val padX = radiusNormX * 1.45f
    val padY = radiusNormY * 1.45f
    val sweepMinX = min(segA.x, segB.x) - padX
    val sweepMaxX = max(segA.x, segB.x) + padX
    val sweepMinY = min(segA.y, segB.y) - padY
    val sweepMaxY = max(segA.y, segB.y) + padY

    var annMinX = Float.MAX_VALUE
    var annMaxX = -Float.MAX_VALUE
    var annMinY = Float.MAX_VALUE
    var annMaxY = -Float.MAX_VALUE
    for (p in rawPts) {
        if (p.x < annMinX) annMinX = p.x
        if (p.x > annMaxX) annMaxX = p.x
        if (p.y < annMinY) annMinY = p.y
        if (p.y > annMaxY) annMaxY = p.y
    }
    if (annMaxX < sweepMinX || annMinX > sweepMaxX || annMaxY < sweepMinY || annMinY > sweepMaxY) {
        return false to listOf(ann)
    }

    // Expand geometric shapes (Rect / Circle) into perimeter polylines so user can erase any side part-by-part!
    val basePolyline: List<NormalizedPoint> = when {
        tool == AnnotationToolType.RECTANGLE && rawPts.size >= 2 -> {
            val l = min(rawPts.first().x, rawPts.last().x)
            val r = max(rawPts.first().x, rawPts.last().x)
            val t = min(rawPts.first().y, rawPts.last().y)
            val b = max(rawPts.first().y, rawPts.last().y)
            listOf(
                NormalizedPoint(l, t, 1f),
                NormalizedPoint(r, t, 1f),
                NormalizedPoint(r, b, 1f),
                NormalizedPoint(l, b, 1f),
                NormalizedPoint(l, t, 1f)
            )
        }
        tool == AnnotationToolType.CIRCLE && rawPts.size >= 2 -> {
            val l = min(rawPts.first().x, rawPts.last().x)
            val r = max(rawPts.first().x, rawPts.last().x)
            val t = min(rawPts.first().y, rawPts.last().y)
            val b = max(rawPts.first().y, rawPts.last().y)
            val cx = (l + r) * 0.5f
            val cy = (t + b) * 0.5f
            val rx = (r - l) * 0.5f
            val ry = (b - t) * 0.5f
            val steps = 44
            (0..steps).map { idx ->
                val ang = (2.0 * PI * idx) / steps
                NormalizedPoint(
                    (cx + rx * cos(ang).toFloat()).coerceIn(0.002f, 0.998f),
                    (cy + ry * sin(ang).toFloat()).coerceIn(0.002f, 0.998f),
                    1f
                )
            }
        }
        else -> rawPts
    }

    // Single dot stroke check
    if (basePolyline.size == 1) {
        val p = basePolyline.first()
        val d = pointToSegmentDistAspect(p.x, p.y, segA.x, segA.y, segB.x, segB.y, aspectRatio)
        return if (d <= radiusNormY) (true to emptyList()) else (false to listOf(ann))
    }

    // Densify any long segments (e.g. straight highlighters, straight lines, fast pen strokes) so we can cleanly punch a gap anywhere!
    val maxStep = (radiusNormY * 0.38f).coerceIn(0.0035f, 0.011f)
    val densePts = ArrayList<NormalizedPoint>(basePolyline.size + 24)
    densePts.add(basePolyline[0])
    for (i in 1 until basePolyline.size) {
        val prev = basePolyline[i - 1]
        val curr = basePolyline[i]
        val segLen = hypot((curr.x - prev.x) * aspectRatio, curr.y - prev.y)
        if (segLen > maxStep) {
            val steps = (segLen / maxStep).toInt().coerceIn(2, 64)
            for (s in 1..steps) {
                val frac = s.toFloat() / steps
                densePts.add(
                    NormalizedPoint(
                        x = prev.x + (curr.x - prev.x) * frac,
                        y = prev.y + (curr.y - prev.y) * frac,
                        pressure = prev.pressure + (curr.pressure - prev.pressure) * frac
                    )
                )
            }
        } else {
            densePts.add(curr)
        }
    }

    // Apply physical rubber contact: remove points inside core, softly feather pressure at rubber rim
    val coreRadius = radiusNormY * 0.92f
    val featherRadius = radiusNormY * 1.24f
    var anyErased = false
    val survivingRuns = mutableListOf<MutableList<NormalizedPoint>>()
    var currentRun = mutableListOf<NormalizedPoint>()

    for (pt in densePts) {
        val dist = pointToSegmentDistAspect(pt.x, pt.y, segA.x, segA.y, segB.x, segB.y, aspectRatio)
        if (dist <= coreRadius) {
            anyErased = true
            if (currentRun.isNotEmpty()) {
                survivingRuns.add(currentRun)
                currentRun = mutableListOf()
            }
        } else if (dist <= featherRadius) {
            // Subtle edge softening where rubber edge grazes the ink/graphite
            currentRun.add(pt.copy(pressure = (pt.pressure * 0.78f).coerceAtLeast(0.28f)))
        } else {
            currentRun.add(pt)
        }
    }
    if (currentRun.isNotEmpty()) {
        survivingRuns.add(currentRun)
    }

    if (!anyErased) return false to listOf(ann)

    val fragmentToolType = when (tool) {
        AnnotationToolType.RECTANGLE,
        AnnotationToolType.CIRCLE,
        AnnotationToolType.LINE,
        AnnotationToolType.ARROW -> AnnotationToolType.PEN.name
        else -> ann.toolType
    }

    val fragments = survivingRuns
        .filter { it.size >= 2 }
        .map { runPts ->
            ann.copy(
                id = 0L,
                toolType = fragmentToolType,
                pointsEncoded = NormalizedPoint.encodeList(runPts)
            )
        }
    return true to fragments
}

/**
 * Soft hyperbolic elastic rubber-band resistance (silky iOS-grade tension past edges & zoom limits).
 */
internal fun rubberBandResistance(overshoot: Float, maxStretch: Float): Float {
    if (overshoot == 0f || maxStretch <= 0f) return 0f
    val absOver = abs(overshoot)
    val damped = (maxStretch * absOver) / (absOver + maxStretch)
    return if (overshoot >= 0f) damped else -damped
}

/**
 * Interactive PDF Page, Zero-Quality-Drop Zoom Viewport Tile Renderer,
 * Butter-Smooth 120Hz Elastic Rubber-Band Pinch/Zoom Engine, and Modern Physics Annotation Canvas.
 *
 * Key Architecture Guarantees:
 * - Outer untransformed gesture container + inner draw-phase graphicsLayer reading Animatable.value
 *   => ZERO recompositions per frame during 120Hz pinch, pan, fling, or spring bounce-back!
 * - True focal-point (centroid) pinch zoom with silky elastic rubber-band below 1.0x and above 5.0x.
 * - Inertial pan fling with smooth edge bounce-back and focal double-tap zoom (1x -> 2.45x -> 4x -> 1x).
 * - Google Drive-style Vector Viewport Tile Rendering deferred until gesture settle so 120Hz frames stay locked.
 */
@Composable
fun PdfAnnotationCanvas(
    filePath: String,
    pageBitmap: Bitmap?,
    pageIndex: Int,
    documentId: Long,
    annotations: List<AnnotationEntity>,
    positionedTextLines: List<PositionedTextLine> = emptyList(),
    activeTool: AnnotationToolType,
    activeColorArgb: Int,
    activeStrokeWidth: Float,
    activeOpacity: Float,
    stylusOnlyPalmRejection: Boolean,
    colorFilterMode: ReaderColorFilterMode,
    zoomScale: Float,
    panOffset: Offset,
    onZoomPanChange: (Float, Offset) -> Unit,
    selectedAnnotationId: Long?,
    onSelectAnnotation: (AnnotationEntity?) -> Unit,
    onCommitAnnotation: (AnnotationEntity) -> Unit,
    onUpdateAnnotation: (AnnotationEntity) -> Unit,
    onEraseAnnotation: (Long) -> Unit,
    onPartialEraseBatch: (removedIds: List<Long>, replacementFragments: List<AnnotationEntity>) -> Unit = { _, _ -> },
    onRequestTextOrStickyDialog: (AnnotationToolType, NormalizedPoint) -> Unit,
    onTapTextLineToEdit: (PositionedTextLine) -> Unit = {},
    onTapCustomTextEdit: (NormalizedPoint) -> Unit = {},
    onPlaceStampAt: (NormalizedPoint) -> Unit = {},
    onPlaceSignatureAt: (NormalizedPoint) -> Unit = {},
    onCenterTap: () -> Unit,
    pdfEngine: PdfEngine,
    soundEngine: PhysicalSoundEngine,
    modifier: Modifier = Modifier,
    autoStraightHighlight: Boolean = true,
    autoShapeSnap: Boolean = false,
    autoCleanEnabled: Boolean = false,
    rulerOverlayVisible: Boolean = false,
    rulerAngleDeg: Float = 0f,
    laserPointerEnabled: Boolean = false,
    onCommitAutoCleanStroke: ((AnnotationEntity, List<TimedInkPoint>) -> Unit)? = null,
    isDoublePageSpread: Boolean = false,
    rightPageBitmap: Bitmap? = null,
    rightPageIndex: Int = -1,
    rightAnnotations: List<AnnotationEntity> = emptyList()
) {
    val scope = rememberCoroutineScope()
    val boostRefreshRate = LocalRefreshRateBooster.current

    // Latest callback / state references so pointerInput NEVER restarts mid-pinch!
    val latestAnnotations by rememberUpdatedState(annotations)
    val latestPositionedLines by rememberUpdatedState(positionedTextLines)
    val latestSelectedAnnotationId by rememberUpdatedState(selectedAnnotationId)
    val latestOnZoomPanChange by rememberUpdatedState(onZoomPanChange)
    val latestOnSelectAnnotation by rememberUpdatedState(onSelectAnnotation)
    val latestOnCommitAnnotation by rememberUpdatedState(onCommitAnnotation)
    val latestOnCommitAutoCleanStroke by rememberUpdatedState(onCommitAutoCleanStroke)
    val latestOnUpdateAnnotation by rememberUpdatedState(onUpdateAnnotation)
    val latestOnEraseAnnotation by rememberUpdatedState(onEraseAnnotation)
    val latestOnPartialEraseBatch by rememberUpdatedState(onPartialEraseBatch)
    val latestOnRequestTextOrSticky by rememberUpdatedState(onRequestTextOrStickyDialog)
    val latestOnTapTextLine by rememberUpdatedState(onTapTextLineToEdit)
    val latestOnTapCustomTextEdit by rememberUpdatedState(onTapCustomTextEdit)
    val latestOnPlaceStamp by rememberUpdatedState(onPlaceStampAt)
    val latestOnPlaceSignature by rememberUpdatedState(onPlaceSignatureAt)
    val latestOnCenterTap by rememberUpdatedState(onCenterTap)
    val latestBoostRefreshRate by rememberUpdatedState(boostRefreshRate)
    val latestAutoStraightHighlight by rememberUpdatedState(autoStraightHighlight)
    val latestAutoShapeSnap by rememberUpdatedState(autoShapeSnap)
    val latestAutoCleanEnabled by rememberUpdatedState(autoCleanEnabled)
    val latestRulerVisible by rememberUpdatedState(rulerOverlayVisible)
    val latestRulerAngleDeg by rememberUpdatedState(rulerAngleDeg)
    val latestLaserPointerEnabled by rememberUpdatedState(laserPointerEnabled)

    val livePoints = remember { mutableStateListOf<NormalizedPoint>() }
    var isDrawingLive by remember { mutableStateOf(false) }
    var liveToolOverride by remember { mutableStateOf<AnnotationToolType?>(null) }
    var liveCursorNorm by remember { mutableStateOf<NormalizedPoint?>(null) }
    // Local 120Hz drag preview so dragging text/notes/stamps NEVER writes to Room DB per frame!
    var draggingAnnotation by remember { mutableStateOf<AnnotationEntity?>(null) }

    // Physical Rubber Eraser 120Hz Live State + Tumbling Crumb Particles Physics!
    var erasingLiveAnnotations by remember(filePath, pageIndex) { mutableStateOf<List<AnnotationEntity>?>(null) }
    var isPhysicalErasing by remember { mutableStateOf(false) }
    var eraserCursorNorm by remember { mutableStateOf<NormalizedPoint?>(null) }
    var eraserTiltDeg by remember { mutableFloatStateOf(-22f) }
    var eraserRubVelocity by remember { mutableFloatStateOf(0f) }
    val eraserCrumbs = remember { mutableStateListOf<EraserCrumb>() }
    var eraserPhysicsTick by remember { mutableLongStateOf(0L) }

    // 60-120fps Physics Engine for Physical Rubber Eraser Shavings / Crumbs ("rubber er guro")
    LaunchedEffect(isPhysicalErasing, eraserCrumbs.isNotEmpty()) {
        var lastMs = System.currentTimeMillis()
        while (isPhysicalErasing || eraserCrumbs.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val dt = ((now - lastMs).coerceIn(8L, 34L)) / 1000f
            lastMs = now
            var idx = eraserCrumbs.size - 1
            while (idx >= 0) {
                val c = eraserCrumbs[idx]
                if (now - c.bornAtMs > c.lifeMs) {
                    eraserCrumbs.removeAt(idx)
                } else {
                    c.xNorm = (c.xNorm + c.vx * dt).coerceIn(0.005f, 0.995f)
                    c.yNorm = (c.yNorm + c.vy * dt).coerceIn(0.005f, 0.995f)
                    // Paper surface friction decelerates crumbs while gentle gravity pulls slightly down
                    c.vx *= 0.89f
                    c.vy = c.vy * 0.89f + 0.045f * dt
                    c.angleDeg += c.spinVel * dt
                }
                idx--
            }
            eraserPhysicsTick = now
            delay(16L)
        }
    }

    // Interactive Apple iPad / Samsung Notes Ruler center (normalized page coordinates)
    var rulerCenterXNorm by remember(filePath, pageIndex) { mutableFloatStateOf(0.50f) }
    var rulerCenterYNorm by remember(filePath, pageIndex) { mutableFloatStateOf(0.46f) }

    // Presentation Laser Pointer fading comet trail
    val laserTrail = remember { mutableStateListOf<LaserTrailPoint>() }
    var laserAnimTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(laserPointerEnabled, laserTrail.size) {
        while (laserTrail.isNotEmpty()) {
            val now = System.currentTimeMillis()
            laserTrail.removeAll { now - it.createdAtMs > 1050L }
            laserAnimTick = now
            delay(16L)
        }
    }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var pageRectLeft by remember { mutableFloatStateOf(0f) }
    var pageRectTop by remember { mutableFloatStateOf(0f) }
    var pageRectWidth by remember { mutableFloatStateOf(1f) }
    var pageRectHeight by remember { mutableFloatStateOf(1f) }

    // 120Hz Draw-Phase Animatables for Butter Rubber-Band Zoom & Pan
    val scaleAnim = remember(filePath, pageIndex) { Animatable(zoomScale.coerceIn(1f, 5f)) }
    val panXAnim = remember(filePath, pageIndex) { Animatable(panOffset.x) }
    val panYAnim = remember(filePath, pageIndex) { Animatable(panOffset.y) }

    var isGestureActive by remember(filePath, pageIndex) { mutableStateOf(false) }
    var settledScale by remember(filePath, pageIndex) { mutableFloatStateOf(zoomScale.coerceIn(1f, 5f)) }
    var settledPan by remember(filePath, pageIndex) { mutableStateOf(panOffset) }
    var settleAnimJob by remember(filePath, pageIndex) { mutableStateOf<Job?>(null) }
    var lastInternalSyncScale by remember(filePath, pageIndex) { mutableFloatStateOf(zoomScale.coerceIn(1f, 5f)) }
    var lastInternalSyncPan by remember(filePath, pageIndex) { mutableStateOf(panOffset) }

    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapPos by remember { mutableStateOf(Offset.Zero) }
    var pendingSingleTapJob by remember { mutableStateOf<Job?>(null) }

    // Google Drive-style high-DPI zoomed viewport vector tile state (Left page + Right spread page!)
    var zoomTileBitmap by remember(filePath, pageIndex, isDoublePageSpread) { mutableStateOf<Bitmap?>(null) }
    var zoomTileNormRect by remember(filePath, pageIndex, isDoublePageSpread) { mutableStateOf<RectF?>(null) }
    var rightZoomTileBitmap by remember(filePath, rightPageIndex, isDoublePageSpread) { mutableStateOf<Bitmap?>(null) }
    var rightZoomTileNormRect by remember(filePath, rightPageIndex, isDoublePageSpread) { mutableStateOf<RectF?>(null) }

    val colorFilter = remember(colorFilterMode) {
        createReaderColorFilter(colorFilterMode)
    }

    val minZoom = 1.0f
    val maxZoom = 5.0f

    fun computeMaxPan(scale: Float): Pair<Float, Float> {
        if (scale <= 1.005f || canvasSize.width <= 0 || canvasSize.height <= 0) return 0f to 0f
        val scaledPageW = pageRectWidth * scale
        val scaledPageH = pageRectHeight * scale
        val maxX = max(0f, (scaledPageW - canvasSize.width) * 0.5f + canvasSize.width * 0.04f)
        val maxY = max(0f, (scaledPageH - canvasSize.height) * 0.5f + canvasSize.height * 0.04f)
        return maxX to maxY
    }

    fun applyScaleRubberBand(rawScale: Float): Float {
        return when {
            rawScale < minZoom -> minZoom - rubberBandResistance(minZoom - rawScale, 0.28f)
            rawScale > maxZoom -> maxZoom + rubberBandResistance(rawScale - maxZoom, 0.90f)
            else -> rawScale
        }
    }

    fun applyPanRubberBand(rawPan: Float, limit: Float, maxStretch: Float): Float {
        return when {
            rawPan > limit -> limit + rubberBandResistance(rawPan - limit, maxStretch)
            rawPan < -limit -> -limit - rubberBandResistance(-limit - rawPan, maxStretch)
            else -> rawPan
        }
    }

    fun syncSettledTransform(scale: Float, panX: Float, panY: Float) {
        val cleanScale = scale.coerceIn(minZoom, maxZoom)
        val cleanPan = if (cleanScale <= 1.02f) Offset.Zero else Offset(panX, panY)
        settledScale = cleanScale
        settledPan = cleanPan
        lastInternalSyncScale = cleanScale
        lastInternalSyncPan = cleanPan
        latestOnZoomPanChange(cleanScale, cleanPan)
    }

    // Smoothly spring-animate whenever external controls (+, -, % reset pill, or 3D book zoom handoff) update zoomScale/panOffset
    LaunchedEffect(zoomScale, panOffset) {
        val extScaleDiff = abs(zoomScale - lastInternalSyncScale)
        val extPanDiff = hypot(panOffset.x - lastInternalSyncPan.x, panOffset.y - lastInternalSyncPan.y)
        if (!isGestureActive && (extScaleDiff > 0.015f || extPanDiff > 2f)) {
            latestBoostRefreshRate()
            settleAnimJob?.cancel()
            val targetS = zoomScale.coerceIn(minZoom, maxZoom)
            val (mx, my) = computeMaxPan(targetS)
            val targetPx = if (targetS <= 1.02f) 0f else panOffset.x.coerceIn(-mx, mx)
            val targetPy = if (targetS <= 1.02f) 0f else panOffset.y.coerceIn(-my, my)
            val butterSpring = spring<Float>(dampingRatio = 0.80f, stiffness = 320f)
            settleAnimJob = scope.launch {
                val j1 = launch { scaleAnim.animateTo(targetS, butterSpring) }
                val j2 = launch { panXAnim.animateTo(targetPx, butterSpring) }
                val j3 = launch { panYAnim.animateTo(targetPy, butterSpring) }
                j1.join()
                j2.join()
                j3.join()
                settledScale = targetS
                settledPan = Offset(targetPx, targetPy)
                lastInternalSyncScale = targetS
                lastInternalSyncPan = Offset(targetPx, targetPy)
            }
        }
    }

    // Re-render razor-sharp native PDF vector tile for the exact visible zoomed area ONLY after gesture settles
    LaunchedEffect(
        filePath,
        pageIndex,
        rightPageIndex,
        isDoublePageSpread,
        rightPageBitmap,
        settledScale,
        settledPan,
        isGestureActive,
        canvasSize,
        pageRectWidth,
        pageRectHeight
    ) {
        if (isGestureActive) return@LaunchedEffect
        if (settledScale <= 1.25f || canvasSize.width <= 0 || pageRectWidth <= 10f) {
            zoomTileBitmap = null
            zoomTileNormRect = null
            rightZoomTileBitmap = null
            rightZoomTileNormRect = null
            return@LaunchedEffect
        }
        delay(105L)
        if (isGestureActive) return@LaunchedEffect

        val cx = canvasSize.width * 0.5f
        val cy = canvasSize.height * 0.5f

        fun screenToUnscaled(sx: Float, sy: Float): Pair<Float, Float> {
            val ux = (sx - settledPan.x - cx) / settledScale + cx
            val uy = (sy - settledPan.y - cy) / settledScale + cy
            return Pair(ux, uy)
        }

        val (uLeft, uTop) = screenToUnscaled(0f, 0f)
        val (uRight, uBottom) = screenToUnscaled(canvasSize.width.toFloat(), canvasSize.height.toFloat())
        val activeSpread = isDoublePageSpread && rightPageBitmap != null && !rightPageBitmap.isRecycled && rightPageIndex >= 0

        if (activeSpread) {
            val singleW = pageRectWidth * 0.5f
            val nTop = ((uTop - pageRectTop) / pageRectHeight).coerceIn(0f, 0.95f)
            val nBottom = ((uBottom - pageRectTop) / pageRectHeight).coerceIn(nTop + 0.05f, 1f)

            // Left page visible region
            val lLeft = ((uLeft - pageRectLeft) / singleW).coerceIn(0f, 1f)
            val lRight = ((uRight - pageRectLeft) / singleW).coerceIn(0f, 1f)
            if (lRight - lLeft > 0.04f) {
                val rectL = RectF(lLeft, nTop, lRight, nBottom)
                val tileW = ((lRight - lLeft) * singleW * settledScale).toInt().coerceIn(480, 1800)
                val tileH = ((nBottom - nTop) * pageRectHeight * settledScale).toInt().coerceIn(480, 2200)
                val crispL = pdfEngine.renderZoomedViewportTile(filePath, pageIndex, rectL, tileW, tileH)
                if (crispL != null) {
                    zoomTileBitmap = crispL
                    zoomTileNormRect = rectL
                }
            } else {
                zoomTileBitmap = null
                zoomTileNormRect = null
            }

            // Right page visible region
            val rightOriginX = pageRectLeft + singleW
            val rLeft = ((uLeft - rightOriginX) / singleW).coerceIn(0f, 1f)
            val rRight = ((uRight - rightOriginX) / singleW).coerceIn(0f, 1f)
            if (rRight - rLeft > 0.04f) {
                val rectR = RectF(rLeft, nTop, rRight, nBottom)
                val tileW = ((rRight - rLeft) * singleW * settledScale).toInt().coerceIn(480, 1800)
                val tileH = ((nBottom - nTop) * pageRectHeight * settledScale).toInt().coerceIn(480, 2200)
                val crispR = pdfEngine.renderZoomedViewportTile(filePath, rightPageIndex, rectR, tileW, tileH)
                if (crispR != null) {
                    rightZoomTileBitmap = crispR
                    rightZoomTileNormRect = rectR
                }
            } else {
                rightZoomTileBitmap = null
                rightZoomTileNormRect = null
            }
        } else {
            rightZoomTileBitmap = null
            rightZoomTileNormRect = null

            val nLeft = ((uLeft - pageRectLeft) / pageRectWidth).coerceIn(0f, 0.95f)
            val nTop = ((uTop - pageRectTop) / pageRectHeight).coerceIn(0f, 0.95f)
            val nRight = ((uRight - pageRectLeft) / pageRectWidth).coerceIn(nLeft + 0.05f, 1f)
            val nBottom = ((uBottom - pageRectTop) / pageRectHeight).coerceIn(nTop + 0.05f, 1f)

            val visibleNormRect = RectF(nLeft, nTop, nRight, nBottom)
            val tileW = ((nRight - nLeft) * pageRectWidth * settledScale).toInt().coerceIn(512, 2048)
            val tileH = ((nBottom - nTop) * pageRectHeight * settledScale).toInt().coerceIn(512, 2400)

            val crispTile = pdfEngine.renderZoomedViewportTile(
                filePath = filePath,
                pageIndex = pageIndex,
                normRect = visibleNormRect,
                tileWidthPx = tileW,
                tileHeightPx = tileH
            )
            if (crispTile != null) {
                zoomTileBitmap = crispTile
                zoomTileNormRect = visibleNormRect
            }
        }
    }

    // Invert live graphicsLayer transform so drawing, tapping, and text editing stay pinpoint accurate at any zoom
    fun screenToNormalizedPage(screenPos: Offset): NormalizedPoint {
        val cx = canvasSize.width * 0.5f
        val cy = canvasSize.height * 0.5f
        val s = scaleAnim.value.coerceAtLeast(0.05f)
        val unscaledX = (screenPos.x - panXAnim.value - cx) / s + cx
        val unscaledY = (screenPos.y - panYAnim.value - cy) / s + cy
        val nx = ((unscaledX - pageRectLeft) / pageRectWidth.coerceAtLeast(1f)).coerceIn(0.005f, 0.995f)
        val ny = ((unscaledY - pageRectTop) / pageRectHeight.coerceAtLeast(1f)).coerceIn(0.005f, 0.995f)
        return NormalizedPoint(nx, ny, 1.0f)
    }

    fun findHitAnnotation(normPt: NormalizedPoint, hitRadiusNorm: Float = 0.045f): AnnotationEntity? {
        return latestAnnotations.asReversed().firstOrNull { ann ->
            val pts = ann.getPoints()
            if (pts.isEmpty()) return@firstOrNull false
            val extraW = when (ann.toolType) {
                AnnotationToolType.STAMP.name, AnnotationToolType.SIGNATURE.name -> 0.16f * ann.scaleFactor
                AnnotationToolType.TEXT.name -> 0.62f * ann.scaleFactor
                AnnotationToolType.STICKY_NOTE.name -> 0.22f * ann.scaleFactor
                else -> 0f
            }
            val extraH = when (ann.toolType) {
                AnnotationToolType.STAMP.name, AnnotationToolType.SIGNATURE.name -> 0.08f * ann.scaleFactor
                AnnotationToolType.TEXT.name -> 0.06f * ann.scaleFactor
                AnnotationToolType.STICKY_NOTE.name -> 0.12f * ann.scaleFactor
                else -> 0f
            }
            val minX = pts.minOf { it.x } - hitRadiusNorm - (if (ann.toolType == AnnotationToolType.STAMP.name || ann.toolType == AnnotationToolType.SIGNATURE.name) extraW else 0f)
            val maxX = pts.maxOf { it.x } + hitRadiusNorm + extraW
            val minY = pts.minOf { it.y } - hitRadiusNorm - (if (ann.toolType == AnnotationToolType.STAMP.name || ann.toolType == AnnotationToolType.SIGNATURE.name) extraH else 0f)
            val maxY = pts.maxOf { it.y } + hitRadiusNorm + extraH
            normPt.x in minX..maxX && normPt.y in minY..maxY
        }
    }

    fun findHitTextLine(normPt: NormalizedPoint): PositionedTextLine? {
        return latestPositionedLines.firstOrNull { line ->
            val padX = 0.015f
            val padY = 0.012f
            normPt.x in (line.leftNorm - padX)..(line.rightNorm + padX) &&
                normPt.y in (line.topNorm - padY)..(line.bottomNorm + padY)
        }
    }

    fun launchButterSettle(
        velocityX: Float = 0f,
        velocityY: Float = 0f,
        allowFling: Boolean = false
    ) {
        settleAnimJob?.cancel()
        settleAnimJob = scope.launch {
            latestBoostRefreshRate()
            val currentS = scaleAnim.value
            val targetS = when {
                currentS < 1.045f -> 1.0f
                currentS > maxZoom -> maxZoom
                else -> currentS
            }
            val (maxPx, maxPy) = computeMaxPan(targetS)
            val rubberSpring = spring<Float>(
                dampingRatio = 0.78f,
                stiffness = 340f
            )

            if (targetS <= 1.005f) {
                // Elastic rubber snap-back to crisp 100% centered fit
                val j1 = launch { scaleAnim.animateTo(1.0f, rubberSpring) }
                val j2 = launch { panXAnim.animateTo(0f, rubberSpring) }
                val j3 = launch { panYAnim.animateTo(0f, rubberSpring) }
                j1.join()
                j2.join()
                j3.join()
                isGestureActive = false
                syncSettledTransform(1.0f, 0f, 0f)
                return@launch
            }

            // Spring scale back if over-zoomed beyond 5.0x
            val scaleJob = if (abs(currentS - targetS) > 0.002f) {
                launch { scaleAnim.animateTo(targetS, rubberSpring) }
            } else null

            // Inertial decay fling on X & Y with silky rubber edge bounce-back
            val decay = exponentialDecay<Float>(frictionMultiplier = 1.65f)
            val panXJob = launch {
                if (allowFling && abs(velocityX) > 120f && panXAnim.value in -maxPx..maxPx) {
                    val overscrollMargin = canvasSize.width * 0.14f
                    panXAnim.updateBounds(
                        lowerBound = -maxPx - overscrollMargin,
                        upperBound = maxPx + overscrollMargin
                    )
                    panXAnim.animateDecay(velocityX, decay)
                    panXAnim.updateBounds(lowerBound = null, upperBound = null)
                }
                val clampedX = panXAnim.value.coerceIn(-maxPx, maxPx)
                if (abs(panXAnim.value - clampedX) > 0.5f) {
                    panXAnim.animateTo(clampedX, rubberSpring)
                }
            }
            val panYJob = launch {
                if (allowFling && abs(velocityY) > 120f && panYAnim.value in -maxPy..maxPy) {
                    val overscrollMargin = canvasSize.height * 0.14f
                    panYAnim.updateBounds(
                        lowerBound = -maxPy - overscrollMargin,
                        upperBound = maxPy + overscrollMargin
                    )
                    panYAnim.animateDecay(velocityY, decay)
                    panYAnim.updateBounds(lowerBound = null, upperBound = null)
                }
                val clampedY = panYAnim.value.coerceIn(-maxPy, maxPy)
                if (abs(panYAnim.value - clampedY) > 0.5f) {
                    panYAnim.animateTo(clampedY, rubberSpring)
                }
            }

            scaleJob?.join()
            panXJob.join()
            panYJob.join()

            isGestureActive = false
            syncSettledTransform(scaleAnim.value, panXAnim.value, panYAnim.value)
        }
    }

    // Ruler coordinate math helpers (in page-space pixels so 0°/30°/45°/90° angles are geometrically exact)
    fun rulerLocalCoordsPx(normPt: NormalizedPoint): Pair<Float, Float> {
        val px = normPt.x * pageRectWidth
        val py = normPt.y * pageRectHeight
        val rcx = rulerCenterXNorm * pageRectWidth
        val rcy = rulerCenterYNorm * pageRectHeight
        val rad = Math.toRadians(latestRulerAngleDeg.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val dx = px - rcx
        val dy = py - rcy
        val along = dx * cosA + dy * sinA
        val perp = -dx * sinA + dy * cosA
        return along to perp
    }

    fun projectOntoRulerTopEdge(normPt: NormalizedPoint): NormalizedPoint {
        val (along, _) = rulerLocalCoordsPx(normPt)
        val rulerHalfThicknessPx = (pageRectWidth * 0.044f).coerceIn(22f, 44f)
        val rcx = rulerCenterXNorm * pageRectWidth
        val rcy = rulerCenterYNorm * pageRectHeight
        val rad = Math.toRadians(latestRulerAngleDeg.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        // Top edge sits at perp = -rulerHalfThicknessPx
        val snapPx = rcx + along * cosA - (-rulerHalfThicknessPx) * sinA
        val snapPy = rcy + along * sinA + (-rulerHalfThicknessPx) * cosA
        return normPt.copy(
            x = (snapPx / pageRectWidth.coerceAtLeast(1f)).coerceIn(0.005f, 0.995f),
            y = (snapPy / pageRectHeight.coerceAtLeast(1f)).coerceIn(0.005f, 0.995f)
        )
    }

    val gestureModifier = if (laserPointerEnabled) {
        // Presentation Laser Pointer mode: glowing fading comet trail without leaving permanent ink
        Modifier.pointerInput(filePath, pageIndex, laserPointerEnabled) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                latestBoostRefreshRate()
                val startNorm = screenToNormalizedPage(down.position)
                laserTrail.add(LaserTrailPoint(startNorm.x, startNorm.y, System.currentTimeMillis()))
                while (true) {
                    val event = awaitPointerEvent()
                    val active = event.changes.filter { it.pressed }
                    if (active.isEmpty()) {
                        event.changes.forEach { it.consume() }
                        break
                    }
                    val ch = active.first()
                    ch.consume()
                    latestBoostRefreshRate()
                    val n = screenToNormalizedPage(ch.position)
                    laserTrail.add(LaserTrailPoint(n.x, n.y, System.currentTimeMillis()))
                    if (laserTrail.size > 90) laserTrail.removeAt(0)
                }
            }
        }
    } else if (activeTool == AnnotationToolType.NONE) {
        // Unified zero-jank 120Hz Butter Rubber-Band Pinch + Pan + Fling + Focal Double-Tap Gesture Engine
        Modifier.pointerInput(filePath, pageIndex, activeTool) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                settleAnimJob?.cancel()

                val startPos = down.position
                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, down.position)

                // Direct Drag-to-Move for any currently selected Text / Auto-Clean Line / Note / Stamp / Signature!
                val currentSelId = latestSelectedAnnotationId
                if (currentSelId != null && !isDoublePageSpread) {
                    val startNorm = screenToNormalizedPage(startPos)
                    val hitSelected = findHitAnnotation(startNorm, 0.045f)?.takeIf { it.id == currentSelId }
                    if (hitSelected != null) {
                        var prevNorm = startNorm
                        var movedAnn: AnnotationEntity = hitSelected
                        var didDragSelected = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val active = event.changes.filter { it.pressed }
                            if (active.isEmpty()) {
                                if (didDragSelected) event.changes.forEach { it.consume() }
                                break
                            }
                            if (active.size >= 2) break
                            val ch = active.first()
                            val movePx = hypot(ch.position.x - startPos.x, ch.position.y - startPos.y)
                            if (!didDragSelected && movePx > 10f) {
                                didDragSelected = true
                            }
                            if (didDragSelected) {
                                ch.consume()
                                latestBoostRefreshRate()
                                val currNorm = screenToNormalizedPage(ch.position)
                                val dnx = currNorm.x - prevNorm.x
                                val dny = currNorm.y - prevNorm.y
                                prevNorm = currNorm
                                val shiftedPts = movedAnn.getPoints().map { pt ->
                                    pt.copy(
                                        x = (pt.x + dnx).coerceIn(0.01f, 0.99f),
                                        y = (pt.y + dny).coerceIn(0.01f, 0.99f)
                                    )
                                }
                                movedAnn = movedAnn.copy(pointsEncoded = NormalizedPoint.encodeList(shiftedPts))
                                draggingAnnotation = movedAnn
                            }
                        }
                        if (didDragSelected) {
                            draggingAnnotation = null
                            latestOnUpdateAnnotation(movedAnn)
                            return@awaitEachGesture
                        }
                    }
                }

                var unclampedScale = scaleAnim.value
                var unclampedPanX = panXAnim.value
                var unclampedPanY = panYAnim.value
                var isPinching = false
                var isPanning = false
                var totalMovePx = 0f

                while (true) {
                    val event = awaitPointerEvent()
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.isEmpty()) {
                        if (isPinching || isPanning) {
                            event.changes.forEach { it.consume() }
                        }
                        break
                    }

                    if (pressed.size >= 2) {
                        // 2-Finger Focal-Point Butter Rubber-Band Pinch-In / Pinch-Out!
                        if (!isPinching) {
                            isPinching = true
                            isGestureActive = true
                            unclampedScale = scaleAnim.value
                            unclampedPanX = panXAnim.value
                            unclampedPanY = panYAnim.value
                        }
                        latestBoostRefreshRate()

                        val zoomDelta = event.calculateZoom()
                        val panDelta = event.calculatePan()
                        val centroid = event.calculateCentroid(useCurrent = true)

                        val prevVisualScale = scaleAnim.value.coerceAtLeast(0.1f)
                        unclampedScale = (unclampedScale * zoomDelta).coerceIn(0.35f, 8.5f)
                        val visualScale = applyScaleRubberBand(unclampedScale)

                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val relCx = centroid.x - cx
                        val relCy = centroid.y - cy
                        val ratio = visualScale / prevVisualScale

                        // Keep the exact point under fingers anchored while pinching!
                        unclampedPanX = relCx - (relCx - unclampedPanX) * ratio + panDelta.x
                        unclampedPanY = relCy - (relCy - unclampedPanY) * ratio + panDelta.y

                        val (maxPx, maxPy) = computeMaxPan(visualScale.coerceAtLeast(1f))
                        val stretchX = (size.width * 0.24f).coerceAtLeast(48f)
                        val stretchY = (size.height * 0.24f).coerceAtLeast(48f)
                        val visualPanX = applyPanRubberBand(unclampedPanX, maxPx, stretchX)
                        val visualPanY = applyPanRubberBand(unclampedPanY, maxPy, stretchY)

                        scope.launch {
                            scaleAnim.snapTo(visualScale)
                            panXAnim.snapTo(visualPanX)
                            panYAnim.snapTo(visualPanY)
                        }
                        event.changes.forEach { it.consume() }
                    } else {
                        val change = pressed.first()
                        val delta = change.position - change.previousPosition
                        totalMovePx = max(totalMovePx, hypot(change.position.x - startPos.x, change.position.y - startPos.y))

                        if (isPinching) {
                            // Finger lifted from 2 -> 1 during pinch; smoothly continue panning if zoomed
                            if (scaleAnim.value > 1.03f) {
                                latestBoostRefreshRate()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                unclampedPanX += delta.x
                                unclampedPanY += delta.y
                                val (maxPx, maxPy) = computeMaxPan(scaleAnim.value)
                                val visualPanX = applyPanRubberBand(unclampedPanX, maxPx, size.width * 0.20f)
                                val visualPanY = applyPanRubberBand(unclampedPanY, maxPy, size.height * 0.20f)
                                scope.launch {
                                    panXAnim.snapTo(visualPanX)
                                    panYAnim.snapTo(visualPanY)
                                }
                            }
                            change.consume()
                        } else if (scaleAnim.value > 1.03f) {
                            // Single-finger inertial pan with silky rubber edge overscroll when zoomed
                            if (!isPanning && totalMovePx > 8f) {
                                isPanning = true
                                isGestureActive = true
                                unclampedPanX = panXAnim.value
                                unclampedPanY = panYAnim.value
                            }
                            if (isPanning) {
                                latestBoostRefreshRate()
                                velocityTracker.addPosition(change.uptimeMillis, change.position)
                                unclampedPanX += delta.x
                                unclampedPanY += delta.y
                                val (maxPx, maxPy) = computeMaxPan(scaleAnim.value)
                                val visualPanX = applyPanRubberBand(unclampedPanX, maxPx, size.width * 0.22f)
                                val visualPanY = applyPanRubberBand(unclampedPanY, maxPy, size.height * 0.22f)
                                scope.launch {
                                    panXAnim.snapTo(visualPanX)
                                    panYAnim.snapTo(visualPanY)
                                }
                                change.consume()
                            }
                        }
                        // When scaleAnim.value <= 1.03f and 1 finger swipes, do NOT consume so parent Pager swipes seamlessly!
                    }
                }

                when {
                    isPinching -> {
                        val vel = velocityTracker.calculateVelocity()
                        launchButterSettle(velocityX = vel.x * 0.35f, velocityY = vel.y * 0.35f, allowFling = false)
                    }
                    isPanning -> {
                        val vel = velocityTracker.calculateVelocity()
                        launchButterSettle(velocityX = vel.x, velocityY = vel.y, allowFling = true)
                    }
                    totalMovePx < 20f -> {
                        // Crisp Tap / Silky Focal Double-Tap Zoom
                        val now = System.currentTimeMillis()
                        val isDoubleTap = (now - lastTapTimeMs) < 265L &&
                            hypot(startPos.x - lastTapPos.x, startPos.y - lastTapPos.y) < 96f

                        if (isDoubleTap) {
                            pendingSingleTapJob?.cancel()
                            lastTapTimeMs = 0L
                            latestBoostRefreshRate()
                            soundEngine.triggerHaptic(11L, 65)

                            val nextScale = when {
                                scaleAnim.value < 1.55f -> 2.45f
                                scaleAnim.value < 3.20f -> 4.0f
                                else -> 1.0f
                            }
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            val (targetPx, targetPy) = if (nextScale <= 1.02f) {
                                0f to 0f
                            } else {
                                val ratio = nextScale / scaleAnim.value.coerceAtLeast(0.1f)
                                val rawX = (startPos.x - cx) - ((startPos.x - cx) - panXAnim.value) * ratio
                                val rawY = (startPos.y - cy) - ((startPos.y - cy) - panYAnim.value) * ratio
                                val (mx, my) = computeMaxPan(nextScale)
                                rawX.coerceIn(-mx, mx) to rawY.coerceIn(-my, my)
                            }

                            settleAnimJob?.cancel()
                            isGestureActive = true
                            val focalSpring = spring<Float>(
                                dampingRatio = 0.80f,
                                stiffness = 310f
                            )
                            settleAnimJob = scope.launch {
                                val j1 = launch { scaleAnim.animateTo(nextScale, focalSpring) }
                                val j2 = launch { panXAnim.animateTo(targetPx, focalSpring) }
                                val j3 = launch { panYAnim.animateTo(targetPy, focalSpring) }
                                j1.join()
                                j2.join()
                                j3.join()
                                isGestureActive = false
                                syncSettledTransform(nextScale, targetPx, targetPy)
                            }
                        } else {
                            lastTapTimeMs = now
                            lastTapPos = startPos
                            pendingSingleTapJob?.cancel()
                            pendingSingleTapJob = scope.launch {
                                delay(240L)
                                val norm = screenToNormalizedPage(startPos)
                                val hit = if (!isDoublePageSpread) findHitAnnotation(norm, 0.038f) else null
                                if (hit != null && hit.toolType in listOf(
                                        AnnotationToolType.STICKY_NOTE.name,
                                        AnnotationToolType.TEXT.name,
                                        AnnotationToolType.TEXT_EDIT.name,
                                        AnnotationToolType.STAMP.name,
                                        AnnotationToolType.SIGNATURE.name
                                    )
                                ) {
                                    latestOnSelectAnnotation(hit)
                                } else {
                                    if (latestSelectedAnnotationId != null) {
                                        latestOnSelectAnnotation(null)
                                    } else {
                                        latestOnCenterTap()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    } else {
        // Annotation / Drawing / Text-Edit / Stamp / Signature Gesture Engine + Butter 2-Finger Pinch Passthrough
        Modifier.pointerInput(
            filePath,
            pageIndex,
            activeTool,
            activeColorArgb,
            activeStrokeWidth,
            activeOpacity,
            stylusOnlyPalmRejection,
            selectedAnnotationId
        ) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val pointerType = down.type

                if (stylusOnlyPalmRejection &&
                    pointerType != PointerType.Stylus &&
                    pointerType != PointerType.Eraser
                ) {
                    return@awaitEachGesture
                }

                latestBoostRefreshRate()
                val effectiveTool = if (pointerType == PointerType.Eraser) {
                    AnnotationToolType.ERASER
                } else {
                    activeTool
                }
                liveToolOverride = effectiveTool

                val startNorm = screenToNormalizedPage(down.position).copy(
                    pressure = down.pressure.coerceIn(0.35f, 1.45f)
                )

                // Handle In-Place Bangla / English PDF TEXT_EDIT tap
                if (effectiveTool == AnnotationToolType.TEXT_EDIT) {
                    down.consume()
                    soundEngine.triggerHaptic(12L, 65)
                    val hitLine = findHitTextLine(startNorm)
                    if (hitLine != null) {
                        latestOnTapTextLine(hitLine)
                    } else {
                        latestOnTapCustomTextEdit(startNorm)
                    }
                    return@awaitEachGesture
                }

                // Handle STAMP placement
                if (effectiveTool == AnnotationToolType.STAMP) {
                    down.consume()
                    soundEngine.triggerHaptic(16L, 80)
                    latestOnPlaceStamp(startNorm)
                    return@awaitEachGesture
                }

                // Handle SIGNATURE placement
                if (effectiveTool == AnnotationToolType.SIGNATURE) {
                    down.consume()
                    soundEngine.triggerHaptic(14L, 75)
                    latestOnPlaceSignature(startNorm)
                    return@awaitEachGesture
                }

                // Handle TEXT & STICKY_NOTE insertion
                if (effectiveTool == AnnotationToolType.TEXT || effectiveTool == AnnotationToolType.STICKY_NOTE) {
                    down.consume()
                    soundEngine.triggerHaptic(12L, 65)
                    latestOnRequestTextOrSticky(effectiveTool, startNorm)
                    return@awaitEachGesture
                }

                // Handle SELECT / Move tool (120Hz local preview drag -> single DB write on lift = ZERO lag!)
                if (effectiveTool == AnnotationToolType.SELECT) {
                    val hit = findHitAnnotation(startNorm)
                    latestOnSelectAnnotation(hit)
                    if (hit == null) return@awaitEachGesture
                    down.consume()
                    var prevNorm = startNorm
                    var currentMovingAnn: AnnotationEntity = hit
                    var movedAny = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        latestBoostRefreshRate()
                        val currNorm = screenToNormalizedPage(change.position)
                        val dnx = currNorm.x - prevNorm.x
                        val dny = currNorm.y - prevNorm.y
                        if (abs(dnx) > 0.0005f || abs(dny) > 0.0005f) {
                            movedAny = true
                            prevNorm = currNorm
                            val shiftedPts = currentMovingAnn.getPoints().map { pt ->
                                pt.copy(
                                    x = (pt.x + dnx).coerceIn(0.01f, 0.99f),
                                    y = (pt.y + dny).coerceIn(0.01f, 0.99f)
                                )
                            }
                            currentMovingAnn = currentMovingAnn.copy(
                                pointsEncoded = NormalizedPoint.encodeList(shiftedPts)
                            )
                            draggingAnnotation = currentMovingAnn
                        }
                    }
                    draggingAnnotation = null
                    if (movedAny) {
                        latestOnUpdateAnnotation(currentMovingAnn)
                    }
                    return@awaitEachGesture
                }

                // Handle REAL PHYSICAL RUBBER ERASER (Part-by-part stroke splitting + Physics Crumbs + Paper Friction Sound!)
                if (effectiveTool == AnnotationToolType.ERASER) {
                    down.consume()
                    val workingList = latestAnnotations.toMutableList()
                    val removedOriginalIds = linkedSetOf<Long>()
                    val nonStrokeRubProgress = mutableMapOf<Long, Float>()
                    var nextTempId = -1L
                    var anyModified = false

                    val aspect = (pageRectWidth / pageRectHeight.coerceAtLeast(1f)).coerceIn(0.45f, 2.2f)
                    val rubberRadiusNormY = (0.010f + (activeStrokeWidth.coerceIn(1.5f, 36f) / 36f) * 0.034f)

                    fun spawnRubberCrumbs(pos: NormalizedPoint, vxDir: Float, vyDir: Float, inkColor: Int?, count: Int) {
                        val now = System.currentTimeMillis()
                        if (eraserCrumbs.size > 72) {
                            repeat(count.coerceAtMost(eraserCrumbs.size)) { eraserCrumbs.removeAt(0) }
                        }
                        for (k in 0 until count) {
                            val spreadAngle = (Random.nextFloat() - 0.5f) * 2.4f
                            val baseSpeed = 0.055f + Random.nextFloat() * 0.14f
                            val tx = -vxDir * 0.65f + cos(spreadAngle) * baseSpeed
                            val ty = -vyDir * 0.65f + sin(spreadAngle) * baseSpeed + 0.02f
                            // Blend dusty rubber pink/off-white with erased ink/graphite tint
                            val crumbColor = if (inkColor != null && k % 2 == 0) {
                                val r = ((android.graphics.Color.red(inkColor) * 0.35f) + 235f * 0.65f).toInt().coerceIn(0, 255)
                                val g = ((android.graphics.Color.green(inkColor) * 0.35f) + 210f * 0.65f).toInt().coerceIn(0, 255)
                                val b = ((android.graphics.Color.blue(inkColor) * 0.35f) + 216f * 0.65f).toInt().coerceIn(0, 255)
                                android.graphics.Color.rgb(r, g, b)
                            } else {
                                if (k % 3 == 0) android.graphics.Color.rgb(245, 198, 210)
                                else android.graphics.Color.rgb(236, 232, 228)
                            }
                            eraserCrumbs.add(
                                EraserCrumb(
                                    xNorm = (pos.x + (Random.nextFloat() - 0.5f) * rubberRadiusNormY * 0.9f).coerceIn(0.005f, 0.995f),
                                    yNorm = (pos.y + (Random.nextFloat() - 0.5f) * rubberRadiusNormY * 0.9f).coerceIn(0.005f, 0.995f),
                                    vx = tx,
                                    vy = ty,
                                    sizePx = 2.4f + Random.nextFloat() * 3.8f,
                                    angleDeg = Random.nextFloat() * 360f,
                                    spinVel = (Random.nextFloat() - 0.5f) * 420f,
                                    colorArgb = crumbColor,
                                    bornAtMs = now,
                                    lifeMs = 580L + Random.nextLong(340L)
                                )
                            )
                        }
                    }

                    fun applyRubberSweep(pA: NormalizedPoint, pB: NormalizedPoint, speedNorm: Float) {
                        var hitAnyInk = false
                        var lastHitInkColor: Int? = null
                        val sweepDist = hypot((pB.x - pA.x) * aspect, pB.y - pA.y)
                        val updatedList = ArrayList<AnnotationEntity>(workingList.size + 4)

                        for (ann in workingList) {
                            val (modified, fragments) = rubStrokeWithPhysicalEraser(
                                ann = ann,
                                segA = pA,
                                segB = pB,
                                radiusNormY = rubberRadiusNormY,
                                aspectRatio = aspect
                            )
                            if (modified) {
                                hitAnyInk = true
                                anyModified = true
                                lastHitInkColor = ann.colorArgb
                                if (ann.id > 0L) removedOriginalIds.add(ann.id)
                                fragments.forEach { frag ->
                                    updatedList.add(frag.copy(id = nextTempId--))
                                }
                            } else {
                                // Check non-stroke objects (Text / Sticky / Stamp / Sign) — require rubbing slightly across them
                                val tool = runCatching { AnnotationToolType.valueOf(ann.toolType) }.getOrNull()
                                val isObject = tool in setOf(
                                    AnnotationToolType.TEXT,
                                    AnnotationToolType.TEXT_EDIT,
                                    AnnotationToolType.STAMP,
                                    AnnotationToolType.SIGNATURE,
                                    AnnotationToolType.STICKY_NOTE
                                )
                                var erasedObj = false
                                if (isObject) {
                                    val pts = ann.getPoints()
                                    if (pts.isNotEmpty()) {
                                        val extraW = when (ann.toolType) {
                                            AnnotationToolType.STAMP.name, AnnotationToolType.SIGNATURE.name -> 0.14f * ann.scaleFactor
                                            AnnotationToolType.TEXT.name -> 0.45f * ann.scaleFactor
                                            AnnotationToolType.STICKY_NOTE.name -> 0.18f * ann.scaleFactor
                                            else -> 0f
                                        }
                                        val extraH = when (ann.toolType) {
                                            AnnotationToolType.STAMP.name, AnnotationToolType.SIGNATURE.name -> 0.07f * ann.scaleFactor
                                            AnnotationToolType.TEXT.name -> 0.045f * ann.scaleFactor
                                            AnnotationToolType.STICKY_NOTE.name -> 0.09f * ann.scaleFactor
                                            else -> 0f
                                        }
                                        val minX = pts.minOf { it.x } - rubberRadiusNormY
                                        val maxX = pts.maxOf { it.x } + extraW + rubberRadiusNormY
                                        val minY = pts.minOf { it.y } - rubberRadiusNormY
                                        val maxY = pts.maxOf { it.y } + extraH + rubberRadiusNormY
                                        if (pB.x in minX..maxX && pB.y in minY..maxY) {
                                            val accum = (nonStrokeRubProgress[ann.id] ?: 0f) + sweepDist.coerceAtLeast(0.008f)
                                            nonStrokeRubProgress[ann.id] = accum
                                            hitAnyInk = true
                                            lastHitInkColor = ann.colorArgb
                                            if (accum >= 0.032f) {
                                                erasedObj = true
                                                anyModified = true
                                                if (ann.id > 0L) removedOriginalIds.add(ann.id)
                                            }
                                        }
                                    }
                                }
                                if (!erasedObj) {
                                    updatedList.add(ann)
                                }
                            }
                        }

                        if (hitAnyInk) {
                            workingList.clear()
                            workingList.addAll(updatedList)
                            erasingLiveAnnotations = workingList.toList()
                            val vxDir = ((pB.x - pA.x) * 8f).coerceIn(-0.18f, 0.18f)
                            val vyDir = ((pB.y - pA.y) * 8f).coerceIn(-0.18f, 0.18f)
                            spawnRubberCrumbs(pB, vxDir, vyDir, lastHitInkColor, count = if (speedNorm > 0.55f) 4 else 2)
                        } else if (sweepDist > 0.012f && Random.nextFloat() < 0.28f) {
                            // Subtle dry paper-rubber dust crumb even on clean paper
                            spawnRubberCrumbs(pB, (pB.x - pA.x) * 4f, (pB.y - pA.y) * 4f, null, count = 1)
                        }
                        if (sweepDist > 0.003f || hitAnyInk) {
                            soundEngine.playPhysicalRubberEraseTick(speedNorm, rubbingInk = hitAnyInk)
                        }
                    }

                    isPhysicalErasing = true
                    eraserCursorNorm = startNorm
                    eraserTiltDeg = -22f
                    eraserRubVelocity = 0.25f
                    erasingLiveAnnotations = workingList.toList()
                    applyRubberSweep(startNorm, startNorm, 0.45f)

                    var prevNorm = startNorm
                    var prevTimeMs = down.uptimeMillis
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull() ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        change.consume()
                        latestBoostRefreshRate()
                        val currNorm = screenToNormalizedPage(change.position)
                        val dtMs = (change.uptimeMillis - prevTimeMs).coerceAtLeast(4L)
                        val dx = currNorm.x - prevNorm.x
                        val dy = currNorm.y - prevNorm.y
                        val dist = hypot(dx, dy)
                        if (dist > 0.0012f) {
                            val speedNorm = ((dist / (dtMs / 1000f)) / 1.4f).coerceIn(0.18f, 1.0f)
                            val targetTilt = (-22f + (dx / dist) * 24f).coerceIn(-46f, 14f)
                            eraserTiltDeg = eraserTiltDeg * 0.72f + targetTilt * 0.28f
                            eraserRubVelocity = eraserRubVelocity * 0.65f + speedNorm * 0.35f
                            eraserCursorNorm = currNorm
                            applyRubberSweep(prevNorm, currNorm, speedNorm)
                            prevNorm = currNorm
                            prevTimeMs = change.uptimeMillis
                        }
                    }

                    isPhysicalErasing = false
                    eraserCursorNorm = null
                    eraserRubVelocity = 0f

                    if (anyModified) {
                        val newFragments = workingList.filter { it.id < 0L }.map { it.copy(id = 0L) }
                        latestOnPartialEraseBatch(removedOriginalIds.toList(), newFragments)
                    }
                    // Keep preview intact briefly until Room Flow updates, then release
                    scope.launch {
                        delay(80L)
                        if (!isPhysicalErasing) {
                            erasingLiveAnnotations = null
                        }
                    }
                    return@awaitEachGesture
                }

                // Handle Interactive Ruler Dragging when user touches inside the ruler body
                if (latestRulerVisible) {
                    val (_, perpPx) = rulerLocalCoordsPx(startNorm)
                    val rulerHalfThicknessPx = (pageRectWidth * 0.044f).coerceIn(22f, 44f)
                    if (abs(perpPx) <= rulerHalfThicknessPx * 0.85f) {
                        down.consume()
                        var prevNorm = startNorm
                        while (true) {
                            val event = awaitPointerEvent()
                            val ch = event.changes.firstOrNull() ?: break
                            if (!ch.pressed) {
                                ch.consume()
                                break
                            }
                            ch.consume()
                            latestBoostRefreshRate()
                            val currNorm = screenToNormalizedPage(ch.position)
                            rulerCenterXNorm = (rulerCenterXNorm + (currNorm.x - prevNorm.x)).coerceIn(0.10f, 0.90f)
                            rulerCenterYNorm = (rulerCenterYNorm + (currNorm.y - prevNorm.y)).coerceIn(0.08f, 0.92f)
                            prevNorm = currNorm
                        }
                        return@awaitEachGesture
                    }
                }

                // Check if stroke starts magnetically near the top edge of the visible Ruler
                val snapToRulerEdge = latestRulerVisible &&
                    effectiveTool in listOf(
                        AnnotationToolType.PEN,
                        AnnotationToolType.PENCIL,
                        AnnotationToolType.HIGHLIGHTER,
                        AnnotationToolType.MARKER,
                        AnnotationToolType.UNDERLINE
                    ) && run {
                    val (_, perpPx) = rulerLocalCoordsPx(startNorm)
                    val rulerHalfThicknessPx = (pageRectWidth * 0.044f).coerceIn(22f, 44f)
                    perpPx in -(rulerHalfThicknessPx + 42f)..-(rulerHalfThicknessPx * 0.75f)
                }

                // Handle Ultra-Smooth Butter Physics Freehand & Geometric Drawing (with 2-Finger Pinch Passthrough!)
                down.consume()
                val initialPt = if (snapToRulerEdge) projectOntoRulerTopEdge(startNorm) else startNorm
                val timedInkPoints = mutableListOf(TimedInkPoint(initialPt.x, initialPt.y, down.uptimeMillis))
                livePoints.clear()
                livePoints.add(initialPt)
                liveCursorNorm = initialPt
                isDrawingLive = true

                var lastPt = initialPt
                var lastTimeMs = down.uptimeMillis
                var smoothedPressure = 0.86f
                var cancelledForPinch = false
                var unclampedScale = scaleAnim.value
                var unclampedPanX = panXAnim.value
                var unclampedPanY = panYAnim.value

                while (true) {
                    val event = awaitPointerEvent()
                    val activePointers = event.changes.filter { it.pressed }
                    if (activePointers.isEmpty()) {
                        event.changes.forEach { it.consume() }
                        break
                    }

                    // If user places 2 fingers down while annotating, seamlessly switch to butter rubber-band pinch-zoom & pan!
                    if (activePointers.size >= 2) {
                        if (!cancelledForPinch) {
                            cancelledForPinch = true
                            isDrawingLive = false
                            livePoints.clear()
                            liveCursorNorm = null
                            isGestureActive = true
                            settleAnimJob?.cancel()
                            unclampedScale = scaleAnim.value
                            unclampedPanX = panXAnim.value
                            unclampedPanY = panYAnim.value
                        }
                        latestBoostRefreshRate()
                        val zoomDelta = event.calculateZoom()
                        val panDelta = event.calculatePan()
                        val centroid = event.calculateCentroid(useCurrent = true)

                        val prevVisualScale = scaleAnim.value.coerceAtLeast(0.1f)
                        unclampedScale = (unclampedScale * zoomDelta).coerceIn(0.35f, 8.5f)
                        val visualScale = applyScaleRubberBand(unclampedScale)

                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val relCx = centroid.x - cx
                        val relCy = centroid.y - cy
                        val ratio = visualScale / prevVisualScale

                        unclampedPanX = relCx - (relCx - unclampedPanX) * ratio + panDelta.x
                        unclampedPanY = relCy - (relCy - unclampedPanY) * ratio + panDelta.y

                        val (maxPx, maxPy) = computeMaxPan(visualScale.coerceAtLeast(1f))
                        val visualPanX = applyPanRubberBand(unclampedPanX, maxPx, size.width * 0.22f)
                        val visualPanY = applyPanRubberBand(unclampedPanY, maxPy, size.height * 0.22f)

                        scope.launch {
                            scaleAnim.snapTo(visualScale)
                            panXAnim.snapTo(visualPanX)
                            panYAnim.snapTo(visualPanY)
                        }
                        event.changes.forEach { it.consume() }
                        continue
                    }

                    if (cancelledForPinch) {
                        event.changes.forEach { it.consume() }
                        continue
                    }

                    val change = activePointers.first()
                    change.consume()
                    latestBoostRefreshRate()

                    val rawScreenNorm = screenToNormalizedPage(change.position)
                    val rawNorm = if (snapToRulerEdge) projectOntoRulerTopEdge(rawScreenNorm) else rawScreenNorm
                    val dtMs = (change.uptimeMillis - lastTimeMs).coerceAtLeast(1L)
                    val dist = hypot(rawNorm.x - lastPt.x, rawNorm.y - lastPt.y)

                    // Butter-smooth velocity-adaptive calligraphy nib physics + hardware pressure fusion
                    val velocityNormPerMs = dist / dtMs.toFloat()
                    val velocityWidthFactor = (1.20f - velocityNormPerMs * 135f).coerceIn(0.54f, 1.24f)
                    val hwPressure = if (pointerType == PointerType.Stylus) {
                        change.pressure.coerceIn(0.30f, 1.45f)
                    } else {
                        velocityWidthFactor
                    }
                    smoothedPressure = smoothedPressure * 0.72f + hwPressure * 0.28f

                    // Adaptive 1€ low-pass spatial smoothing: ultra-silky slow curves, zero lag on fast flicks!
                    val adaptiveAlpha = (0.42f + (velocityNormPerMs * 180f)).coerceIn(0.42f, 0.82f)
                    val smoothX = if (livePoints.size > 1 && !snapToRulerEdge) {
                        lastPt.x * (1f - adaptiveAlpha) + rawNorm.x * adaptiveAlpha
                    } else rawNorm.x
                    val smoothY = if (livePoints.size > 1 && !snapToRulerEdge) {
                        lastPt.y * (1f - adaptiveAlpha) + rawNorm.y * adaptiveAlpha
                    } else rawNorm.y
                    val currNorm = NormalizedPoint(smoothX, smoothY, smoothedPressure)
                    liveCursorNorm = currNorm

                    val isShape = effectiveTool in listOf(
                        AnnotationToolType.LINE,
                        AnnotationToolType.ARROW,
                        AnnotationToolType.RECTANGLE,
                        AnnotationToolType.CIRCLE,
                        AnnotationToolType.UNDERLINE
                    )

                    if (isShape) {
                        if (livePoints.size < 2) livePoints.add(currNorm) else livePoints[1] = currNorm
                    } else if (dist > 0.0012f) {
                        livePoints.add(currNorm)
                        timedInkPoints.add(TimedInkPoint(currNorm.x, currNorm.y, change.uptimeMillis))
                        lastPt = currNorm
                        lastTimeMs = change.uptimeMillis
                        val soundType = when (effectiveTool) {
                            AnnotationToolType.PENCIL -> WritingSoundType.PENCIL
                            AnnotationToolType.HIGHLIGHTER, AnnotationToolType.MARKER -> WritingSoundType.HIGHLIGHTER
                            else -> WritingSoundType.PEN
                        }
                        soundEngine.playWritingStrokeTick(soundType, (dist * 50f).coerceIn(0.2f, 1f))
                    }
                }

                isDrawingLive = false
                liveCursorNorm = null

                if (cancelledForPinch) {
                    launchButterSettle(allowFling = false)
                } else if (livePoints.isNotEmpty()) {
                    // Ultra-soft multi-point entry & exit calligraphy taper for Pen, Pencil & Marker
                    var finalTool = effectiveTool
                    var finalStrokeWidth = activeStrokeWidth
                    var finalPoints: List<NormalizedPoint> = if (livePoints.size >= 5 &&
                        (effectiveTool == AnnotationToolType.PEN || effectiveTool == AnnotationToolType.PENCIL || effectiveTool == AnnotationToolType.MARKER)
                    ) {
                        val lastIdx = livePoints.lastIndex
                        livePoints.mapIndexed { idx, pt ->
                            val taperFactor = when {
                                idx == 0 -> 0.62f
                                idx == 1 -> 0.80f
                                idx == 2 -> 0.92f
                                idx == lastIdx -> 0.48f
                                idx == lastIdx - 1 -> 0.68f
                                idx == lastIdx - 2 -> 0.85f
                                else -> 1.0f
                            }
                            pt.copy(pressure = (pt.pressure * taperFactor).coerceAtLeast(0.38f))
                        }
                    } else if (effectiveTool == AnnotationToolType.UNDERLINE && livePoints.size >= 2) {
                        val first = livePoints.first()
                        val last = livePoints.last()
                        listOf(first, last.copy(y = first.y))
                    } else {
                        livePoints.toList()
                    }

                    // 1. Auto-Straighten Highlighter & Underline + Magnetic PDF Text-Line Snap!
                    if (latestAutoStraightHighlight &&
                        (effectiveTool == AnnotationToolType.HIGHLIGHTER || effectiveTool == AnnotationToolType.UNDERLINE) &&
                        finalPoints.size >= 2
                    ) {
                        val straightened = HighlighterStraightener.straightenIfApplicable(
                            points = finalPoints,
                            positionedTextLines = latestPositionedLines,
                            currentStrokeWidth = activeStrokeWidth
                        )
                        finalPoints = straightened.points
                        if (effectiveTool == AnnotationToolType.HIGHLIGHTER && straightened.suggestedStrokeWidth != null) {
                            finalStrokeWidth = straightened.suggestedStrokeWidth
                        }
                        if (straightened.snappedToTextLine) {
                            soundEngine.triggerHaptic(8L, 45)
                        }
                    }

                    // 2. Apple iPad Notes Auto-Shape Snap (Lines, Rectangles, Circles) when ON and not in Auto-Clean typing
                    if (latestAutoShapeSnap && !latestAutoCleanEnabled &&
                        (effectiveTool == AnnotationToolType.PEN || effectiveTool == AnnotationToolType.PENCIL)
                    ) {
                        val shape = SmartShapeRecognizer.recognize(finalPoints)
                        if (shape != null) {
                            finalTool = shape.toolType
                            finalPoints = shape.points
                            soundEngine.triggerHaptic(12L, 65)
                        }
                    }

                    val newAnnotation = AnnotationEntity(
                        documentId = documentId,
                        pageIndex = pageIndex,
                        toolType = finalTool.name,
                        colorArgb = activeColorArgb,
                        strokeWidth = finalStrokeWidth,
                        opacity = if (finalTool == AnnotationToolType.HIGHLIGHTER) {
                            activeOpacity.coerceIn(0.14f, 0.34f)
                        } else {
                            activeOpacity
                        },
                        pointsEncoded = NormalizedPoint.encodeList(finalPoints)
                    )

                    // 3. Auto-Clean Bangla+English Handwriting -> Typed Computer Font Pipeline!
                    val autoCleanHandler = latestOnCommitAutoCleanStroke
                    if (latestAutoCleanEnabled &&
                        autoCleanHandler != null &&
                        (finalTool == AnnotationToolType.PEN || finalTool == AnnotationToolType.PENCIL) &&
                        timedInkPoints.size >= 2
                    ) {
                        autoCleanHandler(newAnnotation, timedInkPoints.toList())
                    } else {
                        latestOnCommitAnnotation(newAnnotation)
                    }
                }
                livePoints.clear()
            }
        }
    }

    // Outer un-transformed Box handles ALL pointer input cleanly with zero coordinate feedback jitter
    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .testTag("pdf_annotation_canvas")
            .then(gestureModifier)
    ) {
        // Inner GPU-accelerated graphicsLayer reads Animatable.value strictly in the draw phase (120Hz zero-recomposition!)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    translationX = panXAnim.value
                    translationY = panYAnim.value
                }
        ) {
            val activeSpread = isDoublePageSpread && rightPageBitmap != null && !rightPageBitmap.isRecycled
            val draggingId = draggingAnnotation?.id

            // LAYER 1 (STATIC GPU LAYER): Page Bitmap(s) + HD Zoom Tile(s) + Committed Annotations
            // Does NOT read livePoints/liveCursor/laserTrail => NEVER redraws while writing a stroke!
            Canvas(modifier = Modifier.fillMaxSize()) {
                val canvas = drawContext.canvas.nativeCanvas
                val availW = size.width
                val availH = size.height
                val currentLiveScale = scaleAnim.value.coerceAtLeast(0.5f)

                val bmpW = pageBitmap?.width?.toFloat() ?: 1440f
                val bmpH = pageBitmap?.height?.toFloat() ?: 2036f
                val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
                    this.colorFilter = colorFilter
                }

                if (activeSpread && rightPageBitmap != null && !rightPageBitmap.isRecycled) {
                    // LANDSCAPE 2-PAGE SPREAD ZOOM & PAN: BOTH Left & Right Pages stay visible side-by-side!
                    val totalBmpW = bmpW * 2f
                    val fitScale = min(availW / totalBmpW, availH / bmpH) * 0.96f
                    val singleW = bmpW * fitScale
                    val drawW = singleW * 2f
                    val drawH = bmpH * fitScale
                    val drawLeft = (availW - drawW) * 0.5f
                    val drawTop = (availH - drawH) * 0.5f

                    pageRectLeft = drawLeft
                    pageRectTop = drawTop
                    pageRectWidth = drawW
                    pageRectHeight = drawH

                    // Crisp sheet backdrop
                    val sheetBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.WHITE
                    }
                    canvas.drawRect(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH, sheetBgPaint)

                    // Left Page
                    pageBitmap?.let { bmp ->
                        if (!bmp.isRecycled) {
                            canvas.drawBitmap(bmp, null, RectF(drawLeft, drawTop, drawLeft + singleW, drawTop + drawH), bmpPaint)
                        }
                    }
                    // Left Page HD Zoom Vector Tile
                    val tileL = zoomTileBitmap
                    val rectL = zoomTileNormRect
                    if (currentLiveScale > 1.15f && tileL != null && !tileL.isRecycled && rectL != null) {
                        canvas.drawBitmap(
                            tileL,
                            null,
                            RectF(
                                drawLeft + rectL.left * singleW,
                                drawTop + rectL.top * drawH,
                                drawLeft + rectL.right * singleW,
                                drawTop + rectL.bottom * drawH
                            ),
                            bmpPaint
                        )
                    }

                    // Right Page
                    val rightLeft = drawLeft + singleW
                    canvas.drawBitmap(rightPageBitmap, null, RectF(rightLeft, drawTop, rightLeft + singleW, drawTop + drawH), bmpPaint)
                    // Right Page HD Zoom Vector Tile
                    val tileR = rightZoomTileBitmap
                    val rectR = rightZoomTileNormRect
                    if (currentLiveScale > 1.15f && tileR != null && !tileR.isRecycled && rectR != null) {
                        canvas.drawBitmap(
                            tileR,
                            null,
                            RectF(
                                rightLeft + rectR.left * singleW,
                                drawTop + rectR.top * drawH,
                                rightLeft + rectR.right * singleW,
                                drawTop + rectR.bottom * drawH
                            ),
                            bmpPaint
                        )
                    }

                    // Realistic Book Center Spine Shadow
                    val spineHalf = (singleW * 0.045f).coerceIn(8f, 34f)
                    val spinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        shader = android.graphics.LinearGradient(
                            rightLeft - spineHalf,
                            0f,
                            rightLeft + spineHalf,
                            0f,
                            intArrayOf(
                                android.graphics.Color.TRANSPARENT,
                                android.graphics.Color.argb(64, 0, 0, 0),
                                android.graphics.Color.TRANSPARENT
                            ),
                            floatArrayOf(0f, 0.5f, 1f),
                            android.graphics.Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(rightLeft - spineHalf, drawTop, rightLeft + spineHalf, drawTop + drawH, spinePaint)

                    // Left Page Annotations
                    if (annotations.isNotEmpty()) {
                        canvas.save()
                        canvas.translate(drawLeft, drawTop)
                        pdfEngine.drawAnnotationsOnAndroidCanvas(canvas, singleW, drawH, annotations)
                        canvas.restore()
                    }
                    // Right Page Annotations
                    if (rightAnnotations.isNotEmpty()) {
                        canvas.save()
                        canvas.translate(rightLeft, drawTop)
                        pdfEngine.drawAnnotationsOnAndroidCanvas(canvas, singleW, drawH, rightAnnotations)
                        canvas.restore()
                    }
                } else {
                    // SINGLE PAGE MODE (Portrait, Landscape 1-Page, or Editor Mode)
                    val scale = min(availW / bmpW, availH / bmpH) * 0.96f
                    val drawW = bmpW * scale
                    val drawH = bmpH * scale
                    val drawLeft = (availW - drawW) * 0.5f
                    val drawTop = (availH - drawH) * 0.5f

                    pageRectLeft = drawLeft
                    pageRectTop = drawTop
                    pageRectWidth = drawW
                    pageRectHeight = drawH

                    // Fast GPU-friendly subtle paper border & backdrop (avoids slow software shadowLayer!)
                    val borderShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.argb(34, 0, 0, 0)
                    }
                    canvas.drawRect(drawLeft - 2f, drawTop + 3f, drawLeft + drawW + 2f, drawTop + drawH + 5f, borderShadowPaint)
                    val sheetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = android.graphics.Color.WHITE
                    }
                    canvas.drawRect(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH, sheetPaint)

                    // 1. Base HD PDF Page Bitmap
                    pageBitmap?.let { bmp ->
                        if (!bmp.isRecycled) {
                            canvas.drawBitmap(bmp, null, RectF(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH), bmpPaint)
                        }
                    }

                    // 2. Google Drive-Style Zero-Quality-Drop Zoom Vector Tile Overlay
                    val tileBmp = zoomTileBitmap
                    val tileNorm = zoomTileNormRect
                    if (currentLiveScale > 1.15f && tileBmp != null && !tileBmp.isRecycled && tileNorm != null) {
                        val tileDst = RectF(
                            drawLeft + tileNorm.left * drawW,
                            drawTop + tileNorm.top * drawH,
                            drawLeft + tileNorm.right * drawW,
                            drawTop + tileNorm.bottom * drawH
                        )
                        canvas.drawBitmap(tileBmp, null, tileDst, bmpPaint)
                    }

                    // 3. Committed Vector Annotations (uses 120Hz local eraser preview during active rubbing!)
                    val baseAnnotations = erasingLiveAnnotations ?: annotations
                    val staticAnns = if (draggingId != null) {
                        baseAnnotations.filter { it.id != draggingId }
                    } else {
                        baseAnnotations
                    }
                    if (staticAnns.isNotEmpty()) {
                        canvas.save()
                        canvas.translate(drawLeft, drawTop)
                        pdfEngine.drawAnnotationsOnAndroidCanvas(
                            canvas = canvas,
                            width = drawW,
                            height = drawH,
                            annotations = staticAnns
                        )
                        canvas.restore()
                    }
                }
            }

            // LAYER 2 (120Hz ULTRA-FAST LIVE OVERLAY LAYER): Active Stroke, Drag Preview, Selection Box, Ruler & Laser
            // Redraws ONLY the 1 active element during pen/pencil/highlight/drag — ZERO background redraw stall!
            if (!activeSpread) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val canvas = drawContext.canvas.nativeCanvas
                    val currentLiveScale = scaleAnim.value.coerceAtLeast(0.5f)
                    val drawLeft = pageRectLeft
                    val drawTop = pageRectTop
                    val drawW = pageRectWidth
                    val drawH = pageRectHeight
                    if (drawW <= 2f || drawH <= 2f) return@Canvas

                    canvas.save()
                    canvas.translate(drawLeft, drawTop)

                    // 1. Currently dragged annotation (120Hz local preview)
                    draggingAnnotation?.let { dragged ->
                        pdfEngine.drawAnnotationsOnAndroidCanvas(
                            canvas = canvas,
                            width = drawW,
                            height = drawH,
                            annotations = listOf(dragged)
                        )
                    }

                    // 2. Single Live Active Stroke while drawing (Pen, Pencil, Highlighter, Marker, Shape)
                    if (isDrawingLive && livePoints.isNotEmpty()) {
                        val effTool = liveToolOverride ?: activeTool
                        val previewAnn = AnnotationEntity(
                            id = -1L,
                            documentId = documentId,
                            pageIndex = pageIndex,
                            toolType = effTool.name,
                            colorArgb = activeColorArgb,
                            strokeWidth = activeStrokeWidth,
                            opacity = activeOpacity.coerceIn(0.01f, 1.0f),
                            pointsEncoded = NormalizedPoint.encodeList(livePoints)
                        )
                        pdfEngine.drawAnnotationsOnAndroidCanvas(
                            canvas = canvas,
                            width = drawW,
                            height = drawH,
                            annotations = listOf(previewAnn)
                        )
                    }

                    // 3. Interactive Editable Text Line Dashed Overlays (when TEXT_EDIT tool is active)
                    if (activeTool == AnnotationToolType.TEXT_EDIT && positionedTextLines.isNotEmpty()) {
                        val lineBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.argb(175, 234, 88, 12)
                            style = Paint.Style.STROKE
                            strokeWidth = (1.6f / currentLiveScale).coerceAtLeast(0.7f)
                            pathEffect = DashPathEffect(floatArrayOf(8f / currentLiveScale, 5f / currentLiveScale), 0f)
                        }
                        val lineFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.argb(18, 234, 88, 12)
                            style = Paint.Style.FILL
                        }
                        for (line in positionedTextLines) {
                            val r = RectF(
                                line.leftNorm * drawW - 3f,
                                line.topNorm * drawH - 2f,
                                line.rightNorm * drawW + 3f,
                                line.bottomNorm * drawH + 2f
                            )
                            canvas.drawRoundRect(r, 4f, 4f, lineFillPaint)
                            canvas.drawRoundRect(r, 4f, 4f, lineBoxPaint)
                        }
                    }

                    // 4. Live Tactile Nib Cursor Ring while Drawing
                    liveCursorNorm?.let { cur ->
                        if (isDrawingLive) {
                            val cx = cur.x * drawW
                            val cy = cur.y * drawH
                            val radius = ((activeStrokeWidth * (drawW / 600f) * cur.pressure) * 0.65f + 7f).coerceIn(7f, 34f)
                            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = activeColorArgb
                                alpha = 180
                                style = Paint.Style.STROKE
                                strokeWidth = 2.2f / currentLiveScale
                            }
                            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = activeColorArgb
                                alpha = 42
                                style = Paint.Style.FILL
                            }
                            canvas.drawCircle(cx, cy, radius, glowPaint)
                            canvas.drawCircle(cx, cy, radius, ringPaint)
                        }
                    }

                    // 4B. REAL PHYSICAL RUBBER ERASER CRUMBS ("rubber er guro") + 3D TILTED RUBBER BLOCK ANIMATION!
                    if (eraserCrumbs.isNotEmpty() || (isPhysicalErasing && eraserCursorNorm != null)) {
                        val nowTick = eraserPhysicsTick.coerceAtLeast(System.currentTimeMillis())
                        if (eraserCrumbs.isNotEmpty()) {
                            val crumbShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
                            val crumbFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
                            for (c in eraserCrumbs) {
                                val lifeRatio = (1f - (nowTick - c.bornAtMs).toFloat() / c.lifeMs).coerceIn(0f, 1f)
                                if (lifeRatio <= 0.02f) continue
                                val px = c.xNorm * drawW
                                val py = c.yNorm * drawH
                                val sz = (c.sizePx / currentLiveScale).coerceIn(1.5f, 7f)
                                canvas.save()
                                canvas.translate(px, py)
                                canvas.rotate(c.angleDeg)
                                crumbShadow.color = android.graphics.Color.argb((lifeRatio * 55).toInt(), 30, 24, 28)
                                canvas.drawOval(RectF(-sz * 0.9f + 1f, -sz * 0.55f + 1.5f, sz * 0.9f + 1f, sz * 0.55f + 1.5f), crumbShadow)
                                crumbFill.color = c.colorArgb
                                crumbFill.alpha = (lifeRatio * 235).toInt().coerceIn(8, 235)
                                canvas.drawRoundRect(RectF(-sz, -sz * 0.58f, sz, sz * 0.58f), sz * 0.5f, sz * 0.5f, crumbFill)
                                canvas.restore()
                            }
                        }

                        // 3D Physical Pink & Blue School Rubber Block + Precision Rub Footprint Ring
                        if (isPhysicalErasing) {
                            eraserCursorNorm?.let { cur ->
                                val ex = cur.x * drawW
                                val ey = cur.y * drawH
                                val rubRadiusPx = (0.010f + (activeStrokeWidth.coerceIn(1.5f, 36f) / 36f) * 0.034f) * drawH

                                // Precision Circular Rub Footprint Ring on Paper
                                val footFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = android.graphics.Color.argb(32, 244, 114, 182)
                                    style = Paint.Style.FILL
                                }
                                val footRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = android.graphics.Color.argb(185, 219, 39, 119)
                                    style = Paint.Style.STROKE
                                    strokeWidth = (1.8f / currentLiveScale).coerceAtLeast(0.8f)
                                    pathEffect = DashPathEffect(floatArrayOf(6f / currentLiveScale, 4f / currentLiveScale), 0f)
                                }
                                canvas.drawCircle(ex, ey, rubRadiusPx, footFill)
                                canvas.drawCircle(ex, ey, rubRadiusPx, footRing)

                                // Tilted 3D Rubber Block perched directly above the rubbing contact edge
                                val blockScale = (1f / currentLiveScale).coerceIn(0.45f, 1.15f)
                                val bw = (30f * blockScale).coerceAtLeast(16f)
                                val bh = (46f * blockScale).coerceAtLeast(24f)
                                val squashY = 1f - (eraserRubVelocity * 0.08f)

                                canvas.save()
                                canvas.translate(ex, ey)
                                canvas.rotate(eraserTiltDeg)
                                canvas.scale(1f / squashY, squashY)

                                // Contact shadow on paper
                                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = android.graphics.Color.argb(56, 15, 23, 42)
                                    style = Paint.Style.FILL
                                }
                                canvas.drawOval(RectF(-bw * 0.55f, -5f * blockScale, bw * 0.72f, 8f * blockScale), shadowPaint)

                                // Classic Soft Pink Rubber Tip (bottom rubbing half)
                                val pinkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = android.graphics.Color.rgb(244, 134, 165)
                                    style = Paint.Style.FILL
                                }
                                val pinkRect = RectF(-bw * 0.5f, -bh * 0.52f, bw * 0.5f, 2f * blockScale)
                                canvas.drawRoundRect(pinkRect, 6f * blockScale, 6f * blockScale, pinkPaint)

                                // Classic Blue Abrasive Back Half
                                val bluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = android.graphics.Color.rgb(59, 130, 246)
                                    style = Paint.Style.FILL
                                }
                                val blueRect = RectF(-bw * 0.5f, -bh, bw * 0.5f, -bh * 0.50f)
                                canvas.drawRoundRect(blueRect, 6f * blockScale, 6f * blockScale, bluePaint)

                                // Clean White Paper Grip Sleeve in Center
                                val sleevePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = android.graphics.Color.rgb(248, 250, 252)
                                    style = Paint.Style.FILL
                                }
                                val sleeveRect = RectF(-bw * 0.52f, -bh * 0.68f, bw * 0.52f, -bh * 0.34f)
                                canvas.drawRect(sleeveRect, sleevePaint)

                                // Subtle 3D Outline & Edge Specular Highlight
                                val outlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = android.graphics.Color.argb(120, 30, 41, 59)
                                    style = Paint.Style.STROKE
                                    strokeWidth = 1.4f * blockScale
                                }
                                canvas.drawRoundRect(RectF(-bw * 0.5f, -bh, bw * 0.5f, 2f * blockScale), 6f * blockScale, 6f * blockScale, outlinePaint)

                                val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = android.graphics.Color.argb(95, 255, 255, 255)
                                    style = Paint.Style.FILL
                                }
                                canvas.drawRoundRect(RectF(-bw * 0.36f, -bh + 4f * blockScale, -bw * 0.14f, -4f * blockScale), 3f, 3f, sheenPaint)

                                canvas.restore()
                            }
                        }
                    }

                    // 5. Interactive Apple iPad / Samsung Notes Calibrated Ruler Overlay
                    if (rulerOverlayVisible) {
                        val rcx = rulerCenterXNorm * drawW
                        val rcy = rulerCenterYNorm * drawH
                        val rulerHalfLen = max(drawW, drawH) * 0.72f
                        val rulerHalfH = (drawW * 0.044f).coerceIn(22f, 44f)
                        canvas.save()
                        canvas.translate(rcx, rcy)
                        canvas.rotate(rulerAngleDeg)

                        val bodyRect = RectF(-rulerHalfLen, -rulerHalfH, rulerHalfLen, rulerHalfH)
                        val rulerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.argb(205, 226, 236, 248)
                            style = Paint.Style.FILL
                        }
                        val rulerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.argb(230, 30, 58, 138)
                            style = Paint.Style.STROKE
                            strokeWidth = 2.2f / currentLiveScale
                        }
                        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.argb(190, 30, 41, 59)
                            strokeWidth = 1.6f / currentLiveScale
                        }
                        val angleTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = android.graphics.Color.argb(235, 15, 23, 42)
                            textSize = (rulerHalfH * 0.72f).coerceIn(14f, 24f)
                            textAlign = Paint.Align.CENTER
                            isFakeBoldText = true
                        }

                        canvas.drawRoundRect(bodyRect, 6f, 6f, rulerFill)
                        canvas.drawRoundRect(bodyRect, 6f, 6f, rulerBorder)

                        val stepPx = (drawW * 0.018f).coerceAtLeast(10f)
                        var tickIdx = -40
                        while (tickIdx <= 40) {
                            val tx = tickIdx * stepPx
                            if (tx in (-rulerHalfLen + 10f)..(rulerHalfLen - 10f)) {
                                val isMajor = tickIdx % 5 == 0
                                val tickLen = if (isMajor) rulerHalfH * 0.56f else rulerHalfH * 0.30f
                                canvas.drawLine(tx, -rulerHalfH, tx, -rulerHalfH + tickLen, tickPaint)
                            }
                            tickIdx++
                        }
                        canvas.drawText("${rulerAngleDeg.toInt()}°", 0f, rulerHalfH * 0.42f, angleTextPaint)
                        canvas.restore()
                    }

                    // 6. Presentation Laser Pointer Glowing Fading Comet Trail
                    if (laserTrail.isNotEmpty()) {
                        val now = laserAnimTick.coerceAtLeast(System.currentTimeMillis())
                        val trailCopy = laserTrail.toList()
                        for (i in 1 until trailCopy.size) {
                            val p0 = trailCopy[i - 1]
                            val p1 = trailCopy[i]
                            val ageRatio = (1f - (now - p1.createdAtMs) / 1050f).coerceIn(0f, 1f)
                            if (ageRatio <= 0.02f) continue
                            val outerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = android.graphics.Color.argb((ageRatio * 130).toInt(), 255, 42, 85)
                                style = Paint.Style.STROKE
                                strokeCap = Paint.Cap.ROUND
                                strokeWidth = (18f * ageRatio + 4f) / currentLiveScale
                            }
                            val innerCore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = android.graphics.Color.argb((ageRatio * 255).toInt(), 255, 245, 245)
                                style = Paint.Style.STROKE
                                strokeCap = Paint.Cap.ROUND
                                strokeWidth = (6.5f * ageRatio + 1.5f) / currentLiveScale
                            }
                            canvas.drawLine(p0.xNorm * drawW, p0.yNorm * drawH, p1.xNorm * drawW, p1.yNorm * drawH, outerGlow)
                            canvas.drawLine(p0.xNorm * drawW, p0.yNorm * drawH, p1.xNorm * drawW, p1.yNorm * drawH, innerCore)
                        }
                        trailCopy.lastOrNull()?.let { head ->
                            val headAge = (1f - (now - head.createdAtMs) / 1050f).coerceIn(0f, 1f)
                            if (headAge > 0.05f) {
                                val dotGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = android.graphics.Color.argb((headAge * 185).toInt(), 255, 36, 80)
                                    style = Paint.Style.FILL
                                }
                                val dotCore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = android.graphics.Color.argb((headAge * 255).toInt(), 255, 255, 255)
                                    style = Paint.Style.FILL
                                }
                                canvas.drawCircle(head.xNorm * drawW, head.yNorm * drawH, 13f / currentLiveScale, dotGlow)
                                canvas.drawCircle(head.xNorm * drawW, head.yNorm * drawH, 5.5f / currentLiveScale, dotCore)
                            }
                        }
                    }

                    // 7. Selected Annotation Bounding Box (follows dragged position smoothly at 120Hz!)
                    if (selectedAnnotationId != null) {
                        val sel = draggingAnnotation?.takeIf { it.id == selectedAnnotationId }
                            ?: annotations.firstOrNull { it.id == selectedAnnotationId }
                        if (sel != null) {
                            val pts = sel.getPoints()
                            if (pts.isNotEmpty()) {
                                val pad = 14f
                                val isCenteredOverlay = sel.toolType == AnnotationToolType.STAMP.name || sel.toolType == AnnotationToolType.SIGNATURE.name
                                val halfW = if (isCenteredOverlay) drawW * 0.16f * sel.scaleFactor else 0f
                                val halfH = if (isCenteredOverlay) drawW * 0.08f * sel.scaleFactor else 0f
                                val extraTextW = when (sel.toolType) {
                                    AnnotationToolType.TEXT.name -> drawW * 0.56f * sel.scaleFactor
                                    AnnotationToolType.STICKY_NOTE.name -> drawW * 0.24f
                                    else -> 0f
                                }
                                val extraTextH = when (sel.toolType) {
                                    AnnotationToolType.TEXT.name -> drawH * 0.048f * sel.scaleFactor
                                    AnnotationToolType.STICKY_NOTE.name -> drawH * 0.09f
                                    else -> 0f
                                }
                                val minX = pts.minOf { it.x } * drawW - pad - halfW
                                val maxX = (pts.maxOf { it.x } * drawW + pad + halfW + extraTextW).coerceAtMost(drawW - 6f)
                                val minY = pts.minOf { it.y } * drawH - pad - halfH
                                val maxY = (pts.maxOf { it.y } * drawH + pad + halfH + extraTextH).coerceAtMost(drawH - 6f)
                                val selPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                    color = android.graphics.Color.parseColor("#EA580C")
                                    style = Paint.Style.STROKE
                                    strokeWidth = 2.6f / currentLiveScale
                                    pathEffect = DashPathEffect(floatArrayOf(10f, 6f), 0f)
                                }
                                canvas.drawRoundRect(minX, minY, maxX, maxY, 8f, 8f, selPaint)
                            }
                        }
                    }

                    canvas.restore()
                }
            }
        }
    }
}
