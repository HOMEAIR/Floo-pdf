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

private data class LaserTrailPoint(
    val xNorm: Float,
    val yNorm: Float,
    val createdAtMs: Long
)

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
    onCommitAutoCleanStroke: ((AnnotationEntity, List<TimedInkPoint>) -> Unit)? = null
) {
    val scope = rememberCoroutineScope()
    val boostRefreshRate = LocalRefreshRateBooster.current

    // Latest callback / state references so pointerInput NEVER restarts mid-pinch!
    val latestAnnotations by rememberUpdatedState(annotations)
    val latestPositionedLines by rememberUpdatedState(positionedTextLines)
    val latestOnZoomPanChange by rememberUpdatedState(onZoomPanChange)
    val latestOnSelectAnnotation by rememberUpdatedState(onSelectAnnotation)
    val latestOnCommitAnnotation by rememberUpdatedState(onCommitAnnotation)
    val latestOnCommitAutoCleanStroke by rememberUpdatedState(onCommitAutoCleanStroke)
    val latestOnUpdateAnnotation by rememberUpdatedState(onUpdateAnnotation)
    val latestOnEraseAnnotation by rememberUpdatedState(onEraseAnnotation)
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

    // Google Drive-style high-DPI zoomed viewport vector tile state
    var zoomTileBitmap by remember(filePath, pageIndex) { mutableStateOf<Bitmap?>(null) }
    var zoomTileNormRect by remember(filePath, pageIndex) { mutableStateOf<RectF?>(null) }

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
    LaunchedEffect(filePath, pageIndex, settledScale, settledPan, isGestureActive, canvasSize, pageRectWidth, pageRectHeight) {
        if (isGestureActive) return@LaunchedEffect
        if (settledScale <= 1.25f || canvasSize.width <= 0 || pageRectWidth <= 10f) {
            zoomTileBitmap = null
            zoomTileNormRect = null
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
                AnnotationToolType.TEXT.name, AnnotationToolType.STICKY_NOTE.name -> 0.18f * ann.scaleFactor
                else -> 0f
            }
            val extraH = when (ann.toolType) {
                AnnotationToolType.STAMP.name, AnnotationToolType.SIGNATURE.name -> 0.08f * ann.scaleFactor
                AnnotationToolType.TEXT.name, AnnotationToolType.STICKY_NOTE.name -> 0.10f * ann.scaleFactor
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
                                val hit = findHitAnnotation(norm, 0.038f)
                                if (hit != null && hit.toolType in listOf(
                                        AnnotationToolType.STICKY_NOTE.name,
                                        AnnotationToolType.TEXT.name,
                                        AnnotationToolType.STAMP.name,
                                        AnnotationToolType.SIGNATURE.name
                                    )
                                ) {
                                    latestOnSelectAnnotation(hit)
                                } else {
                                    latestOnCenterTap()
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

                // Handle SELECT / Move tool
                if (effectiveTool == AnnotationToolType.SELECT) {
                    val hit = findHitAnnotation(startNorm)
                    latestOnSelectAnnotation(hit)
                    if (hit == null) return@awaitEachGesture
                    down.consume()
                    var prevNorm = startNorm
                    var currentMovingAnn: AnnotationEntity = hit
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
                        latestOnUpdateAnnotation(currentMovingAnn)
                    }
                    return@awaitEachGesture
                }

                // Handle ERASER tool
                if (effectiveTool == AnnotationToolType.ERASER) {
                    down.consume()
                    findHitAnnotation(startNorm, 0.048f)?.let { hit ->
                        latestOnEraseAnnotation(hit.id)
                        soundEngine.playWritingStrokeTick(WritingSoundType.ERASER, 0.7f)
                    }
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
                        findHitAnnotation(currNorm, 0.048f)?.let { hit ->
                            latestOnEraseAnnotation(hit.id)
                        }
                        soundEngine.playWritingStrokeTick(WritingSoundType.ERASER, 0.8f)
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
            Canvas(modifier = Modifier.fillMaxSize()) {
                val canvas = drawContext.canvas.nativeCanvas
                val availW = size.width
                val availH = size.height
                val currentLiveScale = scaleAnim.value.coerceAtLeast(0.5f)

                val bmpW = pageBitmap?.width?.toFloat() ?: 1440f
                val bmpH = pageBitmap?.height?.toFloat() ?: 2036f
                val scale = min(availW / bmpW, availH / bmpH) * 0.96f
                val drawW = bmpW * scale
                val drawH = bmpH * scale
                val drawLeft = (availW - drawW) * 0.5f
                val drawTop = (availH - drawH) * 0.5f

                pageRectLeft = drawLeft
                pageRectTop = drawTop
                pageRectWidth = drawW
                pageRectHeight = drawH

                // Page drop shadow & sheet background
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE
                    setShadowLayer(18f, 0f, 6f, android.graphics.Color.argb(72, 0, 0, 0))
                }
                canvas.drawRect(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH, shadowPaint)

                val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG).apply {
                    this.colorFilter = colorFilter
                }

                // 1. Base HD PDF Page Bitmap
                pageBitmap?.let { bmp ->
                    if (!bmp.isRecycled) {
                        canvas.drawBitmap(bmp, null, RectF(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH), bmpPaint)
                    }
                }

                // 2. Google Drive-Style Zero-Quality-Drop Zoom Vector Tile Overlay (kept smooth during pinch & refreshed on settle)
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

                // 3. Vector Annotations, Bangla/English Text Edits, Stamps, Signatures & Live Stroke
                canvas.save()
                canvas.translate(drawLeft, drawTop)

                val allToDraw = if (isDrawingLive && livePoints.isNotEmpty()) {
                    val effTool = liveToolOverride ?: activeTool
                    val previewAnn = AnnotationEntity(
                        id = -1L,
                        documentId = documentId,
                        pageIndex = pageIndex,
                        toolType = effTool.name,
                        colorArgb = activeColorArgb,
                        strokeWidth = activeStrokeWidth,
                        opacity = if (effTool == AnnotationToolType.HIGHLIGHTER) {
                            activeOpacity.coerceIn(0.14f, 0.34f)
                        } else {
                            activeOpacity
                        },
                        pointsEncoded = NormalizedPoint.encodeList(livePoints)
                    )
                    annotations + previewAnn
                } else {
                    annotations
                }

                pdfEngine.drawAnnotationsOnAndroidCanvas(
                    canvas = canvas,
                    width = drawW,
                    height = drawH,
                    annotations = allToDraw
                )

                // 4. Interactive Editable Text Line Dashed Overlays (when TEXT_EDIT tool is active)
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

                // 5. Live Tactile Nib Cursor Ring while Drawing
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

                // 6. Interactive Apple iPad / Samsung Notes Calibrated Ruler Overlay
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
                        setShadowLayer(10f, 0f, 3f, android.graphics.Color.argb(65, 0, 0, 0))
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

                    // Millimeter / Centimeter tick marks along top drawing edge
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

                // 7. Presentation Laser Pointer Glowing Fading Comet Trail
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

                // 8. Selected Annotation Bounding Box
                if (selectedAnnotationId != null) {
                    annotations.firstOrNull { it.id == selectedAnnotationId }?.let { sel ->
                        val pts = sel.getPoints()
                        if (pts.isNotEmpty()) {
                            val pad = 16f
                            val isCenteredOverlay = sel.toolType == AnnotationToolType.STAMP.name || sel.toolType == AnnotationToolType.SIGNATURE.name
                            val halfW = if (isCenteredOverlay) drawW * 0.16f * sel.scaleFactor else 0f
                            val halfH = if (isCenteredOverlay) drawW * 0.08f * sel.scaleFactor else 0f
                            val minX = pts.minOf { it.x } * drawW - pad - halfW
                            val maxX = pts.maxOf { it.x } * drawW + pad + halfW + (if (sel.toolType == AnnotationToolType.TEXT.name || sel.toolType == AnnotationToolType.STICKY_NOTE.name) drawW * 0.22f else 0f)
                            val minY = pts.minOf { it.y } * drawH - pad - halfH
                            val maxY = pts.maxOf { it.y } * drawH + pad + halfH + (if (sel.toolType == AnnotationToolType.TEXT.name || sel.toolType == AnnotationToolType.STICKY_NOTE.name) drawH * 0.08f else 0f)
                            val selPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = android.graphics.Color.parseColor("#EA580C")
                                style = Paint.Style.STROKE
                                strokeWidth = 2.8f / currentLiveScale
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
