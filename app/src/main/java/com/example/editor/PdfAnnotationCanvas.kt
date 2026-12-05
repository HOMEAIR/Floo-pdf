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
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.NormalizedPoint
import com.example.core.database.PencilGrade
import com.example.core.database.ReaderColorFilterMode
import com.example.core.database.StickyNotePayload
import com.example.core.display.LocalRefreshRateBooster
import com.example.core.sound.PhysicalSoundEngine
import com.example.core.sound.WritingSoundType
import com.example.pdf.engine.PdfEngine
import com.example.pdf.engine.PositionedTextLine
import com.example.reader.curl.createReaderColorFilter
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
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

private class CanvasPaintCache {
    val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    val sheetBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    val borderShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(34, 0, 0, 0) }
    val spinePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val infiniteBgPaint = Paint().apply { style = Paint.Style.FILL }
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    val lineBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(175, 234, 88, 12)
        style = Paint.Style.STROKE
    }
    val lineFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(18, 234, 88, 12)
        style = Paint.Style.FILL
    }
    val cursorRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    val crumbFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val glassAuraPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val glassSpherePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val glassCausticPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val glassOuterRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(215, 255, 255, 255)
        style = Paint.Style.STROKE
    }
    val glassFresnelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(135, 56, 189, 248)
        style = Paint.Style.STROKE
    }
    val glassSpecArcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(210, 255, 255, 255)
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val glassGlintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(235, 255, 255, 255)
        style = Paint.Style.FILL
    }
    val rulerFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(205, 226, 236, 248)
        style = Paint.Style.FILL
    }
    val rulerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(230, 30, 58, 138)
        style = Paint.Style.STROKE
    }
    val rulerTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(190, 30, 41, 59)
    }
    val rulerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(235, 15, 23, 42)
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    val laserGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val laserCorePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    val laserDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val marqueeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(26, 37, 99, 235)
        style = Paint.Style.FILL
    }
    val marqueeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#2563EB")
        style = Paint.Style.STROKE
    }
    val frameStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(43, 118, 235)
        style = Paint.Style.STROKE
    }
    val handleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(43, 118, 235)
        style = Paint.Style.FILL
    }
    val handleBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
    }
    val reusableRectF = RectF()
    val reusableTileRectF = RectF()
    val reusableArcRectF = RectF()

    var lastDashScale = -1f
    var lastLineDashEffect: DashPathEffect? = null
    var lastMarqueeDashEffect: DashPathEffect? = null
    var lastSpineRightLeft = -1f
    var lastSpineHalf = -1f

    fun ensureDashEffects(scale: Float) {
        if (abs(scale - lastDashScale) > 0.03f || lastLineDashEffect == null) {
            lastDashScale = scale
            lastLineDashEffect = DashPathEffect(floatArrayOf(8f / scale, 5f / scale), 0f)
            lastMarqueeDashEffect = DashPathEffect(floatArrayOf(10f / scale, 6f / scale), 0f)
        }
    }

    fun ensureSpineShader(rightLeft: Float, spineHalf: Float) {
        if (abs(rightLeft - lastSpineRightLeft) > 0.5f || abs(spineHalf - lastSpineHalf) > 0.25f || spinePaint.shader == null) {
            lastSpineRightLeft = rightLeft
            lastSpineHalf = spineHalf
            spinePaint.shader = android.graphics.LinearGradient(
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
    }
}

internal fun shouldRejectTouchForPalm(
    pointerType: PointerType,
    stylusOnlyPalmRejection: Boolean,
    isPalmToolType: Boolean,
    isCanceledFlag: Boolean,
    touchMajorPx: Float,
    lastStylusActiveMs: Long,
    nowMs: Long
): Boolean {
    if (isCanceledFlag || isPalmToolType) return true
    if (pointerType == PointerType.Stylus || pointerType == PointerType.Eraser) return false
    if (stylusOnlyPalmRejection) return true
    val stylusRecentlyActive = lastStylusActiveMs > 0L && (nowMs - lastStylusActiveMs) <= 750L
    if (stylusRecentlyActive && touchMajorPx > 42f) return true
    if (touchMajorPx > 140f) return true
    return false
}

internal fun computeRawContentBoundsNorm(
    targetAnnotations: List<AnnotationEntity>,
    spreadDisplayXScale: Float = 1.0f
): RectF? {
    if (targetAnnotations.isEmpty()) return null
    var minX = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    var anyPt = false
    for (ann in targetAnnotations) {
        val pts = ann.getPoints()
        if (pts.isEmpty()) continue
        anyPt = true
        val is2PtImage = ann.toolType == AnnotationToolType.STAMP.name &&
            pts.size >= 2 &&
            TransparentAssetProcessor.isImageEncoded(ann.textContent)
        val is2PtText = (ann.toolType == AnnotationToolType.TEXT.name || ann.toolType == AnnotationToolType.TEXT_EDIT.name) &&
            pts.size >= 2
        val isCentered = !is2PtImage &&
            (ann.toolType == AnnotationToolType.STAMP.name || ann.toolType == AnnotationToolType.SIGNATURE.name)
        val halfW = (if (isCentered) 0.16f * ann.scaleFactor else 0f) * spreadDisplayXScale
        val halfH = if (isCentered) 0.08f * ann.scaleFactor else 0f
        val stickySize = if (ann.toolType == AnnotationToolType.STICKY_NOTE.name) {
            StickyNotePayload.decode(ann.textContent, ann.colorArgb).computeBoxSizeNorm(ann.scaleFactor)
        } else null
        val extraW = when {
            is2PtText -> 0f
            ann.toolType == AnnotationToolType.TEXT.name || ann.toolType == AnnotationToolType.TEXT_EDIT.name -> 0.45f * ann.scaleFactor * spreadDisplayXScale
            stickySize != null -> stickySize.first * spreadDisplayXScale
            else -> 0f
        }
        val extraH = when {
            is2PtText -> 0f
            ann.toolType == AnnotationToolType.TEXT.name || ann.toolType == AnnotationToolType.TEXT_EDIT.name -> 0.045f * ann.scaleFactor
            stickySize != null -> stickySize.second
            else -> 0f
        }
        var pMinX = Float.MAX_VALUE
        var pMaxX = -Float.MAX_VALUE
        var pMinY = Float.MAX_VALUE
        var pMaxY = -Float.MAX_VALUE
        for (p in pts) {
            if (p.x < pMinX) pMinX = p.x
            if (p.x > pMaxX) pMaxX = p.x
            if (p.y < pMinY) pMinY = p.y
            if (p.y > pMaxY) pMaxY = p.y
        }
        val aMinX = pMinX - halfW
        val aMaxX = pMaxX + halfW + extraW
        val aMinY = pMinY - halfH
        val aMaxY = pMaxY + halfH + extraH
        if (aMinX < minX) minX = aMinX
        if (aMaxX > maxX) maxX = aMaxX
        if (aMinY < minY) minY = aMinY
        if (aMaxY > maxY) maxY = aMaxY
    }
    if (!anyPt) return null
    val cx = (minX + maxX) * 0.5f
    val cy = (minY + maxY) * 0.5f
    val safeW = (maxX - minX).coerceAtLeast(0.008f)
    val safeH = (maxY - minY).coerceAtLeast(0.008f)
    return RectF(cx - safeW * 0.5f, cy - safeH * 0.5f, cx + safeW * 0.5f, cy + safeH * 0.5f)
}

internal fun computeSelectionBoundsNorm(
    targetAnnotations: List<AnnotationEntity>,
    spreadDisplayXScale: Float = 1.0f
): RectF? {
    val raw = computeRawContentBoundsNorm(targetAnnotations, spreadDisplayXScale) ?: return null
    val padX = 0.012f * spreadDisplayXScale
    val padY = 0.010f
    return RectF(raw.left - padX, raw.top - padY, raw.right + padX, raw.bottom + padY)
}

internal fun resizeAnnotationsByHandle(
    selectedAnns: List<AnnotationEntity>,
    origPointsMap: Map<Long, List<NormalizedPoint>>,
    rawBounds: RectF,
    handleIndex: Int,
    dragDeltaNorm: Offset
): List<AnnotationEntity> {
    val origL = rawBounds.left
    val origT = rawBounds.top
    val origR = rawBounds.right
    val origB = rawBounds.bottom
    val origW = (origR - origL).coerceAtLeast(0.008f)
    val origH = (origB - origT).coerceAtLeast(0.008f)
    val minSpan = 0.012f
    val minScale = max(minSpan / origW, minSpan / origH).coerceAtMost(0.95f)
    val maxScale = 6.0f

    var newL = origL
    var newR = origR
    var newT = origT
    var newB = origB
    val dx = dragDeltaNorm.x
    val dy = dragDeltaNorm.y

    val keepEdgeAspect = selectedAnns.size == 1 && selectedAnns.first().let {
        it.toolType == AnnotationToolType.STAMP.name &&
            TransparentAssetProcessor.isImageEncoded(it.textContent)
    }

    when (handleIndex) {
        0 -> { // Top-Left corner (proportional, anchored at Bottom-Right)
            val candW = (origW - dx).coerceAtLeast(minSpan)
            val candH = (origH - dy).coerceAtLeast(minSpan)
            val uScale = ((candW * origW + candH * origH) / (origW * origW + origH * origH))
                .coerceIn(minScale, maxScale)
            newL = origR - origW * uScale
            newT = origB - origH * uScale
        }
        1 -> { // Top-Center edge
            if (keepEdgeAspect) {
                val candH = (origH - dy).coerceAtLeast(minSpan)
                val uScale = (candH / origH).coerceIn(minScale, maxScale)
                val cx = (origL + origR) * 0.5f
                val scaledW = origW * uScale
                newT = origB - origH * uScale
                newL = cx - scaledW * 0.5f
                newR = cx + scaledW * 0.5f
            } else {
                newT = min(origT + dy, origB - minSpan)
            }
        }
        2 -> { // Top-Right corner (proportional, anchored at Bottom-Left)
            val candW = (origW + dx).coerceAtLeast(minSpan)
            val candH = (origH - dy).coerceAtLeast(minSpan)
            val uScale = ((candW * origW + candH * origH) / (origW * origW + origH * origH))
                .coerceIn(minScale, maxScale)
            newR = origL + origW * uScale
            newT = origB - origH * uScale
        }
        3 -> { // Mid-Left edge
            if (keepEdgeAspect) {
                val candW = (origW - dx).coerceAtLeast(minSpan)
                val uScale = (candW / origW).coerceIn(minScale, maxScale)
                val cy = (origT + origB) * 0.5f
                val scaledH = origH * uScale
                newL = origR - origW * uScale
                newT = cy - scaledH * 0.5f
                newB = cy + scaledH * 0.5f
            } else {
                newL = min(origL + dx, origR - minSpan)
            }
        }
        4 -> { // Mid-Right edge
            if (keepEdgeAspect) {
                val candW = (origW + dx).coerceAtLeast(minSpan)
                val uScale = (candW / origW).coerceIn(minScale, maxScale)
                val cy = (origT + origB) * 0.5f
                val scaledH = origH * uScale
                newR = origL + origW * uScale
                newT = cy - scaledH * 0.5f
                newB = cy + scaledH * 0.5f
            } else {
                newR = max(origR + dx, origL + minSpan)
            }
        }
        5 -> { // Bottom-Left corner (proportional, anchored at Top-Right)
            val candW = (origW - dx).coerceAtLeast(minSpan)
            val candH = (origH + dy).coerceAtLeast(minSpan)
            val uScale = ((candW * origW + candH * origH) / (origW * origW + origH * origH))
                .coerceIn(minScale, maxScale)
            newL = origR - origW * uScale
            newB = origT + origH * uScale
        }
        6 -> { // Bottom-Center edge
            if (keepEdgeAspect) {
                val candH = (origH + dy).coerceAtLeast(minSpan)
                val uScale = (candH / origH).coerceIn(minScale, maxScale)
                val cx = (origL + origR) * 0.5f
                val scaledW = origW * uScale
                newB = origT + origH * uScale
                newL = cx - scaledW * 0.5f
                newR = cx + scaledW * 0.5f
            } else {
                newB = max(origB + dy, origT + minSpan)
            }
        }
        7 -> { // Bottom-Right corner (proportional, anchored at Top-Left)
            val candW = (origW + dx).coerceAtLeast(minSpan)
            val candH = (origH + dy).coerceAtLeast(minSpan)
            val uScale = ((candW * origW + candH * origH) / (origW * origW + origH * origH))
                .coerceIn(minScale, maxScale)
            newR = origL + origW * uScale
            newB = origT + origH * uScale
        }
    }

    val newW = (newR - newL).coerceAtLeast(minSpan)
    val newH = (newB - newT).coerceAtLeast(minSpan)
    val scaleRatioX = newW / origW
    val scaleRatioY = newH / origH
    val meanScale = kotlin.math.sqrt(scaleRatioX * scaleRatioY).coerceIn(0.25f, 6.0f)

    return selectedAnns.map { ann ->
        val basePts = origPointsMap[ann.id] ?: ann.getPoints()
        val scaledPts = basePts.map { pt ->
            val nx = newL + ((pt.x - origL) / origW) * newW
            val ny = newT + ((pt.y - origT) / origH) * newH
            pt.copy(x = nx, y = ny)
        }
        val is2PtImage = ann.toolType == AnnotationToolType.STAMP.name &&
            basePts.size >= 2 &&
            TransparentAssetProcessor.isImageEncoded(ann.textContent)
        val is2PtText = (ann.toolType == AnnotationToolType.TEXT.name || ann.toolType == AnnotationToolType.TEXT_EDIT.name) &&
            basePts.size >= 2
        if (ann.toolType == AnnotationToolType.STICKY_NOTE.name && selectedAnns.size == 1) {
            val nextScale = (ann.scaleFactor * meanScale).coerceIn(0.55f, 3.0f)
            val decoded = StickyNotePayload.decode(ann.textContent, ann.colorArgb)
            val (curW, curH) = decoded.computeBoxSizeNorm(ann.scaleFactor)
            val targetW = (curW * scaleRatioX).coerceIn(0.055f, 0.55f)
            val targetH = (curH * scaleRatioY).coerceIn(0.036f, 0.45f)
            val updatedPayload = decoded.copy(
                boxWidthNorm = (targetW / nextScale).coerceIn(0.045f, 0.50f),
                boxHeightNorm = (targetH / nextScale).coerceIn(0.032f, 0.40f)
            )
            ann.copy(
                scaleFactor = nextScale,
                textContent = updatedPayload.encode(),
                pointsEncoded = NormalizedPoint.encodeList(scaledPts)
            )
        } else {
            val isAnchorObject = !is2PtImage && !is2PtText && ann.toolType in setOf(
                AnnotationToolType.TEXT.name,
                AnnotationToolType.TEXT_EDIT.name,
                AnnotationToolType.STICKY_NOTE.name,
                AnnotationToolType.STAMP.name,
                AnnotationToolType.SIGNATURE.name
            )
            // Coordinate-based ink strokes, shapes, 2-pt text & 2-pt image overlays preserve scaleFactor cleanly
            ann.copy(
                strokeWidth = ann.strokeWidth,
                scaleFactor = if (isAnchorObject) (ann.scaleFactor * meanScale).coerceIn(0.30f, 5.0f) else if (is2PtText) (ann.scaleFactor * kotlin.math.sqrt(scaleRatioY).coerceIn(0.85f, 1.35f)).coerceIn(0.65f, 2.5f) else 1.0f,
                pointsEncoded = NormalizedPoint.encodeList(scaledPts)
            )
        }
    }
}

internal fun resizeRectNormByHandle(
    origRect: RectF,
    handleIndex: Int,
    dragDeltaNorm: Offset,
    clampToUnitPage: Boolean
): RectF {
    val minSpan = 0.025f
    var l = origRect.left
    var t = origRect.top
    var r = origRect.right
    var b = origRect.bottom
    val dx = dragDeltaNorm.x
    val dy = dragDeltaNorm.y
    when (handleIndex) {
        0 -> { l = min(l + dx, r - minSpan); t = min(t + dy, b - minSpan) }
        1 -> { t = min(t + dy, b - minSpan) }
        2 -> { r = max(r + dx, l + minSpan); t = min(t + dy, b - minSpan) }
        3 -> { l = min(l + dx, r - minSpan) }
        4 -> { r = max(r + dx, l + minSpan) }
        5 -> { l = min(l + dx, r - minSpan); b = max(b + dy, t + minSpan) }
        6 -> { b = max(b + dy, t + minSpan) }
        7 -> { r = max(r + dx, l + minSpan); b = max(b + dy, t + minSpan) }
    }
    return if (clampToUnitPage) {
        val cl = l.coerceIn(0f, 1f - minSpan)
        val ct = t.coerceIn(0f, 1f - minSpan)
        val cr = r.coerceIn(cl + minSpan, 1f)
        val cb = b.coerceIn(ct + minSpan, 1f)
        RectF(cl, ct, cr, cb)
    } else {
        RectF(l, t, max(r, l + minSpan), max(b, t + minSpan))
    }
}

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
internal fun rubStrokeWithPhysicalEraser(
    ann: AnnotationEntity,
    segA: NormalizedPoint,
    segB: NormalizedPoint,
    radiusNormY: Float,
    aspectRatio: Float
): Pair<Boolean, List<AnnotationEntity>> {
    val tool = runCatching { AnnotationToolType.valueOf(ann.toolType) }.getOrNull()
        ?: return false to listOf(ann)

    val isSplittableStroke = tool.isFreehandInkTool || tool in setOf(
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
                    cx + rx * cos(ang).toFloat(),
                    cy + ry * sin(ang).toFloat(),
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
 * Splits a freehand stroke along a marquee selection rectangle [boxMinX..boxMaxX, boxMinY..boxMaxY]
 * when the marquee box cuts across part of the stroke ("oi part tuku select kore choto boro kora jay").
 * Returns Triple(wasPartiallySplit, insideFragments, outsideFragments).
 */
private fun splitStrokeByMarqueeBox(
    ann: AnnotationEntity,
    boxMinX: Float,
    boxMinY: Float,
    boxMaxX: Float,
    boxMaxY: Float
): Triple<Boolean, List<AnnotationEntity>, List<AnnotationEntity>> {
    val tool = runCatching { AnnotationToolType.valueOf(ann.toolType) }.getOrNull()
        ?: return Triple(false, emptyList(), emptyList())
    val isFreehand = tool.isFreehandInkTool
    if (!isFreehand) return Triple(false, emptyList(), emptyList())

    val pts = ann.getPoints()
    if (pts.size < 4) return Triple(false, emptyList(), emptyList())

    // Densify long segments so the cut at the selection border is razor clean
    val dense = ArrayList<NormalizedPoint>(pts.size + 16)
    dense.add(pts[0])
    for (i in 1 until pts.size) {
        val a = pts[i - 1]
        val b = pts[i]
        val d = hypot(b.x - a.x, b.y - a.y)
        if (d > 0.012f) {
            val steps = (d / 0.008f).toInt().coerceIn(2, 32)
            for (s in 1..steps) {
                val t = s.toFloat() / steps
                dense.add(
                    NormalizedPoint(
                        x = a.x + (b.x - a.x) * t,
                        y = a.y + (b.y - a.y) * t,
                        pressure = a.pressure + (b.pressure - a.pressure) * t
                    )
                )
            }
        } else {
            dense.add(b)
        }
    }

    var inCount = 0
    var outCount = 0
    val insideRuns = mutableListOf<MutableList<NormalizedPoint>>()
    val outsideRuns = mutableListOf<MutableList<NormalizedPoint>>()
    var currentRun = mutableListOf<NormalizedPoint>()
    var currentIsIn: Boolean? = null

    for (pt in dense) {
        val isIn = pt.x in boxMinX..boxMaxX && pt.y in boxMinY..boxMaxY
        if (isIn) inCount++ else outCount++
        if (currentIsIn == null) {
            currentIsIn = isIn
            currentRun.add(pt)
        } else if (currentIsIn == isIn) {
            currentRun.add(pt)
        } else {
            // Add boundary bridge point to both runs so there is no gap at the cut edge
            currentRun.add(pt)
            if (currentIsIn) insideRuns.add(currentRun) else outsideRuns.add(currentRun)
            currentRun = mutableListOf(pt)
            currentIsIn = isIn
        }
    }
    if (currentRun.isNotEmpty() && currentIsIn != null) {
        if (currentIsIn) insideRuns.add(currentRun) else outsideRuns.add(currentRun)
    }

    if (inCount < 2 || outCount < 2) {
        return Triple(false, emptyList(), emptyList())
    }

    val insideAnns = insideRuns.filter { it.size >= 2 }.map { run ->
        ann.copy(id = 0L, pointsEncoded = NormalizedPoint.encodeList(run))
    }
    val outsideAnns = outsideRuns.filter { it.size >= 2 }.map { run ->
        ann.copy(id = 0L, pointsEncoded = NormalizedPoint.encodeList(run))
    }
    if (insideAnns.isEmpty() || outsideAnns.isEmpty()) {
        return Triple(false, emptyList(), emptyList())
    }
    return Triple(true, insideAnns, outsideAnns)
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
 * Detects the "1-Finger Hold + 2nd-Finger Horizontal Swipe Within 4 Seconds" gesture while zoomed in (or in 3D Book mode):
 * - Finger 1 is held down on the screen (`anchorMovedPx <= maxAnchorMovePx`).
 * - Within 4 seconds (`secondFingerDelayMs in 0..4000`), Finger 2 touches down and swipes left or right (`abs(swipeDx) >= minSwipeDxPx`).
 * - Returns:
 *   `+1` -> Turn to **Next Page** (Finger 2 swiped right-to-left, `swipeDx < 0`)
 *   `-1` -> Turn to **Previous Page** (Finger 2 swiped left-to-right, `swipeDx > 0`)
 *   `0`  -> Not triggered yet / regular 2-finger pinch.
 */
internal fun detectHoldOneFingerAndSecondFingerSwipeDirection(
    secondFingerDelayMs: Long,
    anchorMovedPx: Float,
    swipeDx: Float,
    swipeDy: Float,
    minSwipeDxPx: Float = 68f,
    maxAnchorMovePx: Float = 46f,
    maxWindowMs: Long = 4000L
): Int {
    if (secondFingerDelayMs < 0L || secondFingerDelayMs > maxWindowMs) return 0
    if (anchorMovedPx > maxAnchorMovePx) return 0
    val absDx = abs(swipeDx)
    val absDy = abs(swipeDy)
    if (absDx < minSwipeDxPx || absDx < absDy * 1.25f) return 0
    return if (swipeDx < 0f) 1 else -1
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
fun PdfAnnotationCanvas(
    filePath: String,
    pageBitmap: Bitmap?,
    pageIndex: Int,
    documentId: Long,
    annotations: List<AnnotationEntity>,
    positionedTextLines: List<PositionedTextLine> = emptyList(),
    activeTool: AnnotationToolType,
    activePencilGrade: PencilGrade = PencilGrade.B2,
    activeColorArgb: Int,
    activeGradientId: String? = null,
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
    onUpdateAnnotationsBatch: (List<AnnotationEntity>) -> Unit = { list -> list.forEach(onUpdateAnnotation) },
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
    geometryShape: GeometryToolShape = GeometryToolShape.RULER,
    rulerUnit: RulerMeasureUnit = RulerMeasureUnit.CM,
    rulerTransparency: Float = 0.28f,
    rulerScale: Float = 1.0f,
    onRulerAngleChange: (Float) -> Unit = {},
    onRulerScaleChange: (Float) -> Unit = {},
    onLongPressGeometryTool: () -> Unit = {},
    laserPointerEnabled: Boolean = false,
    onCommitAutoCleanStroke: ((AnnotationEntity, List<TimedInkPoint>) -> Unit)? = null,
    isDoublePageSpread: Boolean = false,
    rightPageBitmap: Bitmap? = null,
    rightPageIndex: Int = -1,
    rightAnnotations: List<AnnotationEntity> = emptyList(),
    isInfiniteCanvas: Boolean = false,
    notebookPaperStyle: com.example.core.database.NotebookPaperStyle? = com.example.core.database.NotebookPaperStyle.DOTTED_MATRIX,
    onTurnNextPage: () -> Unit = {},
    onTurnPrevPage: () -> Unit = {},
    canTurnNext: Boolean = true,
    canTurnPrev: Boolean = true,
    animatePageTurnCurl: Boolean = true,
    selectedRegionRectNorm: RectF? = null,
    onSelectedRegionChange: (RectF?, List<Long>) -> Unit = { _, _ -> },
    onMultiSelectionChanged: (List<AnnotationEntity>) -> Unit = {},
    isTapToPasteArmed: Boolean = false,
    onPasteAtNormPoint: (NormalizedPoint) -> Unit = {},
    onPaneInteracted: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val boostRefreshRate = LocalRefreshRateBooster.current
    val hostView = androidx.compose.ui.platform.LocalView.current
    val latestOnPaneInteracted by rememberUpdatedState(onPaneInteracted)

    // Enable hardware-level minimal post-processing & urgent display priority for zero-latency ink
    LaunchedEffect(hostView) {
        com.example.core.performance.SilentPerformanceBoosterEngine.enableHardwareLowLatencyDrawing(hostView)
    }

    val activeSpread = isDoublePageSpread && rightPageBitmap != null && !rightPageBitmap.isRecycled && rightPageIndex >= 0
    val latestActiveSpread by rememberUpdatedState(activeSpread)
    val latestRightPageIndex by rememberUpdatedState(rightPageIndex)

    fun toSpreadDisplayAnnotation(ann: AnnotationEntity, spreadActive: Boolean, rightIdx: Int): AnnotationEntity {
        if (!spreadActive) return ann
        val isRight = rightIdx >= 0 && ann.pageIndex == rightIdx
        val mappedPts = ann.getPoints().map { pt ->
            pt.copy(x = if (isRight) 0.5f + pt.x * 0.5f else pt.x * 0.5f)
        }
        val mappedText = if (ann.toolType == AnnotationToolType.STICKY_NOTE.name) {
            val payload = StickyNotePayload.decode(ann.textContent, ann.colorArgb)
            if (payload.hasConnector) {
                val mappedAnchorX = if (isRight) 0.5f + payload.anchorXNorm * 0.5f else payload.anchorXNorm * 0.5f
                payload.copy(anchorXNorm = mappedAnchorX.coerceIn(0f, 1f)).encode()
            } else {
                ann.textContent
            }
        } else {
            ann.textContent
        }
        return ann.copy(
            pointsEncoded = NormalizedPoint.encodeList(mappedPts),
            textContent = mappedText
        )
    }

    fun fromSpreadToPageAnnotation(ann: AnnotationEntity, spreadActive: Boolean, leftIdx: Int, rightIdx: Int): AnnotationEntity {
        if (!spreadActive) return ann
        val pts = ann.getPoints()
        if (pts.isEmpty()) return ann
        val avgX = pts.map { it.x }.average().toFloat()
        val goesToRight = rightIdx >= 0 && avgX >= 0.5f
        val targetPage = if (goesToRight) rightIdx else leftIdx
        val localPts = pts.map { pt ->
            val localX = if (goesToRight) (pt.x - 0.5f) * 2.0f else pt.x * 2.0f
            pt.copy(x = localX)
        }
        val localText = if (ann.toolType == AnnotationToolType.STICKY_NOTE.name) {
            val payload = StickyNotePayload.decode(ann.textContent, ann.colorArgb)
            if (payload.hasConnector) {
                val localAnchorX = if (goesToRight) {
                    (payload.anchorXNorm - 0.5f) * 2.0f
                } else {
                    payload.anchorXNorm * 2.0f
                }
                payload.copy(anchorXNorm = localAnchorX.coerceIn(0f, 1f)).encode()
            } else {
                ann.textContent
            }
        } else {
            ann.textContent
        }
        return ann.copy(
            pageIndex = targetPage,
            pointsEncoded = NormalizedPoint.encodeList(localPts),
            textContent = localText
        )
    }

    val combinedAnnotations = remember(annotations, rightAnnotations, activeSpread, rightPageIndex) {
        if (activeSpread) {
            (annotations + rightAnnotations).map { toSpreadDisplayAnnotation(it, true, rightPageIndex) }
        } else {
            annotations
        }
    }

    // Latest callback / state references so pointerInput NEVER restarts mid-pinch!
    val latestAnnotations by rememberUpdatedState(combinedAnnotations)
    val latestPositionedLines by rememberUpdatedState(positionedTextLines)
    val latestActivePencilGrade by rememberUpdatedState(activePencilGrade)
    val latestActiveGradientId by rememberUpdatedState(activeGradientId)
    val latestSelectedAnnotationId by rememberUpdatedState(selectedAnnotationId)
    val latestOnZoomPanChange by rememberUpdatedState(onZoomPanChange)
    val latestOnSelectAnnotation by rememberUpdatedState(onSelectAnnotation)
    val latestOnCommitAnnotation by rememberUpdatedState(onCommitAnnotation)
    val latestOnCommitAutoCleanStroke by rememberUpdatedState(onCommitAutoCleanStroke)
    val latestOnUpdateAnnotation by rememberUpdatedState(onUpdateAnnotation)
    val latestOnUpdateAnnotationsBatch by rememberUpdatedState(onUpdateAnnotationsBatch)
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
    val latestGeometryShape by rememberUpdatedState(geometryShape)
    val latestRulerUnit by rememberUpdatedState(rulerUnit)
    val latestRulerTransparency by rememberUpdatedState(rulerTransparency)
    val latestRulerScale by rememberUpdatedState(rulerScale)
    val latestOnRulerAngleChange by rememberUpdatedState(onRulerAngleChange)
    val latestOnRulerScaleChange by rememberUpdatedState(onRulerScaleChange)
    val latestOnLongPressGeometryTool by rememberUpdatedState(onLongPressGeometryTool)
    val latestLaserPointerEnabled by rememberUpdatedState(laserPointerEnabled)
    val latestIsInfiniteCanvas by rememberUpdatedState(isInfiniteCanvas)
    val latestOnTurnNextPage by rememberUpdatedState(onTurnNextPage)
    val latestOnTurnPrevPage by rememberUpdatedState(onTurnPrevPage)
    val latestCanTurnNext by rememberUpdatedState(canTurnNext)
    val latestCanTurnPrev by rememberUpdatedState(canTurnPrev)
    val latestAnimatePageTurnCurl by rememberUpdatedState(animatePageTurnCurl)
    val latestPageBitmap by rememberUpdatedState(pageBitmap)
    val latestRightPageBitmap by rememberUpdatedState(rightPageBitmap)
    val latestIsDoublePageSpread by rememberUpdatedState(isDoublePageSpread)
    val latestSelectedRegionRect by rememberUpdatedState(selectedRegionRectNorm)
    val latestOnSelectedRegionChange by rememberUpdatedState(onSelectedRegionChange)
    val latestOnMultiSelectionChanged by rememberUpdatedState(onMultiSelectionChanged)
    val latestIsTapToPasteArmed by rememberUpdatedState(isTapToPasteArmed)
    val latestOnPasteAtNormPoint by rememberUpdatedState(onPasteAtNormPoint)

    // Zero-Snapshot-Overhead ArrayList for 240Hz live ink points + single draw-phase invalidation counter!
    // Prevents SnapshotStateList per-sample state notifications during 240Hz historical loops so Layer 2 redraws strictly in the GPU draw phase at 120Hz!
    val livePoints = remember { ArrayList<NormalizedPoint>(512) }
    var liveStrokeDrawVersion by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val catmullScratch = remember { ArrayList<NormalizedPoint>(16) }
    val paintCache = remember { CanvasPaintCache() }
    val geometryPaintCache = remember { GeometryBoxPaintCache() }
    var activeSnapEdgeTag by remember { mutableIntStateOf(-1) }
    var liveGeometryMeasureBadge by remember { mutableStateOf<String?>(null) }
    var predictedLiveTipNorm by remember { mutableStateOf<NormalizedPoint?>(null) }
    var isDrawingLive by remember { mutableStateOf(false) }
    var liveToolOverride by remember { mutableStateOf<AnnotationToolType?>(null) }
    var liveCursorNorm by remember { mutableStateOf<NormalizedPoint?>(null) }
    // Optimistic zero-blink local stroke overlay: holds newly lifted strokes on the frontend with 0.0px shift
    // while Room DB persists them asynchronously in the background, then silently deduplicates once DB emits.
    val pendingCommittedAnnotations = remember(filePath, pageIndex) { mutableStateListOf<AnnotationEntity>() }
    // Optimistic zero-ghost cache for moved/resized annotations (spreadAnn to pageCommittedAnn) until Room emits updated rows.
    val pendingCommittedUpdates = remember(filePath, pageIndex) {
        androidx.compose.runtime.mutableStateMapOf<Long, Pair<AnnotationEntity, AnnotationEntity>>()
    }
    LaunchedEffect(annotations, rightAnnotations) {
        val dbAll = annotations + rightAnnotations
        if (pendingCommittedAnnotations.isNotEmpty()) {
            pendingCommittedAnnotations.removeAll { pending ->
                dbAll.any { saved ->
                    saved.pageIndex == pending.pageIndex &&
                        saved.toolType == pending.toolType &&
                        saved.colorArgb == pending.colorArgb &&
                        saved.pointsEncoded == pending.pointsEncoded &&
                        saved.textContent == pending.textContent
                }
            }
        }
        if (pendingCommittedUpdates.isNotEmpty()) {
            val doneIds = pendingCommittedUpdates.entries.filter { (id, pair) ->
                val target = pair.second
                dbAll.any { saved ->
                    saved.id == id &&
                        saved.pointsEncoded == target.pointsEncoded &&
                        saved.scaleFactor == target.scaleFactor
                }
            }.map { it.key }
            doneIds.forEach { pendingCommittedUpdates.remove(it) }
        }
    }
    var hoverCursorNorm by remember { mutableStateOf<NormalizedPoint?>(null) }
    var lastStylusActiveMs by remember { mutableLongStateOf(0L) }
    // Local 120Hz drag preview so dragging text/notes/stamps NEVER writes to Room DB per frame!
    var draggingAnnotation by remember { mutableStateOf<AnnotationEntity?>(null) }

    // Google Keep / Google Notes Marquee Multi-Stroke Selection & 8-Handle Blue Resize Box State!
    var multiSelectedIds by remember(filePath, pageIndex) { mutableStateOf<Set<Long>>(emptySet()) }
    var liveTransformOverrides by remember { mutableStateOf<Map<Long, AnnotationEntity>>(emptyMap()) }
    var liveRegionRectOverride by remember(filePath, pageIndex) { mutableStateOf<RectF?>(null) }
    var marqueeStartNorm by remember { mutableStateOf<NormalizedPoint?>(null) }
    var marqueeCurrentNorm by remember { mutableStateOf<NormalizedPoint?>(null) }
    var pendingSelectLatestNewSplitCount by remember { mutableStateOf(0) }
    var knownIdsBeforeSplit by remember { mutableStateOf<Set<Long>>(emptySet()) }

    // Keep single selectedAnnotationId synchronized with multiSelectedIds
    LaunchedEffect(selectedAnnotationId) {
        if (selectedAnnotationId != null && selectedAnnotationId !in multiSelectedIds) {
            multiSelectedIds = setOf(selectedAnnotationId)
        } else if (selectedAnnotationId == null && activeTool != AnnotationToolType.SELECT) {
            multiSelectedIds = emptySet()
        }
    }

    LaunchedEffect(multiSelectedIds, combinedAnnotations, selectedAnnotationId) {
        val effIds = if (multiSelectedIds.isNotEmpty()) multiSelectedIds else setOfNotNull(selectedAnnotationId)
        val matched = combinedAnnotations.filter { it.id in effIds }
        latestOnMultiSelectionChanged(matched)
    }

    // When a partial marquee selection splits a stroke into inside + outside fragments, auto-select the newly inserted inside fragment(s)!
    LaunchedEffect(combinedAnnotations) {
        if (pendingSelectLatestNewSplitCount > 0) {
            val newlyAdded = combinedAnnotations.filter { it.id > 0L && it.id !in knownIdsBeforeSplit }
                .sortedBy { it.id }
            if (newlyAdded.isNotEmpty()) {
                val targetInside = newlyAdded.take(pendingSelectLatestNewSplitCount)
                multiSelectedIds = targetInside.map { it.id }.toSet()
                targetInside.firstOrNull()?.let { latestOnSelectAnnotation(it) }
                pendingSelectLatestNewSplitCount = 0
            }
        }
    }

    // Physical Rubber Eraser 120Hz Live State + Tumbling Crumb Particles Physics!
    var erasingLiveAnnotations by remember(filePath, pageIndex) { mutableStateOf<List<AnnotationEntity>?>(null) }
    var isPhysicalErasing by remember { mutableStateOf(false) }
    var eraserCursorNorm by remember { mutableStateOf<NormalizedPoint?>(null) }
    var eraserTiltDeg by remember { mutableFloatStateOf(-22f) }
    var eraserRubVelocity by remember { mutableFloatStateOf(0f) }
    val eraserCrumbs = remember { mutableStateListOf<EraserCrumb>() }
    var eraserPhysicsTick by remember { mutableLongStateOf(0L) }

    // 120fps Physics Engine for Physical Rubber Eraser Shavings / Crumbs ("rubber er guro")
    LaunchedEffect(isPhysicalErasing, eraserCrumbs.isNotEmpty()) {
        var lastMs = System.currentTimeMillis()
        while (isPhysicalErasing || eraserCrumbs.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val dt = ((now - lastMs).coerceIn(4L, 24L)) / 1000f
            lastMs = now
            var idx = eraserCrumbs.size - 1
            while (idx >= 0) {
                val c = eraserCrumbs[idx]
                if (now - c.bornAtMs > c.lifeMs) {
                    eraserCrumbs.removeAt(idx)
                } else {
                    c.xNorm = c.xNorm + c.vx * dt
                    c.yNorm = c.yNorm + c.vy * dt
                    c.vx *= 0.91f
                    c.vy = c.vy * 0.91f + 0.045f * dt
                    c.angleDeg += c.spinVel * dt
                }
                idx--
            }
            eraserPhysicsTick = now
            delay(8L)
        }
    }

    // Interactive Apple iPad / Samsung Notes Ruler center (normalized page coordinates)
    var rulerCenterXNorm by remember(filePath, pageIndex) { mutableFloatStateOf(0.50f) }
    var rulerCenterYNorm by remember(filePath, pageIndex) { mutableFloatStateOf(0.46f) }

    // Presentation Laser Pointer fading comet trail (120Hz 8ms tick)
    val laserTrail = remember { mutableStateListOf<LaserTrailPoint>() }
    var laserAnimTick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(laserPointerEnabled, laserTrail.size) {
        while (laserTrail.isNotEmpty()) {
            val now = System.currentTimeMillis()
            laserTrail.removeAll { now - it.createdAtMs > 1050L }
            laserAnimTick = now
            delay(8L)
        }
    }

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var pageRectLeft by remember { mutableFloatStateOf(0f) }
    var pageRectTop by remember { mutableFloatStateOf(0f) }
    var pageRectWidth by remember { mutableFloatStateOf(1f) }
    var pageRectHeight by remember { mutableFloatStateOf(1f) }

    val minZoom = if (isInfiniteCanvas) 0.12f else 0.35f
    val maxZoom = if (isInfiniteCanvas) 12.0f else 8.0f

    // 120Hz Draw-Phase Animatables for Butter Rubber-Band Zoom & Pan
    // Keyed on remember(filePath) (NOT pageIndex!) so turning to the Next/Previous page while zoomed in keeps the EXACT same zoom level!
    val scaleAnim = remember(filePath) { Animatable(zoomScale.coerceIn(minZoom, maxZoom)) }
    val panXAnim = remember(filePath) { Animatable(panOffset.x) }
    val panYAnim = remember(filePath) { Animatable(panOffset.y) }

    var isGestureActive by remember(filePath) { mutableStateOf(false) }
    var settledScale by remember(filePath) { mutableFloatStateOf(zoomScale.coerceIn(minZoom, maxZoom)) }
    var settledPan by remember(filePath) { mutableStateOf(panOffset) }
    var settleAnimJob by remember(filePath) { mutableStateOf<Job?>(null) }
    var lastInternalSyncScale by remember(filePath) { mutableFloatStateOf(zoomScale.coerceIn(minZoom, maxZoom)) }
    var lastInternalSyncPan by remember(filePath) { mutableStateOf(panOffset) }

    var lastTapTimeMs by remember { mutableLongStateOf(0L) }
    var lastTapPos by remember { mutableStateOf(Offset.Zero) }
    var pendingSingleTapJob by remember { mutableStateOf<Job?>(null) }

    // 120Hz 3D Physical Book Page-Curl Transition Overlay for 1-Finger Hold + 2nd-Finger Swipe (Zoomed & Landscape Reading)
    val pageTurnCurlXAnim = remember(filePath) { Animatable(1f) }
    val pageTurnCurlYAnim = remember(filePath) { Animatable(0.85f) }
    var isAnimatingHoldSwipeTurn by remember(filePath) { mutableStateOf(false) }
    var holdSwipeTurnForward by remember(filePath) { mutableStateOf(true) }
    var holdSwipeTurnAnchorY by remember(filePath) { mutableFloatStateOf(0.85f) }
    var holdSwipeTurnWasSpread by remember(filePath) { mutableStateOf(false) }
    var holdSwipeOldLeftBmp by remember(filePath) { mutableStateOf<Bitmap?>(null) }
    var holdSwipeOldRightBmp by remember(filePath) { mutableStateOf<Bitmap?>(null) }
    var holdSwipeTurnJob by remember(filePath) { mutableStateOf<Job?>(null) }

    fun triggerAnimatedHoldSwipePageTurn(turnDir: Int, touchY: Float) {
        val forward = turnDir > 0
        if (forward && !latestCanTurnNext) return
        if (!forward && !latestCanTurnPrev) return

        if (!latestAnimatePageTurnCurl) {
            if (forward) latestOnTurnNextPage() else latestOnTurnPrevPage()
            return
        }

        if (isAnimatingHoldSwipeTurn) {
            holdSwipeTurnJob?.cancel()
            isAnimatingHoldSwipeTurn = false
        }
        val capturedLeft = latestPageBitmap?.takeIf { !it.isRecycled }
        val capturedRight = if (latestActiveSpread) latestRightPageBitmap?.takeIf { !it.isRecycled } else null
        val normY = if (canvasSize.height > 0) (touchY / canvasSize.height.toFloat()).coerceIn(0.12f, 0.88f) else 0.75f
        val resolvedAnchorY = if (normY > 0.5f) 1f else 0f

        latestBoostRefreshRate()
        holdSwipeOldLeftBmp = capturedLeft
        holdSwipeOldRightBmp = capturedRight
        holdSwipeTurnForward = forward
        holdSwipeTurnAnchorY = resolvedAnchorY
        holdSwipeTurnWasSpread = latestIsDoublePageSpread && (capturedRight != null || latestActiveSpread)

        if (forward) {
            latestOnTurnNextPage()
        } else {
            latestOnTurnPrevPage()
        }

        val curlSpringX = spring<Float>(dampingRatio = 0.94f, stiffness = 210f)
        val curlSpringY = spring<Float>(dampingRatio = 0.92f, stiffness = 180f)

        holdSwipeTurnJob = scope.launch {
            if (forward) {
                pageTurnCurlXAnim.snapTo(0.94f)
                pageTurnCurlYAnim.snapTo(if (resolvedAnchorY > 0.5f) 0.88f else 0.12f)
                isAnimatingHoldSwipeTurn = true
                val jY = launch {
                    pageTurnCurlYAnim.animateTo(
                        targetValue = if (resolvedAnchorY > 0.5f) 0.62f else 0.38f,
                        animationSpec = curlSpringY
                    )
                }
                pageTurnCurlXAnim.animateTo(
                    targetValue = -1.03f,
                    animationSpec = curlSpringX,
                    initialVelocity = -2.2f
                )
                jY.cancel()
            } else {
                pageTurnCurlXAnim.snapTo(-0.96f)
                pageTurnCurlYAnim.snapTo(if (resolvedAnchorY > 0.5f) 0.72f else 0.28f)
                isAnimatingHoldSwipeTurn = true
                val jY = launch {
                    pageTurnCurlYAnim.animateTo(
                        targetValue = resolvedAnchorY,
                        animationSpec = curlSpringY
                    )
                }
                pageTurnCurlXAnim.animateTo(
                    targetValue = 1.005f,
                    animationSpec = curlSpringX,
                    initialVelocity = 2.2f
                )
                jY.cancel()
            }
            isAnimatingHoldSwipeTurn = false
            holdSwipeOldLeftBmp = null
            holdSwipeOldRightBmp = null
        }
    }

    // Google Drive-style high-DPI zoomed viewport vector tile state (Left page + Right spread page!)
    var zoomTileBitmap by remember(filePath, pageIndex, isDoublePageSpread) { mutableStateOf<Bitmap?>(null) }
    var zoomTileNormRect by remember(filePath, pageIndex, isDoublePageSpread) { mutableStateOf<RectF?>(null) }
    var rightZoomTileBitmap by remember(filePath, rightPageIndex, isDoublePageSpread) { mutableStateOf<Bitmap?>(null) }
    var rightZoomTileNormRect by remember(filePath, rightPageIndex, isDoublePageSpread) { mutableStateOf<RectF?>(null) }

    val colorFilter = remember(colorFilterMode) {
        createReaderColorFilter(colorFilterMode)
    }

    fun computeMaxPan(scale: Float): Pair<Float, Float> {
        if (latestIsInfiniteCanvas) {
            // INFINITE 4-DIRECTION CANVAS (Left, Right, Top, Bottom — unbounded in all 4 directions!)
            val inf = 500_000f
            return inf to inf
        }
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return 0f to 0f
        val scaledPageW = pageRectWidth * scale
        val scaledPageH = pageRectHeight * scale
        // Allow generous 4-direction free pan even on PDF pages
        val freeMarginX = canvasSize.width * 1.5f
        val freeMarginY = canvasSize.height * 1.5f
        val maxX = max(freeMarginX, (scaledPageW - canvasSize.width) * 0.5f + freeMarginX)
        val maxY = max(freeMarginY, (scaledPageH - canvasSize.height) * 0.5f + freeMarginY)
        return maxX to maxY
    }

    fun applyScaleRubberBand(rawScale: Float): Float {
        return when {
            rawScale < minZoom -> minZoom - rubberBandResistance(minZoom - rawScale, 0.08f)
            rawScale > maxZoom -> maxZoom + rubberBandResistance(rawScale - maxZoom, 1.50f)
            else -> rawScale
        }
    }

    fun applyPanRubberBand(rawPan: Float, limit: Float, maxStretch: Float): Float {
        if (latestIsInfiniteCanvas) return rawPan
        return when {
            rawPan > limit -> limit + rubberBandResistance(rawPan - limit, maxStretch)
            rawPan < -limit -> -limit - rubberBandResistance(-limit - rawPan, maxStretch)
            else -> rawPan
        }
    }

    fun syncSettledTransform(scale: Float, panX: Float, panY: Float) {
        val cleanScale = scale.coerceIn(minZoom, maxZoom)
        val cleanPan = if (!latestIsInfiniteCanvas && abs(cleanScale - 1.0f) <= 0.02f && hypot(panX, panY) < 12f) {
            Offset.Zero
        } else {
            Offset(panX, panY)
        }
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
            val targetPx = panOffset.x.coerceIn(-mx, mx)
            val targetPy = panOffset.y.coerceIn(-my, my)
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
        if (isGestureActive || latestIsInfiniteCanvas) return@LaunchedEffect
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

    // Invert live graphicsLayer transform so drawing, tapping, and text editing stay pinpoint accurate at any zoom (and unbounded on Infinite Canvas!)
    fun screenToNormalizedPage(screenPos: Offset): NormalizedPoint {
        val cx = canvasSize.width * 0.5f
        val cy = canvasSize.height * 0.5f
        val s = scaleAnim.value.coerceAtLeast(0.05f)
        val unscaledX = (screenPos.x - panXAnim.value - cx) / s + cx
        val unscaledY = (screenPos.y - panYAnim.value - cy) / s + cy
        val rawNx = (unscaledX - pageRectLeft) / pageRectWidth.coerceAtLeast(1f)
        val rawNy = (unscaledY - pageRectTop) / pageRectHeight.coerceAtLeast(1f)
        return if (latestIsInfiniteCanvas) {
            // Unbounded in all 4 directions (-∞ to +∞ left, right, top, bottom)!
            NormalizedPoint(rawNx.coerceIn(-100f, 100f), rawNy.coerceIn(-100f, 100f), 1.0f)
        } else {
            NormalizedPoint(rawNx.coerceIn(-4f, 5f), rawNy.coerceIn(-4f, 5f), 1.0f)
        }
    }

    fun findHitAnnotation(normPt: NormalizedPoint, hitRadiusNorm: Float = 0.045f): AnnotationEntity? {
        val xSpreadScale = if (latestActiveSpread) 0.5f else 1.0f
        return latestAnnotations.asReversed().firstOrNull { ann ->
            val pts = ann.getPoints()
            if (pts.isEmpty()) return@firstOrNull false
            val is2PtImage = ann.toolType == AnnotationToolType.STAMP.name &&
                pts.size >= 2 &&
                TransparentAssetProcessor.isImageEncoded(ann.textContent)
            val is2PtText = (ann.toolType == AnnotationToolType.TEXT.name || ann.toolType == AnnotationToolType.TEXT_EDIT.name) &&
                pts.size >= 2
            val isCenteredStampOrSig = !is2PtImage &&
                (ann.toolType == AnnotationToolType.STAMP.name || ann.toolType == AnnotationToolType.SIGNATURE.name)
            val stickySize = if (ann.toolType == AnnotationToolType.STICKY_NOTE.name) {
                StickyNotePayload.decode(ann.textContent, ann.colorArgb).computeBoxSizeNorm(ann.scaleFactor)
            } else null
            val extraW = when {
                is2PtImage || is2PtText -> 0f
                isCenteredStampOrSig -> 0.16f * ann.scaleFactor * xSpreadScale
                ann.toolType == AnnotationToolType.TEXT.name || ann.toolType == AnnotationToolType.TEXT_EDIT.name -> 0.62f * ann.scaleFactor * xSpreadScale
                stickySize != null -> stickySize.first * xSpreadScale
                else -> 0f
            }
            val extraH = when {
                is2PtImage || is2PtText -> 0f
                isCenteredStampOrSig -> 0.08f * ann.scaleFactor
                ann.toolType == AnnotationToolType.TEXT.name || ann.toolType == AnnotationToolType.TEXT_EDIT.name -> 0.06f * ann.scaleFactor
                stickySize != null -> stickySize.second
                else -> 0f
            }
            val minX = pts.minOf { it.x } - hitRadiusNorm * xSpreadScale - (if (isCenteredStampOrSig) extraW else 0f)
            val maxX = pts.maxOf { it.x } + hitRadiusNorm * xSpreadScale + extraW
            val minY = pts.minOf { it.y } - hitRadiusNorm - (if (isCenteredStampOrSig) extraH else 0f)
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
            val targetS = currentS.coerceIn(minZoom, maxZoom)
            val (maxPx, maxPy) = computeMaxPan(targetS)
            val rubberSpring = spring<Float>(
                dampingRatio = 0.78f,
                stiffness = 340f
            )

            // Spring scale back only if outside [minZoom..maxZoom]
            val scaleJob = if (abs(currentS - targetS) > 0.002f) {
                launch { scaleAnim.animateTo(targetS, rubberSpring) }
            } else null

            // Inertial decay fling on X & Y in all 4 directions!
            val decay = exponentialDecay<Float>(frictionMultiplier = 1.65f)
            val panXJob = launch {
                if (allowFling && abs(velocityX) > 100f) {
                    if (!latestIsInfiniteCanvas) {
                        val overscrollMargin = canvasSize.width * 0.18f
                        panXAnim.updateBounds(
                            lowerBound = -maxPx - overscrollMargin,
                            upperBound = maxPx + overscrollMargin
                        )
                    }
                    panXAnim.animateDecay(velocityX, decay)
                    panXAnim.updateBounds(lowerBound = null, upperBound = null)
                }
                if (!latestIsInfiniteCanvas) {
                    val clampedX = panXAnim.value.coerceIn(-maxPx, maxPx)
                    if (abs(panXAnim.value - clampedX) > 0.5f) {
                        panXAnim.animateTo(clampedX, rubberSpring)
                    }
                }
            }
            val panYJob = launch {
                if (allowFling && abs(velocityY) > 100f) {
                    if (!latestIsInfiniteCanvas) {
                        val overscrollMargin = canvasSize.height * 0.18f
                        panYAnim.updateBounds(
                            lowerBound = -maxPy - overscrollMargin,
                            upperBound = maxPy + overscrollMargin
                        )
                    }
                    panYAnim.animateDecay(velocityY, decay)
                    panYAnim.updateBounds(lowerBound = null, upperBound = null)
                }
                if (!latestIsInfiniteCanvas) {
                    val clampedY = panYAnim.value.coerceIn(-maxPy, maxPy)
                    if (abs(panYAnim.value - clampedY) > 0.5f) {
                        panYAnim.animateTo(clampedY, rubberSpring)
                    }
                }
            }

            scaleJob?.join()
            panXJob.join()
            panYJob.join()

            isGestureActive = false
            syncSettledTransform(scaleAnim.value, panXAnim.value, panYAnim.value)
        }
    }

    fun currentGeometryMetrics(): GeometryMetrics {
        return GeometryBoxPhysics.computeMetrics(
            shape = latestGeometryShape,
            centerXNorm = rulerCenterXNorm,
            centerYNorm = rulerCenterYNorm,
            angleDeg = latestRulerAngleDeg,
            scale = latestRulerScale,
            pageW = pageRectWidth.coerceAtLeast(1f),
            pageH = pageRectHeight.coerceAtLeast(1f),
            zoomScale = scaleAnim.value
        )
    }

    suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.handleGeometryToolManipulateIfHit(
        down: androidx.compose.ui.input.pointer.PointerInputChange,
        isInkDrawingTool: Boolean
    ): Boolean {
        if (!latestRulerVisible) return false
        val startNorm = screenToNormalizedPage(down.position)
        val px = startNorm.x * pageRectWidth
        val py = startNorm.y * pageRectHeight
        val startMetrics = currentGeometryMetrics()
        val hit = GeometryBoxPhysics.hitTest(
            shape = latestGeometryShape,
            px = px,
            py = py,
            m = startMetrics,
            isInkDrawingTool = isInkDrawingTool
        )
        if (hit == GeometryHitTarget.NONE || hit == GeometryHitTarget.COMPASS_DRAW_NIB) {
            return false
        }

        down.consume()
        var openedEditorOnHold = false
        var prevNorm = startNorm
        val startDistFromCenter = hypot(px - startMetrics.cx, py - startMetrics.cy).coerceAtLeast(16f)
        val startAngleFromCenterDeg = Math.toDegrees(atan2((py - startMetrics.cy).toDouble(), (px - startMetrics.cx).toDouble())).toFloat()
        val startToolAngleDeg = latestRulerAngleDeg
        val startToolScale = latestRulerScale
        var activeHit = hit
        var twoFingerScale = latestRulerScale
        var twoFingerAngle = latestRulerAngleDeg
        var lastCardinalTickDeg = -999f

        val longPressJob = scope.launch {
            delay(390L)
            openedEditorOnHold = true
            soundEngine.triggerHaptic(18L, 110)
            latestOnLongPressGeometryTool()
        }

        while (true) {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (pressed.isEmpty()) {
                longPressJob.cancel()
                event.changes.forEach { it.consume() }
                break
            }
            if (openedEditorOnHold) {
                event.changes.forEach { it.consume() }
                continue
            }
            if (pressed.size >= 2) {
                longPressJob.cancel()
                latestBoostRefreshRate()
                val zDelta = event.calculateZoom()
                val rDelta = event.calculateRotation()
                val pDelta = event.calculatePan()
                twoFingerScale = (twoFingerScale * zDelta).coerceIn(0.45f, 2.60f)
                twoFingerAngle = GeometryBoxPhysics.normalizeAngleDeg360(twoFingerAngle + rDelta)
                latestOnRulerScaleChange(twoFingerScale)
                latestOnRulerAngleChange(twoFingerAngle)

                val minNormX = if (latestIsInfiniteCanvas) -50f else 0.02f
                val maxNormX = if (latestIsInfiniteCanvas) 50f else 0.98f
                val dnx = pDelta.x / (pageRectWidth.coerceAtLeast(1f) * scaleAnim.value.coerceAtLeast(0.2f))
                val dny = pDelta.y / (pageRectHeight.coerceAtLeast(1f) * scaleAnim.value.coerceAtLeast(0.2f))
                rulerCenterXNorm = (rulerCenterXNorm + dnx).coerceIn(minNormX, maxNormX)
                rulerCenterYNorm = (rulerCenterYNorm + dny).coerceIn(minNormX, maxNormX)

                // Subtle cardinal haptic tick at 0/45/90/180/270 without locking arbitrary angles
                for (cardinal in floatArrayOf(0f, 45f, 90f, 135f, 180f, 225f, 270f, 315f)) {
                    if (abs(twoFingerAngle - cardinal) <= 1.2f && abs(lastCardinalTickDeg - cardinal) > 5f) {
                        lastCardinalTickDeg = cardinal
                        soundEngine.triggerHaptic(6L, 45)
                        break
                    }
                }
                liveStrokeDrawVersion++
                event.changes.forEach { it.consume() }
                continue
            }

            val ch = pressed.first()
            ch.consume()
            val screenMove = hypot(ch.position.x - down.position.x, ch.position.y - down.position.y)
            if (screenMove > 14f) {
                longPressJob.cancel()
            }
            latestBoostRefreshRate()
            val currNorm = screenToNormalizedPage(ch.position)
            val currPx = currNorm.x * pageRectWidth
            val currPy = currNorm.y * pageRectHeight

            when (activeHit) {
                GeometryHitTarget.BODY_TRANSLATE,
                GeometryHitTarget.COMPASS_PIVOT -> {
                    val minNorm = if (latestIsInfiniteCanvas) -50f else 0.02f
                    val maxNorm = if (latestIsInfiniteCanvas) 50f else 0.98f
                    rulerCenterXNorm = (rulerCenterXNorm + (currNorm.x - prevNorm.x)).coerceIn(minNorm, maxNorm)
                    rulerCenterYNorm = (rulerCenterYNorm + (currNorm.y - prevNorm.y)).coerceIn(minNorm, maxNorm)
                }

                GeometryHitTarget.HANDLE_ROTATE_KNOB -> {
                    val angleNow = Math.toDegrees(atan2((currPy - startMetrics.cy).toDouble(), (currPx - startMetrics.cx).toDouble())).toFloat()
                    val nextAngle = GeometryBoxPhysics.normalizeAngleDeg360(startToolAngleDeg + (angleNow - startAngleFromCenterDeg))
                    twoFingerAngle = nextAngle
                    latestOnRulerAngleChange(nextAngle)
                    for (cardinal in floatArrayOf(0f, 45f, 90f, 135f, 180f, 225f, 270f, 315f)) {
                        if (abs(nextAngle - cardinal) <= 1.1f && abs(lastCardinalTickDeg - cardinal) > 5f) {
                            lastCardinalTickDeg = cardinal
                            soundEngine.triggerHaptic(6L, 45)
                            break
                        }
                    }
                }

                GeometryHitTarget.HANDLE_RESIZE_ROTATE_RIGHT,
                GeometryHitTarget.HANDLE_RESIZE_ROTATE_LEFT -> {
                    val dx = currPx - startMetrics.cx
                    val dy = currPy - startMetrics.cy
                    val distNow = hypot(dx, dy).coerceAtLeast(14f)
                    val angleNow = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                    val nextAngle = GeometryBoxPhysics.normalizeAngleDeg360(startToolAngleDeg + (angleNow - startAngleFromCenterDeg))
                    val nextScale = (startToolScale * (distNow / startDistFromCenter)).coerceIn(0.45f, 2.60f)
                    twoFingerAngle = nextAngle
                    twoFingerScale = nextScale
                    latestOnRulerAngleChange(nextAngle)
                    latestOnRulerScaleChange(nextScale)
                }

                GeometryHitTarget.COMPASS_RADIUS_WHEEL -> {
                    val distNow = hypot(currPx - startMetrics.cx, currPy - startMetrics.cy).coerceAtLeast(14f)
                    val nextScale = (startToolScale * (distNow / startDistFromCenter)).coerceIn(0.45f, 2.60f)
                    twoFingerScale = nextScale
                    latestOnRulerScaleChange(nextScale)
                }

                else -> Unit
            }

            prevNorm = currNorm
            liveStrokeDrawVersion++
        }
        longPressJob.cancel()
        return true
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
        // Unified zero-jank 120Hz Butter Rubber-Band Pinch + 4-Direction Infinite Pan + Fling + Focal Double-Tap Gesture Engine
        Modifier.pointerInput(filePath, pageIndex, activeTool, isInfiniteCanvas) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                settleAnimJob?.cancel()

                // Interactive 3D Geometry Box (Ruler / Protractor / Set Squares / Compass) works even in Read Mode!
                if (handleGeometryToolManipulateIfHit(down = down, isInkDrawingTool = false)) {
                    return@awaitEachGesture
                }

                val startPos = down.position
                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, down.position)

                // Direct Drag-to-Move or 8-Handle Resize when an annotation is selected in NONE (Read) mode!
                val currentSelIds = if (multiSelectedIds.isNotEmpty()) multiSelectedIds else setOfNotNull(latestSelectedAnnotationId)
                if (currentSelIds.isNotEmpty()) {
                    val startNorm = screenToNormalizedPage(startPos)
                    val selectedAnns = latestAnnotations
                        .filter { it.id in currentSelIds }
                        .map { pendingCommittedUpdates[it.id]?.first ?: it }
                    val xSpreadScale = if (latestActiveSpread) 0.5f else 1.0f
                    val selBox = computeSelectionBoundsNorm(selectedAnns, xSpreadScale)
                    val rawBox = computeRawContentBoundsNorm(selectedAnns, xSpreadScale)
                    val handleTolX = (32f / (pageRectWidth.coerceAtLeast(1f) * scaleAnim.value.coerceAtLeast(0.2f))).coerceIn(0.022f, 0.095f)
                    val handleTolY = (32f / (pageRectHeight.coerceAtLeast(1f) * scaleAnim.value.coerceAtLeast(0.2f))).coerceIn(0.022f, 0.095f)
                    val hitHandleIndex = if (selBox != null) {
                        val cx = (selBox.left + selBox.right) * 0.5f
                        val cy = (selBox.top + selBox.bottom) * 0.5f
                        val handlePoints = listOf(
                            selBox.left to selBox.top,
                            cx to selBox.top,
                            selBox.right to selBox.top,
                            selBox.left to cy,
                            selBox.right to cy,
                            selBox.left to selBox.bottom,
                            cx to selBox.bottom,
                            selBox.right to selBox.bottom
                        )
                        handlePoints.indexOfFirst { (hx, hy) ->
                            abs(startNorm.x - hx) <= handleTolX && abs(startNorm.y - hy) <= handleTolY
                        }
                    } else -1

                    if (hitHandleIndex in 0..7 && rawBox != null && selectedAnns.isNotEmpty()) {
                        down.consume()
                        soundEngine.triggerHaptic(10L, 65)
                        val origPointsMap = selectedAnns.associate { it.id to it.getPoints() }
                        var currentOverrides = selectedAnns.associateBy { it.id }
                        var didResize = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val active = event.changes.filter { it.pressed }
                            if (active.isEmpty()) {
                                event.changes.forEach { it.consume() }
                                break
                            }
                            if (active.size >= 2) break
                            val ch = active.first()
                            ch.consume()
                            latestBoostRefreshRate()
                            val curr = screenToNormalizedPage(ch.position)
                            val dragDelta = Offset(curr.x - startNorm.x, curr.y - startNorm.y)
                            if (hypot(dragDelta.x, dragDelta.y) > 0.0004f) {
                                didResize = true
                                val resizedList = resizeAnnotationsByHandle(
                                    selectedAnns = selectedAnns,
                                    origPointsMap = origPointsMap,
                                    rawBounds = rawBox,
                                    handleIndex = hitHandleIndex,
                                    dragDeltaNorm = dragDelta
                                )
                                currentOverrides = resizedList.associateBy { it.id }
                                liveTransformOverrides = currentOverrides
                                liveStrokeDrawVersion++
                            }
                        }
                        if (didResize) {
                            val committed = currentOverrides.values.map { spreadAnn ->
                                val pageAnn = fromSpreadToPageAnnotation(spreadAnn, latestActiveSpread, pageIndex, latestRightPageIndex)
                                pendingCommittedUpdates[spreadAnn.id] = spreadAnn to pageAnn
                                pageAnn
                            }
                            liveTransformOverrides = emptyMap()
                            liveStrokeDrawVersion++
                            latestOnUpdateAnnotationsBatch(committed)
                        } else {
                            liveTransformOverrides = emptyMap()
                            liveStrokeDrawVersion++
                        }
                        return@awaitEachGesture
                    }

                    if (selBox != null && startNorm.x in (selBox.left - 0.02f)..(selBox.right + 0.02f) &&
                        startNorm.y in (selBox.top - 0.02f)..(selBox.bottom + 0.02f)
                    ) {
                        var prevNorm = startNorm
                        var currentOverrides = selectedAnns.associateBy { it.id }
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
                                currentOverrides = currentOverrides.mapValues { (_, ann) ->
                                    val shiftedPts = ann.getPoints().map { pt ->
                                        if (latestIsInfiniteCanvas) {
                                            pt.copy(x = pt.x + dnx, y = pt.y + dny)
                                        } else {
                                            pt.copy(
                                                x = (pt.x + dnx).coerceIn(-2f, 3f),
                                                y = (pt.y + dny).coerceIn(-2f, 3f)
                                            )
                                        }
                                    }
                                    ann.copy(pointsEncoded = NormalizedPoint.encodeList(shiftedPts))
                                }
                                liveTransformOverrides = currentOverrides
                                liveStrokeDrawVersion++
                            }
                        }
                        if (didDragSelected) {
                            val committed = currentOverrides.values.map { spreadAnn ->
                                val pageAnn = fromSpreadToPageAnnotation(spreadAnn, latestActiveSpread, pageIndex, latestRightPageIndex)
                                pendingCommittedUpdates[spreadAnn.id] = spreadAnn to pageAnn
                                pageAnn
                            }
                            liveTransformOverrides = emptyMap()
                            liveStrokeDrawVersion++
                            latestOnUpdateAnnotationsBatch(committed)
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

                // 1-Finger Hold + 2nd-Finger Swipe Page Turn State (supports continuous repeated turns while holding Finger 1!)
                var anchorPointerId = down.id
                var anchorDownTimeMs = down.uptimeMillis
                var anchorStartPos = down.position
                var maxAnchorDriftBeforeSecondPx = 0f
                var secondPointerId: androidx.compose.ui.input.pointer.PointerId? = null
                var secondDownTimeMs = 0L
                var secondStartPos = Offset.Zero
                var scaleBeforeSecondFinger = scaleAnim.value
                var panXBeforeSecondFinger = panXAnim.value
                var panYBeforeSecondFinger = panYAnim.value
                var holdSwipeTurnTriggered = false
                var usedHoldSwipeInGesture = false

                while (true) {
                    val event = awaitPointerEvent()
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.isEmpty()) {
                        if (isPinching || isPanning || usedHoldSwipeInGesture) {
                            event.changes.forEach { it.consume() }
                        }
                        break
                    }

                    // If Finger 2 was released while Finger 1 remains pressed, immediately re-arm for another Finger 2 swipe!
                    if (pressed.size == 1 && (secondPointerId != null || holdSwipeTurnTriggered)) {
                        val remaining = pressed.first()
                        anchorPointerId = remaining.id
                        anchorDownTimeMs = remaining.uptimeMillis
                        anchorStartPos = remaining.position
                        maxAnchorDriftBeforeSecondPx = 0f
                        secondPointerId = null
                        secondStartPos = Offset.Zero
                        holdSwipeTurnTriggered = false
                    }

                    if (holdSwipeTurnTriggered) {
                        event.changes.forEach { it.consume() }
                        continue
                    }

                    if (pressed.size >= 2) {
                        val anchorChange = pressed.firstOrNull { it.id == anchorPointerId } ?: pressed.first()
                        val secondChange = pressed.firstOrNull { it.id != anchorChange.id } ?: pressed[1]

                        if (secondPointerId == null || secondChange.id != secondPointerId) {
                            secondPointerId = secondChange.id
                            secondDownTimeMs = secondChange.uptimeMillis
                            secondStartPos = secondChange.position
                            scaleBeforeSecondFinger = scaleAnim.value
                            panXBeforeSecondFinger = panXAnim.value
                            panYBeforeSecondFinger = panYAnim.value
                        }

                        val secondDelayMs = (secondDownTimeMs - anchorDownTimeMs).coerceAtLeast(0L)
                        val anchorDriftNow = max(
                            maxAnchorDriftBeforeSecondPx,
                            hypot(anchorChange.position.x - anchorStartPos.x, anchorChange.position.y - anchorStartPos.y)
                        )
                        val swipeDx = secondChange.position.x - secondStartPos.x
                        val swipeDy = secondChange.position.y - secondStartPos.y

                        // Check if Finger 1 is held still as an anchor while Finger 2 swipes (unlimited consecutive swipes!)
                        val isAnchorHeldForSecondSwipe =
                            !latestIsInfiniteCanvas &&
                                secondDelayMs in 0L..8000L &&
                                anchorDriftNow <= 52f

                        if (isAnchorHeldForSecondSwipe) {
                            // Keep zoomScale locked at scaleBeforeSecondFinger so the 2nd finger swipe doesn't accidentally pinch-zoom!
                            val turnDir = detectHoldOneFingerAndSecondFingerSwipeDirection(
                                secondFingerDelayMs = secondDelayMs,
                                anchorMovedPx = anchorDriftNow,
                                swipeDx = swipeDx,
                                swipeDy = swipeDy,
                                maxAnchorMovePx = 52f,
                                maxWindowMs = 8000L
                            )
                            if (turnDir != 0) {
                                holdSwipeTurnTriggered = true
                                usedHoldSwipeInGesture = true
                                isPinching = false
                                isPanning = false
                                isGestureActive = false
                                scope.launch {
                                    scaleAnim.snapTo(scaleBeforeSecondFinger)
                                    panXAnim.snapTo(panXBeforeSecondFinger)
                                    panYAnim.snapTo(panYBeforeSecondFinger)
                                }
                                syncSettledTransform(scaleBeforeSecondFinger, panXBeforeSecondFinger, panYBeforeSecondFinger)
                                triggerAnimatedHoldSwipePageTurn(turnDir, secondChange.position.y)
                                event.changes.forEach { it.consume() }
                                continue
                            }
                            // Suppress pinch-zoom distortion while Finger 1 is held still and Finger 2 initiates a horizontal page turn
                            if ((abs(swipeDx) > 10f && abs(swipeDx) > abs(swipeDy) * 1.15f) ||
                                (secondDelayMs >= 95L && abs(swipeDy) < 76f)
                            ) {
                                event.changes.forEach { it.consume() }
                                continue
                            }
                        }

                        // 2-Finger Focal-Point Butter Pinch-In / Pinch-Out (0.12x to 12.0x on Infinite Canvas!)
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

                        val prevVisualScale = scaleAnim.value.coerceAtLeast(0.05f)
                        val minS = if (latestIsInfiniteCanvas) 0.10f else 0.35f
                        val maxS = if (latestIsInfiniteCanvas) 13.5f else 8.5f
                        unclampedScale = (unclampedScale * zoomDelta).coerceIn(minS, maxS)
                        val visualScale = applyScaleRubberBand(unclampedScale)

                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val relCx = centroid.x - cx
                        val relCy = centroid.y - cy
                        val ratio = visualScale / prevVisualScale

                        // Keep the exact point under fingers anchored while pinching!
                        unclampedPanX = relCx - (relCx - unclampedPanX) * ratio + panDelta.x
                        unclampedPanY = relCy - (relCy - unclampedPanY) * ratio + panDelta.y

                        val (maxPx, maxPy) = computeMaxPan(visualScale)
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
                        val distFromStart = hypot(change.position.x - anchorStartPos.x, change.position.y - anchorStartPos.y)
                        totalMovePx = max(totalMovePx, distFromStart)
                        if (secondPointerId == null && change.id == anchorPointerId) {
                            maxAnchorDriftBeforeSecondPx = max(maxAnchorDriftBeforeSecondPx, distFromStart)
                        }
                        if (usedHoldSwipeInGesture) {
                            change.consume()
                            continue
                        }

                        if (isPinching) {
                            // Finger lifted from 2 -> 1 during pinch; smoothly continue panning
                            if (scaleAnim.value > 1.03f || latestIsInfiniteCanvas) {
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
                        } else if (scaleAnim.value > 1.03f || latestIsInfiniteCanvas) {
                            // Single-finger inertial pan in all 4 directions (Left, Right, Top, Bottom!)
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
                        // When scaleAnim.value <= 1.03f on non-infinite PDF and 1 finger swipes, do NOT consume so parent Pager swipes seamlessly!
                    }
                }

                if (holdSwipeTurnTriggered || usedHoldSwipeInGesture) {
                    return@awaitEachGesture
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
                                scaleAnim.value < 0.85f -> 1.0f
                                scaleAnim.value < 1.55f -> 2.45f
                                scaleAnim.value < 3.20f -> 4.2f
                                else -> 1.0f
                            }
                            val cx = size.width * 0.5f
                            val cy = size.height * 0.5f
                            val (targetPx, targetPy) = if (!latestIsInfiniteCanvas && nextScale <= 1.02f) {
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
                                delay(if (latestIsTapToPasteArmed) 10L else 240L)
                                val norm = screenToNormalizedPage(startPos)
                                if (latestIsTapToPasteArmed) {
                                    latestOnPasteAtNormPoint(norm)
                                    return@launch
                                }
                                val hit = findHitAnnotation(norm, 0.038f)
                                if (hit != null && hit.toolType in listOf(
                                        AnnotationToolType.STICKY_NOTE.name,
                                        AnnotationToolType.TEXT.name,
                                        AnnotationToolType.TEXT_EDIT.name,
                                        AnnotationToolType.STAMP.name,
                                        AnnotationToolType.SIGNATURE.name
                                    )
                                ) {
                                    multiSelectedIds = setOf(hit.id)
                                    latestOnSelectAnnotation(hit)
                                } else {
                                    if (latestSelectedAnnotationId != null || multiSelectedIds.isNotEmpty() || latestSelectedRegionRect != null) {
                                        multiSelectedIds = emptySet()
                                        liveRegionRectOverride = null
                                        latestOnSelectAnnotation(null)
                                        latestOnSelectedRegionChange(null, emptyList())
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
        // Hardware-Accelerated 240Hz Drawing / Google Keep Marquee Selection & 8-Handle Resize / Redmi 360ms Hold-to-Shape Engine
        Modifier.pointerInput(
            filePath,
            pageIndex,
            activeTool,
            activeColorArgb,
            activeStrokeWidth,
            activeOpacity,
            stylusOnlyPalmRejection,
            selectedAnnotationId,
            isInfiniteCanvas
        ) {
            // Helper for smooth 120Hz 2-Finger Pinch-to-Zoom In/Out & 2-Finger Pan right inside SELECT mode!
            suspend fun androidx.compose.ui.input.pointer.AwaitPointerEventScope.runSelectPinchZoomLoop(
                initialScale: Float,
                initialPanX: Float,
                initialPanY: Float
            ) {
                var uScale = initialScale
                var uPanX = initialPanX
                var uPanY = initialPanY
                val velTracker = VelocityTracker()
                isGestureActive = true
                settleAnimJob?.cancel()
                while (true) {
                    val ev = awaitPointerEvent()
                    val active = ev.changes.filter { it.pressed }
                    if (active.isEmpty()) {
                        ev.changes.forEach { it.consume() }
                        break
                    }
                    if (active.size >= 2) {
                        latestBoostRefreshRate()
                        val zoomDelta = ev.calculateZoom()
                        val panDelta = ev.calculatePan()
                        val centroid = ev.calculateCentroid(useCurrent = true)
                        val prevVis = scaleAnim.value.coerceAtLeast(0.05f)
                        val minS = if (latestIsInfiniteCanvas) 0.10f else 0.35f
                        val maxS = if (latestIsInfiniteCanvas) 13.5f else 8.5f
                        uScale = (uScale * zoomDelta).coerceIn(minS, maxS)
                        val visScale = applyScaleRubberBand(uScale)
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val relCx = centroid.x - cx
                        val relCy = centroid.y - cy
                        val ratio = visScale / prevVis
                        uPanX = relCx - (relCx - uPanX) * ratio + panDelta.x
                        uPanY = relCy - (relCy - uPanY) * ratio + panDelta.y
                        val (maxPx, maxPy) = computeMaxPan(visScale)
                        val visPanX = applyPanRubberBand(uPanX, maxPx, size.width * 0.24f)
                        val visPanY = applyPanRubberBand(uPanY, maxPy, size.height * 0.24f)
                        scope.launch {
                            scaleAnim.snapTo(visScale)
                            panXAnim.snapTo(visPanX)
                            panYAnim.snapTo(visPanY)
                        }
                        velTracker.addPosition(active.first().uptimeMillis, centroid)
                        ev.changes.forEach { it.consume() }
                    } else {
                        val ch = active.first()
                        val delta = ch.position - ch.previousPosition
                        uPanX += delta.x
                        uPanY += delta.y
                        val (maxPx, maxPy) = computeMaxPan(scaleAnim.value)
                        val visPanX = applyPanRubberBand(uPanX, maxPx, size.width * 0.20f)
                        val visPanY = applyPanRubberBand(uPanY, maxPy, size.height * 0.20f)
                        scope.launch {
                            panXAnim.snapTo(visPanX)
                            panYAnim.snapTo(visPanY)
                        }
                        velTracker.addPosition(ch.uptimeMillis, ch.position)
                        ch.consume()
                    }
                }
                val vel = velTracker.calculateVelocity()
                launchButterSettle(velocityX = vel.x * 0.35f, velocityY = vel.y * 0.35f, allowFling = false)
            }

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val pointerType = down.type

                if (pointerType == PointerType.Stylus || pointerType == PointerType.Eraser) {
                    lastStylusActiveMs = System.currentTimeMillis()
                }
                if (shouldRejectTouchForPalm(
                        pointerType = pointerType,
                        stylusOnlyPalmRejection = stylusOnlyPalmRejection,
                        isPalmToolType = false,
                        isCanceledFlag = false,
                        touchMajorPx = 0f,
                        lastStylusActiveMs = lastStylusActiveMs,
                        nowMs = System.currentTimeMillis()
                    )
                ) {
                    return@awaitEachGesture
                }

                latestBoostRefreshRate()
                com.example.core.performance.SilentPerformanceBoosterEngine.pulseHardwareInkBoost()

                val effectiveTool = if (pointerType == PointerType.Eraser) {
                    AnnotationToolType.ERASER
                } else {
                    activeTool
                }
                liveToolOverride = effectiveTool

                val initialTilt = 0f
                val initialOrient = 0f
                val startNorm = screenToNormalizedPage(down.position).copy(
                    pressure = if (pointerType == PointerType.Stylus && down.pressure > 0.04f && down.pressure != 1.0f) {
                        down.pressure.coerceIn(0.28f, 1.45f)
                    } else 0.88f,
                    tilt = initialTilt,
                    orientation = initialOrient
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

                // Handle Tap-Anywhere-To-Paste when Armed in any editing mode
                if (latestIsTapToPasteArmed) {
                    down.consume()
                    soundEngine.triggerHaptic(14L, 75)
                    latestOnPasteAtNormPoint(startNorm)
                    return@awaitEachGesture
                }

                // Handle GOOGLE KEEP / WPS MARQUEE SELECTION, REGION DRAG/RESIZE, 8-HANDLE BOX & 2-FINGER PINCH-TO-ZOOM IN/OUT!
                if (effectiveTool == AnnotationToolType.SELECT) {
                    down.consume()
                    val activeSelIds = if (multiSelectedIds.isNotEmpty()) {
                        multiSelectedIds
                    } else {
                        setOfNotNull(latestSelectedAnnotationId)
                    }
                    val activeSelectedAnns = latestAnnotations
                        .filter { it.id in activeSelIds }
                        .map { pendingCommittedUpdates[it.id]?.first ?: it }
                    val existingRegionBox = liveRegionRectOverride ?: latestSelectedRegionRect
                    val xSpreadScale = if (latestActiveSpread) 0.5f else 1.0f
                    val existingBox = computeSelectionBoundsNorm(activeSelectedAnns, xSpreadScale) ?: existingRegionBox

                    val handleTolX = (32f / (pageRectWidth.coerceAtLeast(1f) * scaleAnim.value.coerceAtLeast(0.2f))).coerceIn(0.022f, 0.095f)
                    val handleTolY = (32f / (pageRectHeight.coerceAtLeast(1f) * scaleAnim.value.coerceAtLeast(0.2f))).coerceIn(0.022f, 0.095f)

                    val hitHandleIndex: Int = if (existingBox != null) {
                        val cx = (existingBox.left + existingBox.right) * 0.5f
                        val cy = (existingBox.top + existingBox.bottom) * 0.5f
                        val handlePoints = listOf(
                            existingBox.left to existingBox.top,     // 0: Top-Left
                            cx to existingBox.top,                   // 1: Top-Center
                            existingBox.right to existingBox.top,    // 2: Top-Right
                            existingBox.left to cy,                  // 3: Mid-Left
                            existingBox.right to cy,                 // 4: Mid-Right
                            existingBox.left to existingBox.bottom,  // 5: Bottom-Left
                            cx to existingBox.bottom,                // 6: Bottom-Center
                            existingBox.right to existingBox.bottom  // 7: Bottom-Right
                        )
                        handlePoints.indexOfFirst { (hx, hy) ->
                            abs(startNorm.x - hx) <= handleTolX && abs(startNorm.y - hy) <= handleTolY
                        }
                    } else -1

                    // 1A-0. Direct Logic-Gate Wire Endpoint Drag when single selected Sticky Note has connector
                    val singleSticky = activeSelectedAnns.singleOrNull()?.takeIf {
                        it.toolType == AnnotationToolType.STICKY_NOTE.name
                    }
                    val singleStickyPayload = singleSticky?.let {
                        StickyNotePayload.decode(it.textContent, it.colorArgb)
                    }?.takeIf { it.hasConnector }
                    if (singleSticky != null && singleStickyPayload != null &&
                        abs(startNorm.x - singleStickyPayload.anchorXNorm) <= handleTolX * 1.15f &&
                        abs(startNorm.y - singleStickyPayload.anchorYNorm) <= handleTolY * 1.15f
                    ) {
                        soundEngine.triggerHaptic(10L, 65)
                        var currentAnn = singleSticky
                        var didMoveWire = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val active = event.changes.filter { it.pressed }
                            if (active.isEmpty()) {
                                event.changes.forEach { it.consume() }
                                break
                            }
                            if (active.size >= 2) break
                            val ch = active.first()
                            ch.consume()
                            latestBoostRefreshRate()
                            val curr = screenToNormalizedPage(ch.position)
                            didMoveWire = true
                            val snapLine = latestPositionedLines.firstOrNull { line ->
                                curr.x in (line.leftNorm - 0.015f)..(line.rightNorm + 0.015f) &&
                                    curr.y in (line.topNorm - 0.015f)..(line.bottomNorm + 0.015f)
                            }
                            val nextAx = if (snapLine != null) {
                                ((snapLine.leftNorm + snapLine.rightNorm) * 0.5f).coerceIn(0.01f, 0.99f)
                            } else {
                                curr.x.coerceIn(0.01f, 0.99f)
                            }
                            val nextAy = if (snapLine != null) {
                                ((snapLine.topNorm + snapLine.bottomNorm) * 0.5f).coerceIn(0.01f, 0.99f)
                            } else {
                                curr.y.coerceIn(0.01f, 0.99f)
                            }
                            val updatedPayload = singleStickyPayload.copy(
                                anchorXNorm = nextAx,
                                anchorYNorm = nextAy,
                                boundLinePreview = snapLine?.text?.take(40) ?: "Custom anchor"
                            )
                            currentAnn = singleSticky.copy(textContent = updatedPayload.encode())
                            liveTransformOverrides = mapOf(currentAnn.id to currentAnn)
                            liveStrokeDrawVersion++
                        }
                        if (didMoveWire) {
                            val pageAnn = fromSpreadToPageAnnotation(currentAnn, latestActiveSpread, pageIndex, latestRightPageIndex)
                            pendingCommittedUpdates[currentAnn.id] = currentAnn to pageAnn
                            liveTransformOverrides = emptyMap()
                            liveStrokeDrawVersion++
                            latestOnUpdateAnnotation(pageAnn)
                        } else {
                            liveTransformOverrides = emptyMap()
                            liveStrokeDrawVersion++
                        }
                        return@awaitEachGesture
                    }

                    // 1A. LIVE 120Hz 8-HANDLE RESIZE (Annotations OR Selected PDF Region Box!)
                    val rawBox = computeRawContentBoundsNorm(activeSelectedAnns, xSpreadScale)
                    if (hitHandleIndex in 0..7 && ((rawBox != null && activeSelectedAnns.isNotEmpty()) || existingRegionBox != null)) {
                        soundEngine.triggerHaptic(10L, 65)
                        val origPointsMap = activeSelectedAnns.associate { it.id to it.getPoints() }
                        var currentOverrides = activeSelectedAnns.associateBy { it.id }
                        val origRegion = existingRegionBox?.let { RectF(it) }
                        var updatedRegion: RectF? = origRegion
                        var didResize = false
                        var switchedToPinch = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val active = event.changes.filter { it.pressed }
                            if (active.isEmpty()) {
                                event.changes.forEach { it.consume() }
                                break
                            }
                            if (active.size >= 2) {
                                switchedToPinch = true
                                liveTransformOverrides = emptyMap()
                                liveRegionRectOverride = null
                                event.changes.forEach { it.consume() }
                                break
                            }
                            val ch = active.first()
                            ch.consume()
                            latestBoostRefreshRate()
                            val curr = screenToNormalizedPage(ch.position)
                            val dragDelta = Offset(curr.x - startNorm.x, curr.y - startNorm.y)
                            if (hypot(dragDelta.x, dragDelta.y) > 0.0004f) {
                                didResize = true
                            }
                            if (rawBox != null && activeSelectedAnns.isNotEmpty()) {
                                val resizedList = resizeAnnotationsByHandle(
                                    selectedAnns = activeSelectedAnns,
                                    origPointsMap = origPointsMap,
                                    rawBounds = rawBox,
                                    handleIndex = hitHandleIndex,
                                    dragDeltaNorm = dragDelta
                                )
                                currentOverrides = resizedList.associateBy { it.id }
                                liveTransformOverrides = currentOverrides
                                liveStrokeDrawVersion++
                            } else if (origRegion != null) {
                                val nextR = resizeRectNormByHandle(
                                    origRect = origRegion,
                                    handleIndex = hitHandleIndex,
                                    dragDeltaNorm = dragDelta,
                                    clampToUnitPage = !latestIsInfiniteCanvas
                                )
                                updatedRegion = nextR
                                liveRegionRectOverride = nextR
                                liveStrokeDrawVersion++
                            }
                        }

                        if (switchedToPinch) {
                            runSelectPinchZoomLoop(scaleAnim.value, panXAnim.value, panYAnim.value)
                            return@awaitEachGesture
                        }
                        if (didResize) {
                            if (rawBox != null && activeSelectedAnns.isNotEmpty()) {
                                val updatedList = currentOverrides.values.map { spreadAnn ->
                                    val pageAnn = fromSpreadToPageAnnotation(spreadAnn, latestActiveSpread, pageIndex, latestRightPageIndex)
                                    pendingCommittedUpdates[spreadAnn.id] = spreadAnn to pageAnn
                                    pageAnn
                                }
                                liveTransformOverrides = emptyMap()
                                liveStrokeDrawVersion++
                                latestOnUpdateAnnotationsBatch(updatedList)
                            } else if (updatedRegion != null) {
                                liveRegionRectOverride = null
                                liveStrokeDrawVersion++
                                latestOnSelectedRegionChange(updatedRegion, emptyList())
                            }
                        }
                        return@awaitEachGesture
                    }

                    // 1B. Check if user touched INSIDE existing Selection Box -> Drag Selected Strokes OR Drag Selected PDF Area Box!
                    val isInsideExistingBox = existingBox != null &&
                        startNorm.x in (existingBox.left - 0.012f)..(existingBox.right + 0.012f) &&
                        startNorm.y in (existingBox.top - 0.012f)..(existingBox.bottom + 0.012f)

                    if (isInsideExistingBox && (activeSelectedAnns.isNotEmpty() || existingRegionBox != null)) {
                        var prevNorm = startNorm
                        var currentOverrides = activeSelectedAnns.associateBy { it.id }
                        var draggingRegion = existingRegionBox?.let { RectF(it) }
                        var movedAny = false
                        var switchedToPinch = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val active = event.changes.filter { it.pressed }
                            if (active.isEmpty()) {
                                event.changes.forEach { it.consume() }
                                break
                            }
                            if (active.size >= 2) {
                                switchedToPinch = true
                                liveTransformOverrides = emptyMap()
                                liveRegionRectOverride = null
                                event.changes.forEach { it.consume() }
                                break
                            }
                            val change = active.first()
                            change.consume()
                            latestBoostRefreshRate()
                            val currNorm = screenToNormalizedPage(change.position)
                            val dnx = currNorm.x - prevNorm.x
                            val dny = currNorm.y - prevNorm.y
                            if (abs(dnx) > 0.0004f || abs(dny) > 0.0004f) {
                                movedAny = true
                                prevNorm = currNorm
                                if (activeSelectedAnns.isNotEmpty()) {
                                    currentOverrides = currentOverrides.mapValues { (_, ann) ->
                                        val shiftedPts = ann.getPoints().map { pt ->
                                            if (latestIsInfiniteCanvas) {
                                                pt.copy(x = pt.x + dnx, y = pt.y + dny)
                                            } else {
                                                pt.copy(
                                                    x = (pt.x + dnx).coerceIn(-2f, 3f),
                                                    y = (pt.y + dny).coerceIn(-2f, 3f)
                                                )
                                            }
                                        }
                                        ann.copy(pointsEncoded = NormalizedPoint.encodeList(shiftedPts))
                                    }
                                    liveTransformOverrides = currentOverrides
                                    liveStrokeDrawVersion++
                                }
                                draggingRegion?.let { reg ->
                                    val w = (reg.right - reg.left).coerceAtLeast(0.02f)
                                    val h = (reg.bottom - reg.top).coerceAtLeast(0.02f)
                                    val nl = if (latestIsInfiniteCanvas) reg.left + dnx else (reg.left + dnx).coerceIn(0f, (1f - w).coerceAtLeast(0f))
                                    val nt = if (latestIsInfiniteCanvas) reg.top + dny else (reg.top + dny).coerceIn(0f, (1f - h).coerceAtLeast(0f))
                                    val movedRect = RectF(nl, nt, nl + w, nt + h)
                                    draggingRegion = movedRect
                                    if (activeSelectedAnns.isEmpty()) {
                                        liveRegionRectOverride = movedRect
                                        liveStrokeDrawVersion++
                                    }
                                }
                            }
                        }
                        if (switchedToPinch) {
                            runSelectPinchZoomLoop(scaleAnim.value, panXAnim.value, panYAnim.value)
                            return@awaitEachGesture
                        }
                        if (movedAny) {
                            if (activeSelectedAnns.isNotEmpty()) {
                                val committed = currentOverrides.values.map { spreadAnn ->
                                    val pageAnn = fromSpreadToPageAnnotation(spreadAnn, latestActiveSpread, pageIndex, latestRightPageIndex)
                                    pendingCommittedUpdates[spreadAnn.id] = spreadAnn to pageAnn
                                    pageAnn
                                }
                                liveTransformOverrides = emptyMap()
                                liveStrokeDrawVersion++
                                latestOnUpdateAnnotationsBatch(committed)
                            } else {
                                liveTransformOverrides = emptyMap()
                                liveStrokeDrawVersion++
                            }
                            if (draggingRegion != null && activeSelectedAnns.isEmpty()) {
                                liveRegionRectOverride = null
                                latestOnSelectedRegionChange(draggingRegion, emptyList())
                            }
                        } else {
                            liveTransformOverrides = emptyMap()
                            liveRegionRectOverride = null
                            liveStrokeDrawVersion++
                        }
                        return@awaitEachGesture
                    }

                    // 1C. Dragging a Marquee Rectangle (supports PDF text/image region copy AND stroke/sub-stroke selection!)
                    // ALSO seamlessly yields to 2-finger pinch-to-zoom in or out at any instant!
                    marqueeStartNorm = startNorm
                    marqueeCurrentNorm = startNorm
                    var maxDragDist = 0f
                    var switchedToPinch = false

                    while (true) {
                        val event = awaitPointerEvent()
                        val active = event.changes.filter { it.pressed }
                        if (active.isEmpty()) {
                            event.changes.forEach { it.consume() }
                            break
                        }
                        if (active.size >= 2) {
                            switchedToPinch = true
                            marqueeStartNorm = null
                            marqueeCurrentNorm = null
                            event.changes.forEach { it.consume() }
                            break
                        }
                        val change = active.first()
                        change.consume()
                        latestBoostRefreshRate()
                        val currNorm = screenToNormalizedPage(change.position)
                        marqueeCurrentNorm = currNorm
                        maxDragDist = max(maxDragDist, hypot(currNorm.x - startNorm.x, currNorm.y - startNorm.y))
                    }

                    if (switchedToPinch) {
                        runSelectPinchZoomLoop(scaleAnim.value, panXAnim.value, panYAnim.value)
                        return@awaitEachGesture
                    }

                    val endNorm = marqueeCurrentNorm ?: startNorm
                    marqueeStartNorm = null
                    marqueeCurrentNorm = null

                    if (maxDragDist < 0.014f) {
                        // Single Tap Selection
                        val hit = findHitAnnotation(startNorm, 0.042f)
                        if (hit != null) {
                            multiSelectedIds = setOf(hit.id)
                            latestOnSelectAnnotation(hit)
                            latestOnSelectedRegionChange(null, listOf(hit.id))
                            soundEngine.triggerHaptic(10L, 60)
                        } else {
                            multiSelectedIds = emptySet()
                            liveRegionRectOverride = null
                            latestOnSelectAnnotation(null)
                            latestOnSelectedRegionChange(null, emptyList())
                        }
                    } else {
                        // Marquee Rectangle Selection (full strokes + sub-stroke cutting + raw PDF area box!)
                        val rawLeft = min(startNorm.x, endNorm.x)
                        val rawRight = max(startNorm.x, endNorm.x)
                        val rawTop = min(startNorm.y, endNorm.y)
                        val rawBottom = max(startNorm.y, endNorm.y)
                        val mLeft = if (latestIsInfiniteCanvas) rawLeft else rawLeft.coerceIn(0f, 0.98f)
                        val mRight = if (latestIsInfiniteCanvas) rawRight else rawRight.coerceIn(mLeft + 0.01f, 1f)
                        val mTop = if (latestIsInfiniteCanvas) rawTop else rawTop.coerceIn(0f, 0.98f)
                        val mBottom = if (latestIsInfiniteCanvas) rawBottom else rawBottom.coerceIn(mTop + 0.01f, 1f)
                        val boxRect = RectF(mLeft, mTop, mRight, mBottom)

                        val fullyInsideIds = mutableSetOf<Long>()
                        val partialCutAnns = mutableListOf<AnnotationEntity>()

                        for (ann in latestAnnotations) {
                            val pts = ann.getPoints()
                            if (pts.isEmpty()) continue
                            val countInside = pts.count { it.x in mLeft..mRight && it.y in mTop..mBottom }
                            if (countInside == pts.size) {
                                fullyInsideIds.add(ann.id)
                            } else if (countInside > 0) {
                                val tool = runCatching { AnnotationToolType.valueOf(ann.toolType) }.getOrNull()
                                val isSplittable = tool?.isFreehandInkTool == true
                                if (isSplittable && pts.size >= 3) {
                                    partialCutAnns.add(ann)
                                } else {
                                    fullyInsideIds.add(ann.id)
                                }
                            }
                        }

                        if (partialCutAnns.isNotEmpty() && fullyInsideIds.isEmpty()) {
                            val removedIds = mutableListOf<Long>()
                            val insideFrags = mutableListOf<AnnotationEntity>()
                            val outsideFrags = mutableListOf<AnnotationEntity>()

                            for (ann in partialCutAnns) {
                                val (wasCut, inList, outList) = splitStrokeByMarqueeBox(ann, mLeft, mTop, mRight, mBottom)
                                if (wasCut && inList.isNotEmpty()) {
                                    removedIds.add(ann.id)
                                    insideFrags.addAll(inList)
                                    outsideFrags.addAll(outList)
                                } else {
                                    fullyInsideIds.add(ann.id)
                                }
                            }

                            if (removedIds.isNotEmpty() && insideFrags.isNotEmpty()) {
                                knownIdsBeforeSplit = latestAnnotations.map { it.id }.toSet()
                                pendingSelectLatestNewSplitCount = insideFrags.size
                                val convertedFrags = (insideFrags + outsideFrags).map {
                                    fromSpreadToPageAnnotation(it, latestActiveSpread, pageIndex, latestRightPageIndex).copy(id = 0L)
                                }
                                latestOnPartialEraseBatch(removedIds, convertedFrags)
                                latestOnSelectedRegionChange(boxRect, emptyList())
                                soundEngine.triggerHaptic(14L, 80)
                            } else if (fullyInsideIds.isNotEmpty()) {
                                multiSelectedIds = fullyInsideIds
                                val firstAnn = latestAnnotations.firstOrNull { it.id in fullyInsideIds }
                                latestOnSelectAnnotation(firstAnn)
                                latestOnSelectedRegionChange(boxRect, fullyInsideIds.toList())
                                soundEngine.triggerHaptic(12L, 70)
                            }
                        } else {
                            val allSelected = fullyInsideIds + partialCutAnns.map { it.id }
                            multiSelectedIds = allSelected
                            val firstAnn = latestAnnotations.firstOrNull { it.id in allSelected }
                            latestOnSelectAnnotation(firstAnn)
                            latestOnSelectedRegionChange(boxRect, allSelected.toList())
                            soundEngine.triggerHaptic(12L, 70)
                        }
                    }
                    return@awaitEachGesture
                }

                // Handle REAL PHYSICAL RUBBER ERASER (Part-by-part stroke splitting + Physics Crumbs + Transparent 3D Glass Globe Cursor!)
                if (effectiveTool == AnnotationToolType.ERASER) {
                    down.consume()
                    val workingList = latestAnnotations.toMutableList()
                    val removedOriginalIds = linkedSetOf<Long>()
                    val nonStrokeRubProgress = mutableMapOf<Long, Float>()
                    var nextTempId = -1L
                    var anyModified = false

                    val aspect = (pageRectWidth / pageRectHeight.coerceAtLeast(1f)).coerceIn(0.45f, 2.2f)
                    val rubberRadiusNormY = (0.010f + (activeStrokeWidth.coerceIn(1.5f, 72f) / 36f) * 0.034f)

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
                            val crumbColor = if (inkColor != null && k % 2 == 0) {
                                val r = ((android.graphics.Color.red(inkColor) * 0.35f) + 235f * 0.65f).toInt().coerceIn(0, 255)
                                val g = ((android.graphics.Color.green(inkColor) * 0.35f) + 210f * 0.65f).toInt().coerceIn(0, 255)
                                val b = ((android.graphics.Color.blue(inkColor) * 0.35f) + 216f * 0.65f).toInt().coerceIn(0, 255)
                                android.graphics.Color.rgb(r, g, b)
                            } else {
                                if (k % 3 == 0) android.graphics.Color.rgb(225, 238, 250)
                                else android.graphics.Color.rgb(240, 244, 248)
                            }
                            eraserCrumbs.add(
                                EraserCrumb(
                                    xNorm = pos.x + (Random.nextFloat() - 0.5f) * rubberRadiusNormY * 0.9f,
                                    yNorm = pos.y + (Random.nextFloat() - 0.5f) * rubberRadiusNormY * 0.9f,
                                    vx = tx,
                                    vy = ty,
                                    sizePx = 2.2f + Random.nextFloat() * 3.4f,
                                    angleDeg = Random.nextFloat() * 360f,
                                    spinVel = (Random.nextFloat() - 0.5f) * 420f,
                                    colorArgb = crumbColor,
                                    bornAtMs = now,
                                    lifeMs = 520L + Random.nextLong(300L)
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
                                        val is2PtImage = ann.toolType == AnnotationToolType.STAMP.name &&
                                            pts.size >= 2 &&
                                            TransparentAssetProcessor.isImageEncoded(ann.textContent)
                                        val is2PtText = (ann.toolType == AnnotationToolType.TEXT.name || ann.toolType == AnnotationToolType.TEXT_EDIT.name) &&
                                            pts.size >= 2
                                        val stickySize = if (ann.toolType == AnnotationToolType.STICKY_NOTE.name) {
                                            StickyNotePayload.decode(ann.textContent, ann.colorArgb).computeBoxSizeNorm(ann.scaleFactor)
                                        } else null
                                        val xSpreadScale = if (latestActiveSpread) 0.5f else 1.0f
                                        val extraW = when {
                                            is2PtImage || is2PtText -> 0f
                                            ann.toolType == AnnotationToolType.STAMP.name || ann.toolType == AnnotationToolType.SIGNATURE.name -> 0.14f * ann.scaleFactor * xSpreadScale
                                            ann.toolType == AnnotationToolType.TEXT.name -> 0.45f * ann.scaleFactor * xSpreadScale
                                            stickySize != null -> stickySize.first * xSpreadScale
                                            else -> 0f
                                        }
                                        val extraH = when {
                                            is2PtImage || is2PtText -> 0f
                                            ann.toolType == AnnotationToolType.STAMP.name || ann.toolType == AnnotationToolType.SIGNATURE.name -> 0.07f * ann.scaleFactor
                                            ann.toolType == AnnotationToolType.TEXT.name -> 0.045f * ann.scaleFactor
                                            stickySize != null -> stickySize.second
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

                        // Process all historical hardware touch points during erasing too!
                        for (h in change.historical) {
                            val hNorm = screenToNormalizedPage(h.position)
                            val hDist = hypot(hNorm.x - prevNorm.x, hNorm.y - prevNorm.y)
                            if (hDist > 0.0010f) {
                                applyRubberSweep(prevNorm, hNorm, 0.65f)
                                prevNorm = hNorm
                            }
                        }

                        val currNorm = screenToNormalizedPage(change.position)
                        val dtMs = (change.uptimeMillis - prevTimeMs).coerceAtLeast(4L)
                        val dx = currNorm.x - prevNorm.x
                        val dy = currNorm.y - prevNorm.y
                        val dist = hypot(dx, dy)
                        eraserCursorNorm = currNorm
                        if (dist > 0.0010f) {
                            val speedNorm = ((dist / (dtMs / 1000f)) / 1.4f).coerceIn(0.18f, 1.0f)
                            val targetTilt = (-22f + (dx / dist) * 24f).coerceIn(-46f, 14f)
                            eraserTiltDeg = eraserTiltDeg * 0.72f + targetTilt * 0.28f
                            eraserRubVelocity = eraserRubVelocity * 0.65f + speedNorm * 0.35f
                            applyRubberSweep(prevNorm, currNorm, speedNorm)
                            prevNorm = currNorm
                            prevTimeMs = change.uptimeMillis
                        }
                    }

                    isPhysicalErasing = false
                    eraserCursorNorm = null
                    eraserRubVelocity = 0f

                    if (anyModified) {
                        val newFragments = workingList.filter { it.id < 0L }.map {
                            fromSpreadToPageAnnotation(it, latestActiveSpread, pageIndex, latestRightPageIndex).copy(id = 0L)
                        }
                        latestOnPartialEraseBatch(removedOriginalIds.toList(), newFragments)
                    }
                    scope.launch {
                        delay(80L)
                        if (!isPhysicalErasing) {
                            erasingLiveAnnotations = null
                        }
                    }
                    return@awaitEachGesture
                }

                // Handle Interactive 3D Geometry Box manipulation (drag, 360° rotate, resize, or 390ms hold for Editor)
                if (handleGeometryToolManipulateIfHit(
                        down = down,
                        isInkDrawingTool = effectiveTool.isFreehandInkTool || effectiveTool == AnnotationToolType.UNDERLINE
                    )
                ) {
                    return@awaitEachGesture
                }

                // Handle Compass 1-Finger Arc / Circle Drawing when Pen/Pencil/Highlighter grabs the Compass Pencil Nib!
                val compassCheckMetrics = if (latestRulerVisible && latestGeometryShape == GeometryToolShape.COMPASS && effectiveTool.isFreehandInkTool) {
                    currentGeometryMetrics()
                } else null
                if (compassCheckMetrics != null &&
                    GeometryBoxPhysics.hitTest(
                        shape = GeometryToolShape.COMPASS,
                        px = startNorm.x * pageRectWidth,
                        py = startNorm.y * pageRectHeight,
                        m = compassCheckMetrics,
                        isInkDrawingTool = true
                    ) == GeometryHitTarget.COMPASS_DRAW_NIB
                ) {
                    down.consume()
                    val pivotX = compassCheckMetrics.cx
                    val pivotY = compassCheckMetrics.cy
                    val radiusPx = compassCheckMetrics.compassRadius
                    var prevTheta = Math.toRadians(latestRulerAngleDeg.toDouble()).toFloat()
                    var totalSweepRad = 0f
                    val startPt = NormalizedPoint(
                        x = ((pivotX + radiusPx * cos(prevTheta)) / pageRectWidth.coerceAtLeast(1f)),
                        y = ((pivotY + radiusPx * sin(prevTheta)) / pageRectHeight.coerceAtLeast(1f)),
                        pressure = 0.68f
                    )
                    livePoints.clear()
                    livePoints.add(startPt)
                    isDrawingLive = true
                    liveGeometryMeasureBadge = "r=${GeometryBoxPhysics.formatMeasurement(radiusPx, latestRulerUnit, pageRectWidth, latestActiveSpread)} · 0°"
                    liveStrokeDrawVersion++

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
                        val curNorm = screenToNormalizedPage(ch.position)
                        val curPx = curNorm.x * pageRectWidth
                        val curPy = curNorm.y * pageRectHeight
                        val nextTheta = atan2(curPy - pivotY, curPx - pivotX)
                        var delta = nextTheta - prevTheta
                        while (delta > PI.toFloat()) delta -= (2.0 * PI).toFloat()
                        while (delta < -PI.toFloat()) delta += (2.0 * PI).toFloat()

                        if (abs(delta) > 0.002f) {
                            val steps = (abs(delta) / 0.032f).toInt().coerceIn(1, 24)
                            for (s in 1..steps) {
                                val t = prevTheta + delta * (s.toFloat() / steps)
                                val sx = pivotX + radiusPx * cos(t)
                                val sy = pivotY + radiusPx * sin(t)
                                livePoints.add(
                                    NormalizedPoint(
                                        x = (sx / pageRectWidth.coerceAtLeast(1f)),
                                        y = (sy / pageRectHeight.coerceAtLeast(1f)),
                                        pressure = 0.68f
                                    )
                                )
                            }
                            totalSweepRad += delta
                            prevTheta = nextTheta
                            latestOnRulerAngleChange(GeometryBoxPhysics.normalizeAngleDeg360(Math.toDegrees(nextTheta.toDouble()).toFloat()))
                            val sweepDeg = abs(Math.toDegrees(totalSweepRad.toDouble())).roundToInt()
                            liveGeometryMeasureBadge = "r=${GeometryBoxPhysics.formatMeasurement(radiusPx, latestRulerUnit, pageRectWidth, latestActiveSpread)} · ${sweepDeg}°"
                            liveStrokeDrawVersion++
                        }
                    }

                    liveGeometryMeasureBadge = null
                    if (livePoints.size >= 3) {
                        val arcAnnotation = AnnotationEntity(
                            documentId = documentId,
                            pageIndex = pageIndex,
                            toolType = effectiveTool.name,
                            colorArgb = activeColorArgb,
                            strokeWidth = activeStrokeWidth,
                            opacity = activeOpacity.coerceIn(0.01f, 1.0f),
                            pointsEncoded = NormalizedPoint.encodeList(livePoints.toList()),
                            textContent = if (effectiveTool == AnnotationToolType.PENCIL) latestActivePencilGrade.encodeTag() else ""
                        )
                        val mappedArc = fromSpreadToPageAnnotation(arcAnnotation, latestActiveSpread, pageIndex, latestRightPageIndex)
                        pendingCommittedAnnotations.add(mappedArc.copy(id = -System.nanoTime()))
                        isDrawingLive = false
                        latestOnCommitAnnotation(mappedArc)
                    } else {
                        isDrawingLive = false
                    }
                    livePoints.clear()
                    liveStrokeDrawVersion++
                    return@awaitEachGesture
                }

                // Check if stroke starts magnetically near any active Geometry Box edge (Ruler top/bottom, Protractor base/arc, or Triangle 3 sides)
                val geomSnapMetrics = if (latestRulerVisible &&
                    (effectiveTool.isFreehandInkTool || effectiveTool == AnnotationToolType.UNDERLINE)
                ) currentGeometryMetrics() else null
                val snapBandPx = (30f / scaleAnim.value.coerceAtLeast(0.25f)).coerceIn(12f, 56f)
                val initialSnap = if (geomSnapMetrics != null) {
                    GeometryBoxPhysics.findSnapProjection(
                        shape = latestGeometryShape,
                        px = startNorm.x * pageRectWidth,
                        py = startNorm.y * pageRectHeight,
                        m = geomSnapMetrics,
                        edgeBandPx = snapBandPx
                    )
                } else null
                val snapToRulerEdge = initialSnap != null
                val lockedSnapEdgeTag = initialSnap?.edgeTag ?: -1
                val snapStartAlongPx = initialSnap?.distanceAlongEdgePx ?: 0f
                activeSnapEdgeTag = lockedSnapEdgeTag

                // Handle Ultra-Smooth 240Hz Hardware-Batched Freehand & Geometric Drawing + Redmi 360ms Hold-to-Shape Snap!
                down.consume()
                val initialPt = if (initialSnap != null) {
                    startNorm.copy(
                        x = (initialSnap.snappedX / pageRectWidth.coerceAtLeast(1f)).coerceIn(0.002f, 0.998f),
                        y = (initialSnap.snappedY / pageRectHeight.coerceAtLeast(1f)).coerceIn(0.002f, 0.998f)
                    )
                } else startNorm
                val timedInkPoints = mutableListOf(TimedInkPoint(initialPt.x, initialPt.y, down.uptimeMillis))
                livePoints.clear()
                livePoints.add(initialPt)
                predictedLiveTipNorm = null
                liveCursorNorm = initialPt
                isDrawingLive = true
                liveStrokeDrawVersion++

                var lastPt = initialPt
                var lastTimeMs = down.uptimeMillis
                var smoothedPressure = initialPt.pressure
                var cancelledForPinch = false
                var cancelledBySystemPalm = false
                var shapeSnappedDuringHold = false
                var holdSnapJob: Job? = null
                var holdAnchorPt = initialPt
                var unclampedScale = scaleAnim.value
                var unclampedPanX = panXAnim.value
                var unclampedPanY = panYAnim.value

                // 1-Finger Hold + 2nd-Finger Swipe Page Turn State (continuous multi-turn even when an annotation tool is selected!)
                var anchorPointerId = down.id
                var anchorDownTimeMs = down.uptimeMillis
                var anchorStartPos = down.position
                var maxAnchorDriftBeforeSecondPx = 0f
                var secondPointerId: androidx.compose.ui.input.pointer.PointerId? = null
                var secondDownTimeMs = 0L
                var secondStartPos = Offset.Zero
                var scaleBeforeSecondFinger = scaleAnim.value
                var panXBeforeSecondFinger = panXAnim.value
                var panYBeforeSecondFinger = panYAnim.value
                var holdSwipeTurnTriggered = false
                var usedHoldSwipeInGesture = false

                val isShapeTool = effectiveTool in listOf(
                    AnnotationToolType.LINE,
                    AnnotationToolType.ARROW,
                    AnnotationToolType.RECTANGLE,
                    AnnotationToolType.CIRCLE,
                    AnnotationToolType.UNDERLINE
                )
                val canHoldToSnapShape = !isShapeTool && !snapToRulerEdge && !latestAutoCleanEnabled &&
                    effectiveTool.isFreehandInkTool

                fun scheduleDrawAndHoldShapeCheck(latestPoint: NormalizedPoint) {
                    if (!canHoldToSnapShape || shapeSnappedDuringHold) return
                    val driftFromAnchor = hypot(latestPoint.x - holdAnchorPt.x, latestPoint.y - holdAnchorPt.y)
                    if (driftFromAnchor > 0.0055f || holdSnapJob == null) {
                        holdAnchorPt = latestPoint
                        holdSnapJob?.cancel()
                        holdSnapJob = scope.launch {
                            // Redmi Notes / Xiaomi Notes 360ms hold-still geometric shape perfection trigger!
                            delay(360L)
                            if (isDrawingLive && !shapeSnappedDuringHold && livePoints.size >= 7) {
                                val recognized = SmartShapeRecognizer.recognize(
                                    points = livePoints.toList(),
                                    preserveBrushTool = effectiveTool
                                )
                                if (recognized != null) {
                                    shapeSnappedDuringHold = true
                                    predictedLiveTipNorm = null
                                    livePoints.clear()
                                    livePoints.addAll(recognized.points)
                                    liveStrokeDrawVersion++
                                    soundEngine.triggerHaptic(20L, 115)
                                }
                            }
                        }
                    }
                }

                while (true) {
                    val event = awaitPointerEvent()
                    val activePointers = event.changes.filter { it.pressed }
                    if (activePointers.isEmpty()) {
                        val upChange = event.changes.firstOrNull()
                        if (upChange != null && !cancelledForPinch && !holdSwipeTurnTriggered && !shapeSnappedDuringHold && livePoints.isNotEmpty()) {
                            val rawUpScreenNorm = screenToNormalizedPage(upChange.position)
                            val rawUpNorm = if (snapToRulerEdge && geomSnapMetrics != null) {
                                val snapUp = GeometryBoxPhysics.findSnapProjection(
                                    shape = latestGeometryShape,
                                    px = rawUpScreenNorm.x * pageRectWidth,
                                    py = rawUpScreenNorm.y * pageRectHeight,
                                    m = geomSnapMetrics,
                                    edgeBandPx = snapBandPx,
                                    lockedEdgeTag = lockedSnapEdgeTag
                                )
                                if (snapUp != null) {
                                    rawUpScreenNorm.copy(
                                        x = (snapUp.snappedX / pageRectWidth.coerceAtLeast(1f)).coerceIn(0.002f, 0.998f),
                                        y = (snapUp.snappedY / pageRectHeight.coerceAtLeast(1f)).coerceIn(0.002f, 0.998f)
                                    )
                                } else rawUpScreenNorm
                            } else rawUpScreenNorm
                            val lastIdx = livePoints.lastIndex
                            val prev = livePoints[lastIdx]
                            val upDist = hypot(rawUpNorm.x - prev.x, rawUpNorm.y - prev.y)
                            if (isShapeTool) {
                                val upPt = rawUpNorm.copy(pressure = prev.pressure, tilt = prev.tilt, orientation = prev.orientation)
                                if (livePoints.size < 2) livePoints.add(upPt) else livePoints[1] = upPt
                            } else if (upDist > 0.00045f && upDist < 0.08f) {
                                val upPt = rawUpNorm.copy(pressure = prev.pressure, tilt = prev.tilt, orientation = prev.orientation)
                                livePoints.add(upPt)
                                timedInkPoints.add(TimedInkPoint(upPt.x, upPt.y, upChange.uptimeMillis))
                            }
                        }
                        event.changes.forEach { it.consume() }
                        break
                    }

                    // Reset Finger-2 state immediately on Finger-2 lift so user can keep Finger 1 held and swipe repeatedly
                    if (activePointers.size == 1 && (secondPointerId != null || holdSwipeTurnTriggered)) {
                        val remaining = activePointers.first()
                        anchorPointerId = remaining.id
                        anchorDownTimeMs = remaining.uptimeMillis
                        anchorStartPos = remaining.position
                        maxAnchorDriftBeforeSecondPx = 0f
                        secondPointerId = null
                        secondStartPos = Offset.Zero
                        holdSwipeTurnTriggered = false
                    }

                    if (holdSwipeTurnTriggered) {
                        event.changes.forEach { it.consume() }
                        continue
                    }

                    // If user places 2 fingers down while annotating, check for 1-finger hold + 2nd-finger swipe OR switch to butter pinch-zoom!
                    if (activePointers.size >= 2) {
                        val anchorChange = activePointers.firstOrNull { it.id == anchorPointerId } ?: activePointers.first()
                        val secondChange = activePointers.firstOrNull { it.id != anchorChange.id } ?: activePointers[1]

                        if (!cancelledForPinch) {
                            cancelledForPinch = true
                            holdSnapJob?.cancel()
                            isDrawingLive = false
                            livePoints.clear()
                            predictedLiveTipNorm = null
                            liveCursorNorm = null
                            liveStrokeDrawVersion++
                            isGestureActive = true
                            settleAnimJob?.cancel()
                            unclampedScale = scaleAnim.value
                            unclampedPanX = panXAnim.value
                            unclampedPanY = panYAnim.value
                        }

                        if (secondPointerId == null || secondChange.id != secondPointerId) {
                            secondPointerId = secondChange.id
                            secondDownTimeMs = secondChange.uptimeMillis
                            secondStartPos = secondChange.position
                            scaleBeforeSecondFinger = scaleAnim.value
                            panXBeforeSecondFinger = panXAnim.value
                            panYBeforeSecondFinger = panYAnim.value
                        }

                        val secondDelayMs = (secondDownTimeMs - anchorDownTimeMs).coerceAtLeast(0L)
                        val anchorDriftNow = max(
                            maxAnchorDriftBeforeSecondPx,
                            hypot(anchorChange.position.x - anchorStartPos.x, anchorChange.position.y - anchorStartPos.y)
                        )
                        val swipeDx = secondChange.position.x - secondStartPos.x
                        val swipeDy = secondChange.position.y - secondStartPos.y

                        val isAnchorHeldForSecondSwipe =
                            !latestIsInfiniteCanvas &&
                                secondDelayMs in 0L..8000L &&
                                anchorDriftNow <= 52f

                        if (isAnchorHeldForSecondSwipe) {
                            val turnDir = detectHoldOneFingerAndSecondFingerSwipeDirection(
                                secondFingerDelayMs = secondDelayMs,
                                anchorMovedPx = anchorDriftNow,
                                swipeDx = swipeDx,
                                swipeDy = swipeDy,
                                maxAnchorMovePx = 52f,
                                maxWindowMs = 8000L
                            )
                            if (turnDir != 0) {
                                holdSwipeTurnTriggered = true
                                usedHoldSwipeInGesture = true
                                isGestureActive = false
                                scope.launch {
                                    scaleAnim.snapTo(scaleBeforeSecondFinger)
                                    panXAnim.snapTo(panXBeforeSecondFinger)
                                    panYAnim.snapTo(panYBeforeSecondFinger)
                                }
                                syncSettledTransform(scaleBeforeSecondFinger, panXBeforeSecondFinger, panYBeforeSecondFinger)
                                triggerAnimatedHoldSwipePageTurn(turnDir, secondChange.position.y)
                                event.changes.forEach { it.consume() }
                                continue
                            }
                            if ((abs(swipeDx) > 10f && abs(swipeDx) > abs(swipeDy) * 1.15f) ||
                                (secondDelayMs >= 95L && abs(swipeDy) < 76f)
                            ) {
                                event.changes.forEach { it.consume() }
                                continue
                            }
                        }

                        latestBoostRefreshRate()
                        val zoomDelta = event.calculateZoom()
                        val panDelta = event.calculatePan()
                        val centroid = event.calculateCentroid(useCurrent = true)

                        val prevVisualScale = scaleAnim.value.coerceAtLeast(0.05f)
                        val minS = if (latestIsInfiniteCanvas) 0.10f else 0.35f
                        val maxS = if (latestIsInfiniteCanvas) 13.5f else 8.5f
                        unclampedScale = (unclampedScale * zoomDelta).coerceIn(minS, maxS)
                        val visualScale = applyScaleRubberBand(unclampedScale)

                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val relCx = centroid.x - cx
                        val relCy = centroid.y - cy
                        val ratio = visualScale / prevVisualScale

                        unclampedPanX = relCx - (relCx - unclampedPanX) * ratio + panDelta.x
                        unclampedPanY = relCy - (relCy - unclampedPanY) * ratio + panDelta.y

                        val (maxPx, maxPy) = computeMaxPan(visualScale)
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
                    if (secondPointerId == null && change.id == anchorPointerId) {
                        val drift = hypot(change.position.x - anchorStartPos.x, change.position.y - anchorStartPos.y)
                        maxAnchorDriftBeforeSecondPx = max(maxAnchorDriftBeforeSecondPx, drift)
                    }
                    if (change.type == PointerType.Stylus || change.type == PointerType.Eraser) {
                        lastStylusActiveMs = System.currentTimeMillis()
                    }
                    change.consume()
                    latestBoostRefreshRate()

                    // If shape already snapped during hold, allow user to lift finger cleanly without distorting the snapped shape
                    if (shapeSnappedDuringHold) {
                        val rawHoldNorm = screenToNormalizedPage(change.position)
                        liveCursorNorm = rawHoldNorm
                        liveStrokeDrawVersion++
                        continue
                    }

                    val isStylus = pointerType == PointerType.Stylus
                    val frameTilt = initialTilt
                    val frameOrient = initialOrient
                    var latestFrameCursor = liveCursorNorm ?: initialPt

                    // Helper to ingest each hardware digitizer sample (both change.historical 240Hz/480Hz samples and change.position)
                    // Mutates plain ArrayList with ZERO Compose state notifications per historical point!
                    fun ingestDigitizerSample(samplePos: Offset, sampleTimeMs: Long, isFinalFrameSample: Boolean) {
                        val rawScreenNorm = screenToNormalizedPage(samplePos)
                        val rawNorm = if (snapToRulerEdge && geomSnapMetrics != null) {
                            val snapPt = GeometryBoxPhysics.findSnapProjection(
                                shape = latestGeometryShape,
                                px = rawScreenNorm.x * pageRectWidth,
                                py = rawScreenNorm.y * pageRectHeight,
                                m = geomSnapMetrics,
                                edgeBandPx = snapBandPx,
                                lockedEdgeTag = lockedSnapEdgeTag
                            )
                            if (snapPt != null) {
                                if (isFinalFrameSample) {
                                    val deltaAlong = abs(snapPt.distanceAlongEdgePx - snapStartAlongPx)
                                    liveGeometryMeasureBadge = if (latestGeometryShape == GeometryToolShape.PROTRACTOR && lockedSnapEdgeTag == 1) {
                                        "${deltaAlong.roundToInt()}° arc"
                                    } else {
                                        GeometryBoxPhysics.formatMeasurement(deltaAlong, latestRulerUnit, pageRectWidth, latestActiveSpread)
                                    }
                                }
                                rawScreenNorm.copy(
                                    x = (snapPt.snappedX / pageRectWidth.coerceAtLeast(1f)).coerceIn(0.002f, 0.998f),
                                    y = (snapPt.snappedY / pageRectHeight.coerceAtLeast(1f)).coerceIn(0.002f, 0.998f)
                                )
                            } else rawScreenNorm
                        } else rawScreenNorm
                        val dtMs = (sampleTimeMs - lastTimeMs).coerceAtLeast(1L)
                        val dist = hypot(rawNorm.x - lastPt.x, rawNorm.y - lastPt.y)
                        val velocityNormPerMs = dist / dtMs.toFloat()

                        smoothedPressure = NaturalHandwritingEngine.computeDynamicPressure(
                            tool = effectiveTool,
                            velocityNormPerMs = velocityNormPerMs,
                            previousSmoothedPressure = smoothedPressure,
                            rawHardwarePressure = change.pressure,
                            isStylus = isStylus,
                            tiltRad = frameTilt
                        )

                        val styledRaw = rawNorm.copy(
                            pressure = smoothedPressure,
                            tilt = frameTilt,
                            orientation = frameOrient
                        )
                        val prevPrev = if (livePoints.size >= 2) livePoints[livePoints.size - 2] else null
                        val currNorm = if (livePoints.size > 1 && !snapToRulerEdge) {
                            NaturalHandwritingEngine.filterPointCornerPreserving(
                                rawPt = styledRaw,
                                prevPt = lastPt,
                                prevPrevPt = prevPrev,
                                velocityNormPerMs = velocityNormPerMs,
                                tool = effectiveTool
                            )
                        } else styledRaw

                        latestFrameCursor = currNorm

                        if (isShapeTool) {
                            if (livePoints.size < 2) livePoints.add(currNorm) else livePoints[1] = currNorm
                        } else if (dist > 0.00055f) {
                            val vx = currNorm.x - lastPt.x
                            val vy = currNorm.y - lastPt.y

                            // Velocity-aware Catmull-Rom interpolation prevents gaps & polygonal edges during very fast handwriting
                            val chord = hypot(vx, vy)
                            if (livePoints.size >= 3 && chord > 0.0072f && !snapToRulerEdge) {
                                val p0 = livePoints[livePoints.size - 3]
                                val p1 = livePoints[livePoints.size - 2]
                                catmullScratch.clear()
                                NaturalHandwritingEngine.interpolateCatmullRomSegment(
                                    p0 = p0,
                                    p1 = p1,
                                    p2 = currNorm,
                                    p3 = currNorm,
                                    maxStepNorm = 0.0068f,
                                    outBuffer = catmullScratch
                                )
                                for (idx in 0 until catmullScratch.size) {
                                    livePoints.add(catmullScratch[idx])
                                }
                            } else {
                                livePoints.add(currNorm)
                            }
                            timedInkPoints.add(TimedInkPoint(currNorm.x, currNorm.y, sampleTimeMs))
                            val prevForPred = lastPt
                            lastPt = currNorm
                            lastTimeMs = sampleTimeMs

                            // Keep live nib strictly locked to true digitizer position so finger/stylus lift has 0.0px retraction jump!
                            if (isFinalFrameSample) {
                                predictedLiveTipNorm = null
                            }
                            scheduleDrawAndHoldShapeCheck(currNorm)

                            if (isFinalFrameSample) {
                                val soundType = when (effectiveTool) {
                                    AnnotationToolType.PENCIL -> WritingSoundType.PENCIL
                                    AnnotationToolType.HIGHLIGHTER, AnnotationToolType.MARKER -> WritingSoundType.HIGHLIGHTER
                                    else -> WritingSoundType.PEN
                                }
                                soundEngine.playWritingStrokeTick(soundType, (dist * 52f).coerceIn(0.2f, 1f))
                            }
                        } else if (isFinalFrameSample) {
                            predictedLiveTipNorm = null
                            scheduleDrawAndHoldShapeCheck(currNorm)
                        }
                    }

                    // 1. Ingest all raw 240Hz/480Hz hardware digitizer historical samples into plain ArrayList
                    val hist = change.historical
                    for (i in 0 until hist.size) {
                        val h = hist[i]
                        ingestDigitizerSample(h.position, h.uptimeMillis, isFinalFrameSample = false)
                    }
                    // 2. Ingest current frame sample
                    ingestDigitizerSample(change.position, change.uptimeMillis, isFinalFrameSample = true)
                    // 3. Single draw-phase invalidation per vsync frame!
                    liveCursorNorm = latestFrameCursor
                    liveStrokeDrawVersion++
                }

                holdSnapJob?.cancel()
                predictedLiveTipNorm = null
                liveCursorNorm = null
                activeSnapEdgeTag = -1
                liveGeometryMeasureBadge = null

                if (holdSwipeTurnTriggered || usedHoldSwipeInGesture) {
                    isDrawingLive = false
                    livePoints.clear()
                    liveStrokeDrawVersion++
                    return@awaitEachGesture
                }

                if (cancelledForPinch) {
                    isDrawingLive = false
                    launchButterSettle(allowFling = false)
                } else if (!cancelledBySystemPalm && livePoints.isNotEmpty()) {
                    var finalTool = effectiveTool
                    var finalStrokeWidth = activeStrokeWidth
                    var finalPoints: List<NormalizedPoint> = if (shapeSnappedDuringHold) {
                        livePoints.toList()
                    } else if (effectiveTool == AnnotationToolType.UNDERLINE && livePoints.size >= 2) {
                        val first = livePoints.first()
                        val last = livePoints.last()
                        listOf(first, last.copy(y = first.y))
                    } else {
                        // Vertex-preserving deterministic entry & exit taper matching drawLiveStrokeDirectOnCanvas 1:1!
                        NaturalHandwritingEngine.applyDeterministicStrokeTaper(livePoints.toList(), effectiveTool)
                    }

                    // 1. Auto-Straighten Highlighter & Underline + Magnetic PDF Text-Line Snap!
                    if (!shapeSnappedDuringHold && latestAutoStraightHighlight &&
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

                    // 2. Optional immediate Auto-Shape Snap toggle (only if user turned on autoShapeSnap in Pro settings)
                    if (!shapeSnappedDuringHold && latestAutoShapeSnap && !latestAutoCleanEnabled &&
                        (effectiveTool.isPenFamilyTool || effectiveTool == AnnotationToolType.PENCIL)
                    ) {
                        val shape = SmartShapeRecognizer.recognize(finalPoints, preserveBrushTool = effectiveTool)
                        if (shape != null) {
                            finalTool = shape.toolType
                            finalPoints = shape.points
                            soundEngine.triggerHaptic(12L, 65)
                        }
                    }

                    val encodedMeta = com.example.core.database.InkGradientPreset.encodeAnnotationMeta(
                        pencilGrade = if (finalTool == AnnotationToolType.PENCIL) latestActivePencilGrade else null,
                        gradientId = latestActiveGradientId
                    )
                    val rawAnnotation = AnnotationEntity(
                        documentId = documentId,
                        pageIndex = pageIndex,
                        toolType = finalTool.name,
                        colorArgb = activeColorArgb,
                        strokeWidth = finalStrokeWidth,
                        opacity = activeOpacity.coerceIn(0.01f, 1.0f),
                        pointsEncoded = NormalizedPoint.encodeList(finalPoints),
                        textContent = encodedMeta
                    )
                    val newAnnotation = fromSpreadToPageAnnotation(
                        rawAnnotation,
                        latestActiveSpread,
                        pageIndex,
                        latestRightPageIndex
                    )

                    // Optimistically freeze the exact stroke onto Layer 1 in the SAME UI frame BEFORE clearing livePoints,
                    // so saving to Room DB in the background NEVER causes any blink, flicker, or line jump!
                    pendingCommittedAnnotations.add(newAnnotation.copy(id = -System.nanoTime()))
                    isDrawingLive = false

                    // 3. Auto-Clean Bangla+English Handwriting -> Typed Computer Font Pipeline!
                    val autoCleanHandler = latestOnCommitAutoCleanStroke
                    if (!shapeSnappedDuringHold && latestAutoCleanEnabled &&
                        autoCleanHandler != null &&
                        (finalTool.isPenFamilyTool || finalTool == AnnotationToolType.PENCIL) &&
                        timedInkPoints.size >= 2
                    ) {
                        autoCleanHandler(newAnnotation, timedInkPoints.toList())
                    } else {
                        latestOnCommitAnnotation(newAnnotation)
                    }
                } else {
                    isDrawingLive = false
                }
                livePoints.clear()
                liveStrokeDrawVersion++
            }
        }
    }

    // Passive Stylus Hover Nib Preview tracker (shows live nib cursor before stylus touches screen)
    val hoverModifier = Modifier.pointerInput(filePath, pageIndex, activeTool) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val first = event.changes.firstOrNull()
                if (first != null && (first.type == PointerType.Stylus || first.type == PointerType.Eraser)) {
                    lastStylusActiveMs = System.currentTimeMillis()
                    if (!first.pressed && (event.type == PointerEventType.Move || event.type == PointerEventType.Enter)) {
                        hoverCursorNorm = screenToNormalizedPage(first.position)
                    } else if (event.type == PointerEventType.Exit || first.pressed) {
                        hoverCursorNorm = null
                    }
                } else if (event.type == PointerEventType.Exit) {
                    hoverCursorNorm = null
                }
            }
        }
    }

    // Outer un-transformed Box handles ALL pointer input cleanly with zero coordinate feedback jitter
    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { canvasSize = it }
            .testTag("pdf_annotation_canvas")
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    latestOnPaneInteracted()
                }
            }
            .then(hoverModifier)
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
                    clip = false
                }
        ) {
            val rightSpreadBmp = rightPageBitmap
            val activeSpread = isDoublePageSpread && rightSpreadBmp != null && !rightSpreadBmp.isRecycled
            val draggingId = draggingAnnotation?.id

            // LAYER 1 (STATIC INDEPENDENT RENDERNODE LAYER): Page Bitmap(s) / Infinite 4-Direction Dot-Grid Paper + Committed Annotations
            // Never reads isDrawingLive or liveStrokeDrawVersion, so Android keeps its RenderNode cached at 120Hz without
            // clipping infinite-canvas zoom-out bounds (which CompositingStrategy.Offscreen would clip to the unscaled box).
            Canvas(modifier = Modifier.fillMaxSize()) {
                val canvas = drawContext.canvas.nativeCanvas
                val availW = size.width
                val availH = size.height
                val currentLiveScale = scaleAnim.value.coerceAtLeast(0.08f)

                val bmpW = pageBitmap?.width?.toFloat() ?: 1440f
                val bmpH = pageBitmap?.height?.toFloat() ?: 2036f
                val bmpPaint = paintCache.bmpPaint.apply {
                    this.colorFilter = colorFilter
                }

                if (activeSpread && rightSpreadBmp != null) {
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

                    canvas.drawRect(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH, paintCache.sheetBgPaint)

                    pageBitmap?.let { bmp ->
                        if (!bmp.isRecycled) {
                            paintCache.reusableRectF.set(drawLeft, drawTop, drawLeft + singleW, drawTop + drawH)
                            canvas.drawBitmap(bmp, null, paintCache.reusableRectF, bmpPaint)
                        }
                    }
                    val tileL = zoomTileBitmap
                    val rectL = zoomTileNormRect
                    if (currentLiveScale > 1.15f && tileL != null && !tileL.isRecycled && rectL != null) {
                        paintCache.reusableTileRectF.set(
                            drawLeft + rectL.left * singleW,
                            drawTop + rectL.top * drawH,
                            drawLeft + rectL.right * singleW,
                            drawTop + rectL.bottom * drawH
                        )
                        canvas.drawBitmap(tileL, null, paintCache.reusableTileRectF, bmpPaint)
                    }

                    val rightLeft = drawLeft + singleW
                    paintCache.reusableRectF.set(rightLeft, drawTop, rightLeft + singleW, drawTop + drawH)
                    canvas.drawBitmap(rightSpreadBmp, null, paintCache.reusableRectF, bmpPaint)
                    val tileR = rightZoomTileBitmap
                    val rectR = rightZoomTileNormRect
                    if (currentLiveScale > 1.15f && tileR != null && !tileR.isRecycled && rectR != null) {
                        paintCache.reusableTileRectF.set(
                            rightLeft + rectR.left * singleW,
                            drawTop + rectR.top * drawH,
                            rightLeft + rectR.right * singleW,
                            drawTop + rectR.bottom * drawH
                        )
                        canvas.drawBitmap(tileR, null, paintCache.reusableTileRectF, bmpPaint)
                    }

                    val spineHalf = (singleW * 0.045f).coerceIn(8f, 34f)
                    paintCache.ensureSpineShader(rightLeft, spineHalf)
                    canvas.drawRect(rightLeft - spineHalf, drawTop, rightLeft + spineHalf, drawTop + drawH, paintCache.spinePaint)

                    val baseSpreadAnns = erasingLiveAnnotations ?: combinedAnnotations
                    val effectiveSpreadAnns = (baseSpreadAnns
                        .filter {
                            it.id != draggingId &&
                                it.id !in liveTransformOverrides &&
                                it.id !in pendingCommittedUpdates
                        }
                        .map { fromSpreadToPageAnnotation(it, true, pageIndex, rightPageIndex) }) +
                        pendingCommittedAnnotations
                    val leftPageAnns = effectiveSpreadAnns.filter { it.pageIndex == pageIndex }
                    val rightPageAnns = effectiveSpreadAnns.filter { it.pageIndex == rightPageIndex }

                    if (leftPageAnns.isNotEmpty()) {
                        canvas.save()
                        canvas.translate(drawLeft, drawTop)
                        pdfEngine.drawAnnotationsOnAndroidCanvas(canvas, singleW, drawH, leftPageAnns)
                        canvas.restore()
                    }
                    if (rightPageAnns.isNotEmpty()) {
                        canvas.save()
                        canvas.translate(rightLeft, drawTop)
                        pdfEngine.drawAnnotationsOnAndroidCanvas(canvas, singleW, drawH, rightPageAnns)
                        canvas.restore()
                    }
                } else {
                    // SINGLE PAGE OR INFINITE 4-DIRECTION FULL-BLEED CANVAS MODE
                    val scale = if (isInfiniteCanvas) {
                        max(availW / bmpW, availH / bmpH)
                    } else {
                        min(availW / bmpW, availH / bmpH) * 0.96f
                    }
                    val drawW = bmpW * scale
                    val drawH = bmpH * scale
                    val drawLeft = (availW - drawW) * 0.5f
                    val drawTop = (availH - drawH) * 0.5f

                    pageRectLeft = drawLeft
                    pageRectTop = drawTop
                    pageRectWidth = drawW
                    pageRectHeight = drawH

                    if (isInfiniteCanvas) {
                        // INFINITE 4-DIRECTION CANVAS (Left, Right, Top, Bottom — extends infinitely across entire viewport!)
                        val cx = availW * 0.5f
                        val cy = availH * 0.5f
                        val px = panXAnim.value
                        val py = panYAnim.value
                        val visLeft = (0f - px - cx) / currentLiveScale + cx - 120f
                        val visRight = (availW - px - cx) / currentLiveScale + cx + 120f
                        val visTop = (0f - py - cy) / currentLiveScale + cy - 120f
                        val visBottom = (availH - py - cy) / currentLiveScale + cy + 120f

                        val isWarmCream = notebookPaperStyle == com.example.core.database.NotebookPaperStyle.CREAM_PAPER
                        val bgColor = when {
                            isWarmCream -> android.graphics.Color.rgb(253, 248, 238)
                            else -> android.graphics.Color.rgb(250, 250, 248)
                        }
                        paintCache.infiniteBgPaint.color = bgColor
                        canvas.drawRect(visLeft, visTop, visRight, visBottom, paintCache.infiniteBgPaint)

                        // If an imported PDF page bitmap exists on this page, render it cleanly at the origin sheet
                        if (notebookPaperStyle == null && pageBitmap != null && !pageBitmap.isRecycled) {
                            paintCache.reusableRectF.set(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH)
                            canvas.drawBitmap(pageBitmap, null, paintCache.reusableRectF, bmpPaint)
                        }

                        // Procedural Infinite Paper Pattern (Redmi Notes Micro-Dot Matrix, Ruled Lines, or Graph Grid in all 4 directions!)
                        val effectivePaperStyle = notebookPaperStyle ?: com.example.core.database.NotebookPaperStyle.DOTTED_MATRIX
                        val baseStep = (drawW / 32f).coerceIn(22f, 46f)
                        val visualStep = if (baseStep * currentLiveScale < 11f) baseStep * 2f else baseStep

                        when (effectivePaperStyle) {
                            com.example.core.database.NotebookPaperStyle.DOTTED_MATRIX,
                            com.example.core.database.NotebookPaperStyle.BLANK_WHITE,
                            com.example.core.database.NotebookPaperStyle.CREAM_PAPER -> {
                                // Redmi Notes / Xiaomi Notes subtle micro-dot grid across the entire infinite canvas
                                val dotPaint = paintCache.dotPaint.apply {
                                    color = android.graphics.Color.argb(62, 140, 146, 156)
                                }
                                val dotRadius = (1.35f / currentLiveScale.coerceIn(0.45f, 2.2f)).coerceIn(0.75f, 2.4f)
                                val startCol = kotlin.math.floor((visLeft - drawLeft) / visualStep).toInt()
                                val endCol = kotlin.math.ceil((visRight - drawLeft) / visualStep).toInt()
                                val startRow = kotlin.math.floor((visTop - drawTop) / visualStep).toInt()
                                val endRow = kotlin.math.ceil((visBottom - drawTop) / visualStep).toInt()
                                // Cap iteration count for extreme zoom-out safety
                                val colStride = max(1, (endCol - startCol) / 65)
                                val rowStride = max(1, (endRow - startRow) / 85)
                                var r = startRow
                                while (r <= endRow) {
                                    val y = drawTop + r * visualStep
                                    var c = startCol
                                    while (c <= endCol) {
                                        val x = drawLeft + c * visualStep
                                        canvas.drawCircle(x, y, dotRadius, dotPaint)
                                        c += colStride
                                    }
                                    r += rowStride
                                }
                            }
                            com.example.core.database.NotebookPaperStyle.LINED_RULED -> {
                                val lineStep = (drawH / 26f).coerceIn(32f, 58f)
                                val rulePaint = paintCache.rulePaint.apply {
                                    color = if (isWarmCream) {
                                        android.graphics.Color.argb(80, 180, 142, 92)
                                    } else {
                                        android.graphics.Color.argb(72, 148, 163, 184)
                                    }
                                    strokeWidth = (1.1f / currentLiveScale).coerceIn(0.6f, 2.0f)
                                }
                                val startRow = kotlin.math.floor((visTop - drawTop) / lineStep).toInt()
                                val endRow = kotlin.math.ceil((visBottom - drawTop) / lineStep).toInt()
                                val rowStride = max(1, (endRow - startRow) / 90)
                                var r = startRow
                                while (r <= endRow) {
                                    val y = drawTop + r * lineStep
                                    canvas.drawLine(visLeft, y, visRight, y, rulePaint)
                                    r += rowStride
                                }
                            }
                            com.example.core.database.NotebookPaperStyle.GRID_GRAPH -> {
                                val gridPaint = paintCache.gridPaint.apply {
                                    color = android.graphics.Color.argb(55, 148, 163, 184)
                                    strokeWidth = (1.0f / currentLiveScale).coerceIn(0.55f, 1.8f)
                                }
                                val startCol = kotlin.math.floor((visLeft - drawLeft) / visualStep).toInt()
                                val endCol = kotlin.math.ceil((visRight - drawLeft) / visualStep).toInt()
                                val startRow = kotlin.math.floor((visTop - drawTop) / visualStep).toInt()
                                val endRow = kotlin.math.ceil((visBottom - drawTop) / visualStep).toInt()
                                val colStride = max(1, (endCol - startCol) / 70)
                                val rowStride = max(1, (endRow - startRow) / 90)
                                var c = startCol
                                while (c <= endCol) {
                                    val x = drawLeft + c * visualStep
                                    canvas.drawLine(x, visTop, x, visBottom, gridPaint)
                                    c += colStride
                                }
                                var r = startRow
                                while (r <= endRow) {
                                    val y = drawTop + r * visualStep
                                    canvas.drawLine(visLeft, y, visRight, y, gridPaint)
                                    r += rowStride
                                }
                            }
                        }
                    } else {
                        // Standard Framed PDF Page Backdrop
                        canvas.drawRect(drawLeft - 2f, drawTop + 3f, drawLeft + drawW + 2f, drawTop + drawH + 5f, paintCache.borderShadowPaint)
                        canvas.drawRect(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH, paintCache.sheetBgPaint)

                        // 1. Base HD PDF Page Bitmap
                        pageBitmap?.let { bmp ->
                            if (!bmp.isRecycled) {
                                paintCache.reusableRectF.set(drawLeft, drawTop, drawLeft + drawW, drawTop + drawH)
                                canvas.drawBitmap(bmp, null, paintCache.reusableRectF, bmpPaint)
                            }
                        }

                        // 2. Google Drive-Style Zero-Quality-Drop Zoom Vector Tile Overlay
                        val tileBmp = zoomTileBitmap
                        val tileNorm = zoomTileNormRect
                        if (currentLiveScale > 1.15f && tileBmp != null && !tileBmp.isRecycled && tileNorm != null) {
                            paintCache.reusableTileRectF.set(
                                drawLeft + tileNorm.left * drawW,
                                drawTop + tileNorm.top * drawH,
                                drawLeft + tileNorm.right * drawW,
                                drawTop + tileNorm.bottom * drawH
                            )
                            canvas.drawBitmap(tileBmp, null, paintCache.reusableTileRectF, bmpPaint)
                        }
                    }

                    // 3. Committed Vector Annotations (excludes actively moved/resized items so Layer 2 renders them with zero ghosting!)
                    val baseAnnotations = erasingLiveAnnotations ?: annotations
                    val staticAnns = baseAnnotations
                        .filter {
                            it.id != draggingId &&
                                it.id !in liveTransformOverrides &&
                                it.id !in pendingCommittedUpdates
                        } + pendingCommittedAnnotations.filter { it.pageIndex == pageIndex }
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

            // LAYER 2 (120Hz/240Hz ULTRA-FAST LIVE OVERLAY LAYER): Zero-Alloc Active Stroke, Glass Ball Eraser, Google Keep 8-Handle Selection Box
            run {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    // Read liveStrokeDrawVersion strictly inside the DrawScope so 240Hz digitizer batches trigger
                    // a single draw-phase invalidation per 120Hz vsync frame with zero Composable recomposition!
                    val drawTick = liveStrokeDrawVersion
                    if (drawTick < 0) return@Canvas
                    val canvas = drawContext.canvas.nativeCanvas
                    val currentLiveScale = scaleAnim.value.coerceAtLeast(0.15f)
                    val drawLeft = pageRectLeft
                    val drawTop = pageRectTop
                    val drawW = pageRectWidth
                    val drawH = pageRectHeight
                    if (drawW <= 2f || drawH <= 2f) return@Canvas

                    canvas.save()
                    canvas.translate(drawLeft, drawTop)

                    // 1. Currently dragged single annotation (120Hz local preview; spread-safe width & coordinate parity)
                    draggingAnnotation?.let { dragged ->
                        if (activeSpread) {
                            val singleW = drawW * 0.5f
                            val mapped = fromSpreadToPageAnnotation(dragged, true, pageIndex, rightPageIndex)
                            val isRight = rightPageIndex >= 0 && mapped.pageIndex == rightPageIndex
                            canvas.save()
                            if (isRight) canvas.translate(singleW, 0f)
                            pdfEngine.drawAnnotationsOnAndroidCanvas(
                                canvas = canvas,
                                width = singleW,
                                height = drawH,
                                annotations = listOf(mapped)
                            )
                            canvas.restore()
                        } else {
                            pdfEngine.drawAnnotationsOnAndroidCanvas(
                                canvas = canvas,
                                width = drawW,
                                height = drawH,
                                annotations = listOf(dragged)
                            )
                        }
                    }

                    // 1B. Live 120Hz moved/resized annotations & zero-ghost pending DB commits rendered exclusively on Layer 2
                    if (liveTransformOverrides.isNotEmpty() || pendingCommittedUpdates.isNotEmpty()) {
                        val overlayAnns = LinkedHashMap<Long, AnnotationEntity>(
                            pendingCommittedUpdates.size + liveTransformOverrides.size
                        ).apply {
                            pendingCommittedUpdates.forEach { (id, pair) -> put(id, pair.first) }
                            liveTransformOverrides.forEach { (id, ann) -> put(id, ann) }
                        }.values.filter { it.id != draggingAnnotation?.id }
                        if (overlayAnns.isNotEmpty()) {
                            if (activeSpread) {
                                val singleW = drawW * 0.5f
                                val mappedAll = overlayAnns.map {
                                    fromSpreadToPageAnnotation(it, true, pageIndex, rightPageIndex)
                                }
                                val leftLive = mappedAll.filter { it.pageIndex == pageIndex }
                                val rightLive = mappedAll.filter { it.pageIndex == rightPageIndex }
                                if (leftLive.isNotEmpty()) {
                                    pdfEngine.drawAnnotationsOnAndroidCanvas(canvas, singleW, drawH, leftLive)
                                }
                                if (rightLive.isNotEmpty()) {
                                    canvas.save()
                                    canvas.translate(singleW, 0f)
                                    pdfEngine.drawAnnotationsOnAndroidCanvas(canvas, singleW, drawH, rightLive)
                                    canvas.restore()
                                }
                            } else {
                                pdfEngine.drawAnnotationsOnAndroidCanvas(canvas, drawW, drawH, overlayAnns)
                            }
                        }
                    }

                    // 2. Single Live Active Stroke while drawing — ZERO String encoding/decoding, + 1-Frame Hardware Predicted Tip!
                    // In 2-page spread mode, width = 2*singleW so spreadStrokeScale = 0.5f yields exact 1:1 stroke width with Layer 1!
                    if (isDrawingLive && livePoints.isNotEmpty()) {
                        val effTool = liveToolOverride ?: activeTool
                        val spreadStrokeScale = if (activeSpread) 0.5f else 1.0f
                        pdfEngine.drawLiveStrokeDirectOnCanvas(
                            canvas = canvas,
                            width = drawW,
                            height = drawH,
                            tool = effTool,
                            colorArgb = activeColorArgb,
                            strokeWidth = activeStrokeWidth * spreadStrokeScale,
                            opacity = activeOpacity.coerceIn(0.01f, 1.0f),
                            points = livePoints,
                            predictedTip = predictedLiveTipNorm,
                            pencilGrade = activePencilGrade,
                            gradientPreset = com.example.core.database.InkGradientPreset.fromId(activeGradientId)
                        )
                    }

                    // 3. Interactive Editable Text Line Dashed Overlays (when TEXT_EDIT tool is active)
                    if (activeTool == AnnotationToolType.TEXT_EDIT && positionedTextLines.isNotEmpty()) {
                        paintCache.ensureDashEffects(currentLiveScale)
                        val lineBoxPaint = paintCache.lineBoxPaint.apply {
                            strokeWidth = (1.6f / currentLiveScale).coerceAtLeast(0.7f)
                            pathEffect = paintCache.lastLineDashEffect
                        }
                        val lineFillPaint = paintCache.lineFillPaint
                        for (line in positionedTextLines) {
                            paintCache.reusableRectF.set(
                                line.leftNorm * drawW - 3f,
                                line.topNorm * drawH - 2f,
                                line.rightNorm * drawW + 3f,
                                line.bottomNorm * drawH + 2f
                            )
                            canvas.drawRoundRect(paintCache.reusableRectF, 4f, 4f, lineFillPaint)
                            canvas.drawRoundRect(paintCache.reusableRectF, 4f, 4f, lineBoxPaint)
                        }
                    }

                    // 4. Live Tactile Nib Cursor Ring while Drawing OR Stylus Hovering
                    val displayCursor = if (isDrawingLive) liveCursorNorm else hoverCursorNorm
                    displayCursor?.let { cur ->
                        val isHoverOnly = !isDrawingLive
                        if (!isHoverOnly || activeTool != AnnotationToolType.NONE) {
                            val cx = cur.x * drawW
                            val cy = cur.y * drawH
                            val spreadFactor = if (activeSpread) 0.5f else 1.0f
                            val radius = ((activeStrokeWidth * (drawW * spreadFactor / 600f) * cur.pressure) * 0.55f + 5f).coerceIn(5f, 28f)
                            val ringPaint = paintCache.cursorRingPaint.apply {
                                color = if (activeTool == AnnotationToolType.ERASER) android.graphics.Color.rgb(56, 189, 248) else activeColorArgb
                                alpha = if (isHoverOnly) 125 else 155
                                strokeWidth = (if (isHoverOnly) 1.4f else 1.8f) / currentLiveScale
                            }
                            canvas.drawCircle(cx, cy, radius, ringPaint)
                        }
                    }

                    // 4B. TRANSPARENT 3D CRYSTAL GLASS BALL / GLOBE ERASER CURSOR ("like a glass ball") + Subtle Dust Crumbs!
                    if (eraserCrumbs.isNotEmpty() || (isPhysicalErasing && eraserCursorNorm != null)) {
                        val nowTick = eraserPhysicsTick.coerceAtLeast(System.currentTimeMillis())
                        if (eraserCrumbs.isNotEmpty()) {
                            val crumbFill = paintCache.crumbFillPaint
                            for (c in eraserCrumbs) {
                                val lifeRatio = (1f - (nowTick - c.bornAtMs).toFloat() / c.lifeMs).coerceIn(0f, 1f)
                                if (lifeRatio <= 0.02f) continue
                                val px = c.xNorm * drawW
                                val py = c.yNorm * drawH
                                val sz = (c.sizePx / currentLiveScale).coerceIn(1.4f, 5.5f)
                                canvas.save()
                                canvas.translate(px, py)
                                canvas.rotate(c.angleDeg)
                                crumbFill.color = c.colorArgb
                                crumbFill.alpha = (lifeRatio * 185).toInt().coerceIn(8, 185)
                                paintCache.reusableRectF.set(-sz, -sz * 0.58f, sz, sz * 0.58f)
                                canvas.drawRoundRect(paintCache.reusableRectF, sz * 0.5f, sz * 0.5f, crumbFill)
                                canvas.restore()
                            }
                        }

                        // Transparent 3D Crystal Glass Ball / Globe Circle at Touch Position ("like a glass ball")
                        if (isPhysicalErasing) {
                            eraserCursorNorm?.let { cur ->
                                val ex = cur.x * drawW
                                val ey = cur.y * drawH
                                val globeRadius = ((0.012f + (activeStrokeWidth.coerceIn(1.5f, 72f) / 36f) * 0.034f) * drawH)
                                    .coerceAtLeast(16f / currentLiveScale)

                                // 1. Soft refractive outer glass aura shadow on paper
                                val auraPaint = paintCache.glassAuraPaint.apply {
                                    shader = android.graphics.RadialGradient(
                                        ex + globeRadius * 0.14f,
                                        ey + globeRadius * 0.18f,
                                        globeRadius * 1.15f,
                                        intArrayOf(
                                            android.graphics.Color.argb(34, 15, 23, 42),
                                            android.graphics.Color.argb(14, 56, 189, 248),
                                            android.graphics.Color.TRANSPARENT
                                        ),
                                        floatArrayOf(0.55f, 0.85f, 1.0f),
                                        android.graphics.Shader.TileMode.CLAMP
                                    )
                                }
                                canvas.drawCircle(ex + globeRadius * 0.08f, ey + globeRadius * 0.10f, globeRadius * 1.15f, auraPaint)

                                // 2. Transparent 3D Glass Sphere Body (crystal clear center so ink underneath is 100% visible, refractive glass edge)
                                val sphereBodyPaint = paintCache.glassSpherePaint.apply {
                                    shader = android.graphics.RadialGradient(
                                        ex - globeRadius * 0.30f,
                                        ey - globeRadius * 0.32f,
                                        globeRadius * 1.32f,
                                        intArrayOf(
                                            android.graphics.Color.argb(72, 255, 255, 255),
                                            android.graphics.Color.argb(18, 224, 242, 254),
                                            android.graphics.Color.argb(26, 125, 211, 252),
                                            android.graphics.Color.argb(92, 56, 189, 248)
                                        ),
                                        floatArrayOf(0.0f, 0.45f, 0.82f, 1.0f),
                                        android.graphics.Shader.TileMode.CLAMP
                                    )
                                }
                                canvas.drawCircle(ex, ey, globeRadius, sphereBodyPaint)

                                // 3. Bottom-Right Internal Glass Caustic Reflection Glow
                                val causticPaint = paintCache.glassCausticPaint.apply {
                                    shader = android.graphics.RadialGradient(
                                        ex + globeRadius * 0.36f,
                                        ey + globeRadius * 0.38f,
                                        globeRadius * 0.58f,
                                        intArrayOf(
                                            android.graphics.Color.argb(86, 186, 230, 253),
                                            android.graphics.Color.argb(24, 125, 211, 252),
                                            android.graphics.Color.TRANSPARENT
                                        ),
                                        floatArrayOf(0.0f, 0.6f, 1.0f),
                                        android.graphics.Shader.TileMode.CLAMP
                                    )
                                }
                                canvas.drawCircle(ex, ey, globeRadius * 0.96f, causticPaint)

                                // 4. Crisp Dual-Layer Refractive Crystal Rim (Outer Cyan-White Glass Edge + Inner Fresnel Ring)
                                val outerRimPaint = paintCache.glassOuterRimPaint.apply {
                                    strokeWidth = (2.0f / currentLiveScale).coerceAtLeast(1.0f)
                                }
                                val innerFresnelPaint = paintCache.glassFresnelPaint.apply {
                                    strokeWidth = (1.3f / currentLiveScale).coerceAtLeast(0.7f)
                                }
                                canvas.drawCircle(ex, ey, globeRadius, outerRimPaint)
                                canvas.drawCircle(ex, ey, globeRadius * 0.94f, innerFresnelPaint)

                                // 5. Top-Left 3D Curved Glass Specular Highlight Arc & Pinpoint Glint Dot
                                val specArcPaint = paintCache.glassSpecArcPaint.apply {
                                    strokeWidth = (globeRadius * 0.13f).coerceIn(2.0f / currentLiveScale, 6.5f / currentLiveScale)
                                }
                                val arcInset = globeRadius * 0.24f
                                paintCache.reusableArcRectF.set(
                                    ex - globeRadius + arcInset,
                                    ey - globeRadius + arcInset,
                                    ex + globeRadius - arcInset,
                                    ey + globeRadius - arcInset
                                )
                                canvas.drawArc(paintCache.reusableArcRectF, 196f, 52f, false, specArcPaint)

                                canvas.drawCircle(
                                    ex - globeRadius * 0.22f,
                                    ey - globeRadius * 0.56f,
                                    (globeRadius * 0.065f).coerceAtLeast(1.6f / currentLiveScale),
                                    paintCache.glassGlintPaint
                                )
                            }
                        }
                    }

                    // 5. Interactive 3D Physical Geometry Box (Ruler, Protractor/Chhada, 45° & 30-60° Set Squares, Compass)
                    if (rulerOverlayVisible) {
                        val metrics = GeometryBoxPhysics.computeMetrics(
                            shape = geometryShape,
                            centerXNorm = rulerCenterXNorm,
                            centerYNorm = rulerCenterYNorm,
                            angleDeg = rulerAngleDeg,
                            scale = rulerScale,
                            pageW = drawW,
                            pageH = drawH,
                            zoomScale = currentLiveScale
                        )
                        GeometryBoxCanvasRenderer.drawGeometryTool(
                            canvas = canvas,
                            cache = geometryPaintCache,
                            shape = geometryShape,
                            unit = rulerUnit,
                            transparency = rulerTransparency,
                            m = metrics,
                            pageWidthPx = drawW,
                            zoomScale = currentLiveScale,
                            isDoubleSpread = activeSpread,
                            activeSnapEdgeTag = activeSnapEdgeTag,
                            liveMeasureBadgeText = liveGeometryMeasureBadge
                        )
                    }

                    // 6. Presentation Laser Pointer Glowing Fading Comet Trail
                    if (laserTrail.isNotEmpty()) {
                        val now = laserAnimTick.coerceAtLeast(System.currentTimeMillis())
                        val trailCopy = laserTrail.toList()
                        val outerGlow = paintCache.laserGlowPaint
                        val innerCore = paintCache.laserCorePaint
                        for (i in 1 until trailCopy.size) {
                            val p0 = trailCopy[i - 1]
                            val p1 = trailCopy[i]
                            val ageRatio = (1f - (now - p1.createdAtMs) / 1050f).coerceIn(0f, 1f)
                            if (ageRatio <= 0.02f) continue
                            outerGlow.color = android.graphics.Color.argb((ageRatio * 130).toInt(), 255, 42, 85)
                            outerGlow.strokeWidth = (18f * ageRatio + 4f) / currentLiveScale
                            innerCore.color = android.graphics.Color.argb((ageRatio * 255).toInt(), 255, 245, 245)
                            innerCore.strokeWidth = (6.5f * ageRatio + 1.5f) / currentLiveScale
                            canvas.drawLine(p0.xNorm * drawW, p0.yNorm * drawH, p1.xNorm * drawW, p1.yNorm * drawH, outerGlow)
                            canvas.drawLine(p0.xNorm * drawW, p0.yNorm * drawH, p1.xNorm * drawW, p1.yNorm * drawH, innerCore)
                        }
                        trailCopy.lastOrNull()?.let { head ->
                            val headAge = (1f - (now - head.createdAtMs) / 1050f).coerceIn(0f, 1f)
                            if (headAge > 0.05f) {
                                val dotPaint = paintCache.laserDotPaint
                                dotPaint.color = android.graphics.Color.argb((headAge * 185).toInt(), 255, 36, 80)
                                canvas.drawCircle(head.xNorm * drawW, head.yNorm * drawH, 13f / currentLiveScale, dotPaint)
                                dotPaint.color = android.graphics.Color.argb((headAge * 255).toInt(), 255, 255, 255)
                                canvas.drawCircle(head.xNorm * drawW, head.yNorm * drawH, 5.5f / currentLiveScale, dotPaint)
                            }
                        }
                    }

                    // 7A. Live Marquee Selection Drag Rectangle (Google Keep Dashed Blue Selection Box)
                    val mStart = marqueeStartNorm
                    val mCurr = marqueeCurrentNorm
                    if (mStart != null && mCurr != null) {
                        val leftPx = min(mStart.x, mCurr.x) * drawW
                        val rightPx = max(mStart.x, mCurr.x) * drawW
                        val topPx = min(mStart.y, mCurr.y) * drawH
                        val bottomPx = max(mStart.y, mCurr.y) * drawH
                        paintCache.ensureDashEffects(currentLiveScale)
                        val marqueeStroke = paintCache.marqueeStrokePaint.apply {
                            strokeWidth = 2.0f / currentLiveScale
                            pathEffect = paintCache.lastMarqueeDashEffect
                        }
                        canvas.drawRect(leftPx, topPx, rightPx, bottomPx, paintCache.marqueeFillPaint)
                        canvas.drawRect(leftPx, topPx, rightPx, bottomPx, marqueeStroke)
                    }

                    // 7B. GOOGLE KEEP BLUE SELECTION BOUNDING BOX (Supports Annotations OR PDF Region Copy Box with 8 Solid Resize Handles!)
                    val activeSelIds = if (multiSelectedIds.isNotEmpty()) {
                        multiSelectedIds
                    } else {
                        setOfNotNull(selectedAnnotationId)
                    }
                    val activeRegionNormBox = liveRegionRectOverride ?: selectedRegionRectNorm
                    val activeSpreadXScale = if (activeSpread) 0.5f else 1.0f
                    val selectedAnnsForBox = if (activeSelIds.isNotEmpty()) {
                        combinedAnnotations
                            .filter { it.id in activeSelIds }
                            .map {
                                liveTransformOverrides[it.id]
                                    ?: pendingCommittedUpdates[it.id]?.first
                                    ?: (draggingAnnotation?.takeIf { d -> d.id == it.id } ?: it)
                            }
                    } else emptyList()
                    val normBox = if (selectedAnnsForBox.isNotEmpty()) {
                        computeSelectionBoundsNorm(selectedAnnsForBox, activeSpreadXScale) ?: activeRegionNormBox
                    } else {
                        activeRegionNormBox
                    }
                    if (normBox != null) {
                        val minX = normBox.left * drawW
                        val maxX = normBox.right * drawW
                        val minY = normBox.top * drawH
                        val maxY = normBox.bottom * drawH
                        val midX = (minX + maxX) * 0.5f
                        val midY = (minY + maxY) * 0.5f

                        // Subtle translucent selection tint when boxing a PDF text/image area
                        if (activeSelIds.isEmpty()) {
                            canvas.drawRect(minX, minY, maxX, maxY, paintCache.marqueeFillPaint)
                        }

                        val frameStrokePaint = paintCache.frameStrokePaint.apply {
                            strokeWidth = (2.2f / currentLiveScale).coerceAtLeast(1.1f)
                        }
                        val handleFillPaint = paintCache.handleFillPaint
                        val handleBorderPaint = paintCache.handleBorderPaint.apply {
                            strokeWidth = (1.3f / currentLiveScale).coerceAtLeast(0.6f)
                        }

                        canvas.drawRect(minX, minY, maxX, maxY, frameStrokePaint)
                        val stemLen = (24f / currentLiveScale).coerceAtLeast(10f)
                        canvas.drawLine(midX, minY - stemLen, midX, minY, frameStrokePaint)

                        val halfHandle = (7.5f / currentLiveScale).coerceIn(3.5f, 16f)
                        val handleCenters = arrayOf(
                            minX to minY,
                            midX to minY,
                            maxX to minY,
                            minX to midY,
                            maxX to midY,
                            minX to maxY,
                            midX to maxY,
                            maxX to maxY
                        )
                        for ((hx, hy) in handleCenters) {
                            paintCache.reusableRectF.set(hx - halfHandle, hy - halfHandle, hx + halfHandle, hy + halfHandle)
                            canvas.drawRect(paintCache.reusableRectF, handleFillPaint)
                            canvas.drawRect(paintCache.reusableRectF, handleBorderPaint)
                        }

                        // Highlight draggable cyan wire endpoint handle when a connected sticky note is selected
                        val singleStickySel = selectedAnnsForBox.singleOrNull()?.takeIf {
                            it.toolType == AnnotationToolType.STICKY_NOTE.name
                        }
                        if (singleStickySel != null) {
                            val sp = StickyNotePayload.decode(singleStickySel.textContent, singleStickySel.colorArgb)
                            if (sp.hasConnector) {
                                val ax = sp.anchorXNorm * drawW
                                val ay = sp.anchorYNorm * drawH
                                canvas.drawCircle(ax, ay, halfHandle * 1.45f, handleFillPaint)
                                canvas.drawCircle(ax, ay, halfHandle * 1.45f, handleBorderPaint)
                            }
                        }
                    }

                    canvas.restore()
                }
            }

            // LAYER 3 (120Hz 3D PHYSICAL BOOK PAGE-CURL OVERLAY FOR HOLD-SWIPE TURNS WHILE ZOOMED / IN LANDSCAPE)
            if (isAnimatingHoldSwipeTurn && !isInfiniteCanvas) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = pageRectWidth.coerceAtLeast(1f)
                    val h = pageRectHeight.coerceAtLeast(1f)
                    if (w > 4f && h > 4f) {
                        val canvas = drawContext.canvas.nativeCanvas
                        val bmpPaint = paintCache.bmpPaint.apply {
                            this.colorFilter = colorFilter
                        }
                        val spreadAnim = holdSwipeTurnWasSpread
                        val topBmp = if (holdSwipeTurnForward) holdSwipeOldLeftBmp else pageBitmap
                        val topRightBmp = if (holdSwipeTurnForward) holdSwipeOldRightBmp else rightPageBitmap
                        val underBmp = if (holdSwipeTurnForward) pageBitmap else holdSwipeOldLeftBmp
                        val underRightBmp = if (holdSwipeTurnForward) rightPageBitmap else holdSwipeOldRightBmp

                        canvas.save()
                        canvas.translate(pageRectLeft, pageRectTop)
                        com.example.reader.curl.render3DPageCurlGeometry(
                            canvas = canvas,
                            topBmp = topBmp,
                            underBmp = underBmp,
                            rightSpreadBmp = topRightBmp,
                            underRightSpreadBmp = underRightBmp,
                            isTurningForward = holdSwipeTurnForward,
                            w = w,
                            h = h,
                            normCurlX = pageTurnCurlXAnim.value,
                            normCurlY = pageTurnCurlYAnim.value,
                            anchorNormY = holdSwipeTurnAnchorY,
                            isDoubleSpread = spreadAnim,
                            bitmapPaint = bmpPaint
                        )
                        canvas.restore()
                    }
                }
            }
        }
    }
}

