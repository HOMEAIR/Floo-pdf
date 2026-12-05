package com.example.editor

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Physical 3D Geometry Box instruments modeled after real school/drafting transparent acrylic & brushed-metal tools.
 */
enum class GeometryToolShape(
    val displayName: String,
    val shortName: String,
    val subtitle: String
) {
    RULER("3D Scale / Ruler", "Ruler", "Dual-edge mm/cm/m/in scale"),
    PROTRACTOR("Protractor (চাঁদা)", "Protractor", "180° degree & arc guide"),
    SET_SQUARE_45("Triangle 45° (সমকোণী)", "45° Triangle", "45°-45°-90° right set square"),
    SET_SQUARE_30_60("Triangle 30°-60°", "30-60° Tri", "30°-60°-90° right set square"),
    COMPASS("Compass (কম্পাস)", "Compass", "Radius pivot & arc drawer"),
    DIVIDER("Divider (ডিভাইডার)", "Divider", "Twin-needle length caliper")
}

/**
 * Supported calibrated measurement units on the Ruler, Set Squares, and Compass radius readout.
 */
enum class RulerMeasureUnit(
    val label: String,
    val shortUnit: String
) {
    MM("Millimeters (mm)", "mm"),
    CM("Centimeters (cm)", "cm"),
    M("Meters (m)", "m"),
    INCH("Inches (in)", "in")
}

enum class GeometryHitTarget {
    NONE,
    BODY_TRANSLATE,
    HANDLE_RESIZE_ROTATE_RIGHT,
    HANDLE_RESIZE_ROTATE_LEFT,
    HANDLE_ROTATE_KNOB,
    COMPASS_PIVOT,
    COMPASS_RADIUS_WHEEL,
    COMPASS_DRAW_NIB
}

data class GeometrySnapResult(
    val snappedX: Float,
    val snappedY: Float,
    val edgeTag: Int,
    val distanceAlongEdgePx: Float,
    val edgeAngleDeg: Float
)

data class GeometryMetrics(
    val cx: Float,
    val cy: Float,
    val angleDeg: Float,
    val cosA: Float,
    val sinA: Float,
    // Ruler
    val rulerHalfLen: Float,
    val rulerHalfH: Float,
    // Protractor
    val protractorRadius: Float,
    // Triangle (3 vertices in local coordinates centered around centroid)
    val triAx: Float,
    val triAy: Float,
    val triBx: Float,
    val triBy: Float,
    val triCx: Float,
    val triCy: Float,
    // Compass
    val compassRadius: Float,
    val handleHitTolPx: Float
)

object GeometryBoxPhysics {

    /**
     * Standard A4/Letter page width calibration: 21.0 cm across [pageWidthPx].
     * Ensures zooming the page scales both PDF/notebook artwork and tool ticks together identically!
     */
    fun pxPerCm(pageWidthPx: Float, isDoubleSpread: Boolean = false): Float {
        val singlePageW = if (isDoubleSpread) pageWidthPx * 0.5f else pageWidthPx
        return (singlePageW / 21.0f).coerceAtLeast(16f)
    }

    fun pxToUnitValue(px: Float, unit: RulerMeasureUnit, pageWidthPx: Float, isDoubleSpread: Boolean = false): Float {
        val cm = px / pxPerCm(pageWidthPx, isDoubleSpread)
        return when (unit) {
            RulerMeasureUnit.MM -> cm * 10f
            RulerMeasureUnit.CM -> cm
            RulerMeasureUnit.M -> cm / 100f
            RulerMeasureUnit.INCH -> cm / 2.54f
        }
    }

    fun unitToPx(unitValue: Float, unit: RulerMeasureUnit, pageWidthPx: Float, isDoubleSpread: Boolean = false): Float {
        val ppc = pxPerCm(pageWidthPx, isDoubleSpread)
        return when (unit) {
            RulerMeasureUnit.MM -> (unitValue / 10f) * ppc
            RulerMeasureUnit.CM -> unitValue * ppc
            RulerMeasureUnit.M -> (unitValue * 100f) * ppc
            RulerMeasureUnit.INCH -> (unitValue * 2.54f) * ppc
        }
    }

    fun formatMeasurement(px: Float, unit: RulerMeasureUnit, pageWidthPx: Float, isDoubleSpread: Boolean = false): String {
        val v = pxToUnitValue(abs(px), unit, pageWidthPx, isDoubleSpread)
        return when (unit) {
            RulerMeasureUnit.MM -> if (v < 10f) String.format(Locale.US, "%.1f mm", v) else "${v.roundToInt()} mm"
            RulerMeasureUnit.CM -> String.format(Locale.US, "%.1f cm", v)
            RulerMeasureUnit.M -> String.format(Locale.US, "%.3f m", v)
            RulerMeasureUnit.INCH -> String.format(Locale.US, "%.2f in", v)
        }
    }

    fun normalizeAngleDeg360(deg: Float): Float {
        val m = deg % 360f
        return if (m < 0f) m + 360f else m
    }

    /**
     * Gentle tactile soft-detent toward cardinal/drafting angles (0, 30, 45, 60, 90, 120, 135, 150, 180...)
     * while preserving completely smooth arbitrary angle placement outside the 1.6° detent band.
     */
    fun applySoftAngleDetent(rawDeg: Float): Float {
        val norm = normalizeAngleDeg360(rawDeg)
        val snapAngles = floatArrayOf(0f, 30f, 45f, 60f, 90f, 120f, 135f, 150f, 180f, 210f, 225f, 240f, 270f, 300f, 315f, 330f, 360f)
        for (a in snapAngles) {
            if (abs(norm - a) <= 1.35f) {
                return if (a >= 360f) 0f else a
            }
        }
        return norm
    }

    fun computeMetrics(
        shape: GeometryToolShape,
        centerXNorm: Float,
        centerYNorm: Float,
        angleDeg: Float,
        scale: Float,
        pageW: Float,
        pageH: Float,
        zoomScale: Float
    ): GeometryMetrics {
        val clampedScale = scale.coerceIn(0.45f, 2.60f)
        val cx = centerXNorm * pageW
        val cy = centerYNorm * pageH
        val rad = Math.toRadians(angleDeg.toDouble())
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val minDim = min(pageW, pageH).coerceAtLeast(120f)
        val maxDim = max(pageW, pageH).coerceAtLeast(160f)

        val rulerHalfLen = (minDim * 0.42f * clampedScale).coerceIn(48f, maxDim * 0.94f)
        val rulerHalfH = (minDim * 0.056f * (0.76f + 0.24f * clampedScale)).coerceIn(24f, 64f)
        val protractorRadius = (minDim * 0.34f * clampedScale).coerceIn(58f, maxDim * 0.56f)

        val triAx: Float
        val triAy: Float
        val triBx: Float
        val triBy: Float
        val triCx: Float
        val triCy: Float
        if (shape == GeometryToolShape.SET_SQUARE_30_60) {
            val shortLeg = (minDim * 0.30f * clampedScale).coerceIn(52f, maxDim * 0.52f)
            val longLeg = shortLeg * 1.7320508f
            triAx = -shortLeg / 3f
            triAy = longLeg / 3f
            triBx = (2f * shortLeg) / 3f
            triBy = longLeg / 3f
            triCx = -shortLeg / 3f
            triCy = -(2f * longLeg) / 3f
        } else {
            val leg = (minDim * 0.42f * clampedScale).coerceIn(68f, maxDim * 0.64f)
            triAx = -leg / 3f
            triAy = leg / 3f
            triBx = (2f * leg) / 3f
            triBy = leg / 3f
            triCx = -leg / 3f
            triCy = -(2f * leg) / 3f
        }

        val compassRadius = (minDim * 0.24f * clampedScale).coerceIn(32f, maxDim * 0.58f)
        val handleHitTolPx = (34f / zoomScale.coerceAtLeast(0.25f)).coerceIn(14f, 74f)

        return GeometryMetrics(
            cx = cx,
            cy = cy,
            angleDeg = normalizeAngleDeg360(angleDeg),
            cosA = cosA,
            sinA = sinA,
            rulerHalfLen = rulerHalfLen,
            rulerHalfH = rulerHalfH,
            protractorRadius = protractorRadius,
            triAx = triAx,
            triAy = triAy,
            triBx = triBx,
            triBy = triBy,
            triCx = triCx,
            triCy = triCy,
            compassRadius = compassRadius,
            handleHitTolPx = handleHitTolPx
        )
    }

    fun toLocal(px: Float, py: Float, m: GeometryMetrics): Pair<Float, Float> {
        val dx = px - m.cx
        val dy = py - m.cy
        return (dx * m.cosA + dy * m.sinA) to (-dx * m.sinA + dy * m.cosA)
    }

    fun toPage(lx: Float, ly: Float, m: GeometryMetrics): Pair<Float, Float> {
        return (m.cx + lx * m.cosA - ly * m.sinA) to (m.cy + lx * m.sinA + ly * m.cosA)
    }

    private fun pointInTriangle(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
        cx: Float,
        cy: Float
    ): Boolean {
        val d1 = (px - bx) * (ay - by) - (ax - bx) * (py - by)
        val d2 = (px - cx) * (by - cy) - (bx - cx) * (py - cy)
        val d3 = (px - ax) * (cy - ay) - (cx - ax) * (py - ay)
        val hasNeg = (d1 < 0f) || (d2 < 0f) || (d3 < 0f)
        val hasPos = (d1 > 0f) || (d2 > 0f) || (d3 > 0f)
        return !(hasNeg && hasPos)
    }

    fun hitTest(
        shape: GeometryToolShape,
        px: Float,
        py: Float,
        m: GeometryMetrics,
        isInkDrawingTool: Boolean
    ): GeometryHitTarget {
        val (lx, ly) = toLocal(px, py, m)
        val tol = m.handleHitTolPx

        return when (shape) {
            GeometryToolShape.RULER -> {
                // Check explicit handles first
                if (hypot(lx - m.rulerHalfLen, ly) <= tol) return GeometryHitTarget.HANDLE_RESIZE_ROTATE_RIGHT
                if (hypot(lx + m.rulerHalfLen, ly) <= tol) return GeometryHitTarget.HANDLE_RESIZE_ROTATE_LEFT
                val knobY = m.rulerHalfH + tol * 0.72f
                if (hypot(lx, ly - knobY) <= tol) return GeometryHitTarget.HANDLE_ROTATE_KNOB
                // Inner acrylic body (leave outer snap band slightly inside top/bottom edges cleanly detectable!)
                if (abs(lx) <= m.rulerHalfLen + 4f && abs(ly) <= m.rulerHalfH * 0.80f) {
                    GeometryHitTarget.BODY_TRANSLATE
                } else {
                    GeometryHitTarget.NONE
                }
            }

            GeometryToolShape.PROTRACTOR -> {
                val r = m.protractorRadius
                if (hypot(lx - r, ly) <= tol) return GeometryHitTarget.HANDLE_RESIZE_ROTATE_RIGHT
                if (hypot(lx + r, ly) <= tol) return GeometryHitTarget.HANDLE_RESIZE_ROTATE_LEFT
                val knobY = tol * 0.85f
                if (hypot(lx, ly - knobY) <= tol) return GeometryHitTarget.HANDLE_ROTATE_KNOB
                val dist = hypot(lx, ly)
                val innerCutoutR = r * 0.44f
                // Semicircle body excluding inner open hole so user can see/write through cutout too
                if (ly <= 4f && ly >= -r && dist <= r * 0.90f && (dist >= innerCutoutR * 0.88f || abs(ly) <= tol * 0.55f)) {
                    GeometryHitTarget.BODY_TRANSLATE
                } else {
                    GeometryHitTarget.NONE
                }
            }

            GeometryToolShape.SET_SQUARE_45,
            GeometryToolShape.SET_SQUARE_30_60 -> {
                // Resize/Rotate handles near vertices B and C, plus Rotate knob near A
                if (hypot(lx - m.triBx, ly - m.triBy) <= tol) return GeometryHitTarget.HANDLE_RESIZE_ROTATE_RIGHT
                if (hypot(lx - m.triCx, ly - m.triCy) <= tol) return GeometryHitTarget.HANDLE_RESIZE_ROTATE_LEFT
                if (hypot(lx - m.triAx, ly - m.triAy) <= tol) return GeometryHitTarget.HANDLE_ROTATE_KNOB

                val inOuter = pointInTriangle(lx, ly, m.triAx, m.triAy, m.triBx, m.triBy, m.triCx, m.triCy)
                val inInnerHole = pointInTriangle(
                    lx,
                    ly,
                    m.triAx * 0.44f,
                    m.triAy * 0.44f,
                    m.triBx * 0.44f,
                    m.triBy * 0.44f,
                    m.triCx * 0.44f,
                    m.triCy * 0.44f
                )
                // Only capture body if well inside the solid plastic band (outer edge zone stays open for pen snapping!)
                if (inOuter && !inInnerHole) {
                    val snap = findSnapProjection(shape, px, py, m, edgeBandPx = tol * 0.42f)
                    if (snap == null) GeometryHitTarget.BODY_TRANSLATE else GeometryHitTarget.NONE
                } else {
                    GeometryHitTarget.NONE
                }
            }

            GeometryToolShape.COMPASS,
            GeometryToolShape.DIVIDER -> {
                val r = m.compassRadius
                // 1. Pivot center needle foot
                if (hypot(lx, ly) <= tol * 1.05f) return GeometryHitTarget.COMPASS_PIVOT
                // 2. Drawing nib or secondary divider needle at (r, 0)
                if (hypot(lx - r, ly) <= tol * 1.15f) {
                    return if (shape == GeometryToolShape.COMPASS && isInkDrawingTool) GeometryHitTarget.COMPASS_DRAW_NIB
                    else GeometryHitTarget.HANDLE_RESIZE_ROTATE_RIGHT
                }
                // 3. Dedicated radius adjust wheel / hinge head above the compass legs
                val hingeLx = r * 0.50f
                val hingeLy = -(max(44f, r * 0.72f))
                if (hypot(lx - hingeLx, ly - hingeLy) <= tol * 1.1f) {
                    return GeometryHitTarget.COMPASS_RADIUS_WHEEL
                }
                // 4. Touching either leg translates the compass
                val dLeg1 = distToSegment(lx, ly, 0f, 0f, hingeLx, hingeLy)
                val dLeg2 = distToSegment(lx, ly, r, 0f, hingeLx, hingeLy)
                if (min(dLeg1, dLeg2) <= tol * 0.75f) {
                    GeometryHitTarget.COMPASS_PIVOT
                } else {
                    GeometryHitTarget.NONE
                }
            }
        }
    }

    private fun distToSegment(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val vx = bx - ax
        val vy = by - ay
        val lenSq = vx * vx + vy * vy
        if (lenSq < 1e-4f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * vx + (py - ay) * vy) / lenSq).coerceIn(0f, 1f)
        return hypot(px - (ax + vx * t), py - (ay + vy * t))
    }

    private fun projectOntoSegment(
        px: Float,
        py: Float,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float
    ): Triple<Float, Float, Float> {
        val vx = bx - ax
        val vy = by - ay
        val lenSq = vx * vx + vy * vy
        if (lenSq < 1e-4f) return Triple(ax, ay, 0f)
        val t = (((px - ax) * vx + (py - ay) * vy) / lenSq).coerceIn(-0.04f, 1.04f)
        val sx = ax + vx * t
        val sy = ay + vy * t
        val dist = hypot(px - sx, py - sy)
        return Triple(sx, sy, dist)
    }

    /**
     * Checks if an incoming pen/pencil/highlighter stroke starts along any usable physical edge
     * (Ruler top/bottom edges, Protractor baseline/curved arc, or any of the 3 Triangle edges)
     * and returns the exact magnetic projection!
     */
    fun findSnapProjection(
        shape: GeometryToolShape,
        px: Float,
        py: Float,
        m: GeometryMetrics,
        edgeBandPx: Float = m.handleHitTolPx * 1.15f,
        lockedEdgeTag: Int = -1
    ): GeometrySnapResult? {
        val (lx, ly) = toLocal(px, py, m)

        when (shape) {
            GeometryToolShape.RULER -> {
                val withinLen = abs(lx) <= m.rulerHalfLen + edgeBandPx * 0.5f
                if (!withinLen && lockedEdgeTag < 0) return null
                // Edge 0 = Top edge (-rulerHalfH), Edge 1 = Bottom edge (+rulerHalfH)
                val edgeTag = if (lockedEdgeTag in 0..1) {
                    lockedEdgeTag
                } else {
                    val dTop = abs(ly - (-m.rulerHalfH))
                    val dBot = abs(ly - m.rulerHalfH)
                    when {
                        dTop <= edgeBandPx && dTop <= dBot -> 0
                        dBot <= edgeBandPx -> 1
                        else -> return null
                    }
                }
                val edgeY = if (edgeTag == 0) -m.rulerHalfH else m.rulerHalfH
                val clampedLx = lx.coerceIn(-m.rulerHalfLen, m.rulerHalfLen)
                val (sx, sy) = toPage(clampedLx, edgeY, m)
                return GeometrySnapResult(
                    snappedX = sx,
                    snappedY = sy,
                    edgeTag = edgeTag,
                    distanceAlongEdgePx = clampedLx + m.rulerHalfLen,
                    edgeAngleDeg = m.angleDeg
                )
            }

            GeometryToolShape.PROTRACTOR -> {
                val r = m.protractorRadius
                val distR = hypot(lx, ly)
                val edgeTag = if (lockedEdgeTag in 0..1) {
                    lockedEdgeTag
                } else {
                    val nearBaseline = abs(ly) <= edgeBandPx && abs(lx) <= r + edgeBandPx * 0.5f
                    val nearArc = abs(distR - r) <= edgeBandPx && ly <= edgeBandPx * 0.5f
                    when {
                        nearBaseline && (!nearArc || abs(ly) <= abs(distR - r)) -> 0
                        nearArc -> 1
                        else -> return null
                    }
                }
                if (edgeTag == 0) {
                    val clampedLx = lx.coerceIn(-r, r)
                    val (sx, sy) = toPage(clampedLx, 0f, m)
                    return GeometrySnapResult(
                        snappedX = sx,
                        snappedY = sy,
                        edgeTag = 0,
                        distanceAlongEdgePx = clampedLx + r,
                        edgeAngleDeg = m.angleDeg
                    )
                } else {
                    // Upper semicircle arc y <= 0
                    val theta = atan2(min(0f, ly).toDouble(), lx.toDouble()).toFloat()
                    val snapLx = r * cos(theta)
                    val snapLy = r * sin(theta)
                    val (sx, sy) = toPage(snapLx, snapLy, m)
                    val degOnProtractor = Math.toDegrees((-theta).toDouble()).toFloat().coerceIn(0f, 180f)
                    return GeometrySnapResult(
                        snappedX = sx,
                        snappedY = sy,
                        edgeTag = 1,
                        distanceAlongEdgePx = degOnProtractor,
                        edgeAngleDeg = degOnProtractor
                    )
                }
            }

            GeometryToolShape.SET_SQUARE_45,
            GeometryToolShape.SET_SQUARE_30_60 -> {
                val segments = arrayOf(
                    floatArrayOf(m.triAx, m.triAy, m.triBx, m.triBy), // 0: bottom leg AB
                    floatArrayOf(m.triAx, m.triAy, m.triCx, m.triCy), // 1: vertical leg AC
                    floatArrayOf(m.triBx, m.triBy, m.triCx, m.triCy)  // 2: hypotenuse BC
                )
                var chosenIdx = lockedEdgeTag
                var bestSnapLx = 0f
                var bestSnapLy = 0f
                if (chosenIdx in 0..2) {
                    val s = segments[chosenIdx]
                    val (sx, sy, _) = projectOntoSegment(lx, ly, s[0], s[1], s[2], s[3])
                    bestSnapLx = sx
                    bestSnapLy = sy
                } else {
                    var bestDist = edgeBandPx
                    for (idx in 0..2) {
                        val s = segments[idx]
                        val (sx, sy, d) = projectOntoSegment(lx, ly, s[0], s[1], s[2], s[3])
                        if (d <= bestDist) {
                            bestDist = d
                            chosenIdx = idx
                            bestSnapLx = sx
                            bestSnapLy = sy
                        }
                    }
                }
                if (chosenIdx !in 0..2) return null
                val s = segments[chosenIdx]
                val distAlong = hypot(bestSnapLx - s[0], bestSnapLy - s[1])
                val localEdgeAngle = Math.toDegrees(atan2((s[3] - s[1]).toDouble(), (s[2] - s[0]).toDouble())).toFloat()
                val (sx, sy) = toPage(bestSnapLx, bestSnapLy, m)
                return GeometrySnapResult(
                    snappedX = sx,
                    snappedY = sy,
                    edgeTag = chosenIdx,
                    distanceAlongEdgePx = distAlong,
                    edgeAngleDeg = normalizeAngleDeg360(m.angleDeg + localEdgeAngle)
                )
            }

            GeometryToolShape.COMPASS,
            GeometryToolShape.DIVIDER -> return null
        }
    }
}

/**
 * Reusable zero-allocation paints & scratch objects for 120Hz 3D Acrylic / Brushed Metal Geometry Box rendering.
 */
class GeometryBoxPaintCache {
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    val acrylicBodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    val bevelHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    val outerEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    val minorTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    val labelTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    val hudBadgeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    val hudBadgeBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    val hudTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    val handleFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    val handleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    val guideDashPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    val activeSnapHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    val rectF = RectF()
    val arcRectF = RectF()
    val outerPath = Path()
    val innerPath = Path()
    val bevelPath = Path()

    private var lastDashScale = -1f
    private var guideDash: DashPathEffect? = null

    fun ensureGuideDash(zoomScale: Float): DashPathEffect {
        if (abs(zoomScale - lastDashScale) > 0.04f || guideDash == null) {
            lastDashScale = zoomScale
            guideDash = DashPathEffect(floatArrayOf(9f / zoomScale, 6f / zoomScale), 0f)
        }
        return guideDash!!
    }
}

object GeometryBoxCanvasRenderer {

    fun drawGeometryTool(
        canvas: Canvas,
        cache: GeometryBoxPaintCache,
        shape: GeometryToolShape,
        unit: RulerMeasureUnit,
        transparency: Float,
        m: GeometryMetrics,
        pageWidthPx: Float,
        zoomScale: Float,
        isDoubleSpread: Boolean,
        activeSnapEdgeTag: Int,
        liveMeasureBadgeText: String?
    ) {
        val opacityFraction = (1f - transparency.coerceIn(0f, 0.88f)).coerceIn(0.12f, 0.98f)
        val invScale = 1f / zoomScale.coerceAtLeast(0.25f)
        val ppCm = GeometryBoxPhysics.pxPerCm(pageWidthPx, isDoubleSpread)

        // Subtle 3D cast drop shadow underneath tool body
        val shadowAlpha = (opacityFraction * 62f).toInt().coerceIn(10, 68)
        cache.shadowPaint.color = Color.argb(shadowAlpha, 12, 18, 32)
        // Translucent frosted acrylic tint
        val bodyAlpha = (opacityFraction * 205f).toInt().coerceIn(28, 224)
        val tintR = 232
        val tintG = 242
        val tintB = 252
        cache.acrylicBodyPaint.shader = LinearGradient(
            -m.rulerHalfLen, -m.rulerHalfH, m.rulerHalfLen, m.rulerHalfH,
            intArrayOf(
                Color.argb(bodyAlpha, tintR, tintG, tintB),
                Color.argb((bodyAlpha * 0.86f).toInt().coerceIn(22, 210), 210, 228, 248),
                Color.argb(bodyAlpha, 240, 247, 255)
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )

        val edgeAlpha = (opacityFraction * 240f).toInt().coerceIn(75, 250)
        cache.outerEdgePaint.color = Color.argb(edgeAlpha, 37, 99, 235)
        cache.outerEdgePaint.strokeWidth = 2.0f * invScale

        cache.bevelHighlightPaint.color = Color.argb((opacityFraction * 235f).toInt().coerceIn(65, 245), 255, 255, 255)
        cache.bevelHighlightPaint.strokeWidth = 1.6f * invScale

        val tickAlpha = (opacityFraction * 245f).toInt().coerceIn(95, 255)
        cache.tickPaint.color = Color.argb(tickAlpha, 17, 24, 39)
        cache.tickPaint.strokeWidth = 1.55f * invScale
        cache.minorTickPaint.color = Color.argb((tickAlpha * 0.72f).toInt().coerceIn(70, 220), 30, 41, 59)
        cache.minorTickPaint.strokeWidth = 1.05f * invScale

        cache.labelTextPaint.color = Color.argb(tickAlpha, 15, 23, 42)

        canvas.save()
        canvas.translate(m.cx, m.cy)
        canvas.rotate(m.angleDeg)

        when (shape) {
            GeometryToolShape.RULER -> drawRuler3D(
                canvas = canvas,
                cache = cache,
                m = m,
                unit = unit,
                ppCm = ppCm,
                pageWidthPx = pageWidthPx,
                isDoubleSpread = isDoubleSpread,
                invScale = invScale,
                activeSnapEdgeTag = activeSnapEdgeTag,
                opacityFraction = opacityFraction
            )

            GeometryToolShape.PROTRACTOR -> drawProtractor3D(
                canvas = canvas,
                cache = cache,
                m = m,
                unit = unit,
                pageWidthPx = pageWidthPx,
                isDoubleSpread = isDoubleSpread,
                invScale = invScale,
                activeSnapEdgeTag = activeSnapEdgeTag,
                opacityFraction = opacityFraction
            )

            GeometryToolShape.SET_SQUARE_45,
            GeometryToolShape.SET_SQUARE_30_60 -> drawSetSquare3D(
                canvas = canvas,
                cache = cache,
                shape = shape,
                m = m,
                unit = unit,
                ppCm = ppCm,
                pageWidthPx = pageWidthPx,
                isDoubleSpread = isDoubleSpread,
                invScale = invScale,
                activeSnapEdgeTag = activeSnapEdgeTag,
                opacityFraction = opacityFraction
            )

            GeometryToolShape.COMPASS -> drawCompass3D(
                canvas = canvas,
                cache = cache,
                m = m,
                unit = unit,
                pageWidthPx = pageWidthPx,
                zoomScale = zoomScale,
                isDoubleSpread = isDoubleSpread,
                invScale = invScale,
                opacityFraction = opacityFraction,
                isDivider = false
            )

            GeometryToolShape.DIVIDER -> drawCompass3D(
                canvas = canvas,
                cache = cache,
                m = m,
                unit = unit,
                pageWidthPx = pageWidthPx,
                zoomScale = zoomScale,
                isDoubleSpread = isDoubleSpread,
                invScale = invScale,
                opacityFraction = opacityFraction,
                isDivider = true
            )
        }

        canvas.restore()
        cache.acrylicBodyPaint.shader = null

        // Floating HUD measurement pill anchored neatly above the tool (upright, never upside down!)
        val hudY = when (shape) {
            GeometryToolShape.RULER -> m.cy - m.rulerHalfH - 22f * invScale
            GeometryToolShape.PROTRACTOR -> m.cy - m.protractorRadius - 22f * invScale
            GeometryToolShape.SET_SQUARE_45,
            GeometryToolShape.SET_SQUARE_30_60 -> m.cy - max(abs(m.triCy), m.triAy) - 22f * invScale
            GeometryToolShape.COMPASS,
            GeometryToolShape.DIVIDER -> m.cy - max(36f, m.compassRadius * 0.72f) - 24f * invScale
        }
        val angleBadge = String.format(Locale.US, "%.1f°", m.angleDeg)
        val sizeText = when (shape) {
            GeometryToolShape.RULER -> GeometryBoxPhysics.formatMeasurement(m.rulerHalfLen * 2f, unit, pageWidthPx, isDoubleSpread)
            GeometryToolShape.PROTRACTOR -> "r=${GeometryBoxPhysics.formatMeasurement(m.protractorRadius, unit, pageWidthPx, isDoubleSpread)}"
            GeometryToolShape.SET_SQUARE_45 -> "45° · ${GeometryBoxPhysics.formatMeasurement(hypot(m.triBx - m.triAx, m.triBy - m.triAy), unit, pageWidthPx, isDoubleSpread)}"
            GeometryToolShape.SET_SQUARE_30_60 -> "30-60° · ${GeometryBoxPhysics.formatMeasurement(hypot(m.triCx - m.triAx, m.triCy - m.triAy), unit, pageWidthPx, isDoubleSpread)}"
            GeometryToolShape.COMPASS -> "r=${GeometryBoxPhysics.formatMeasurement(m.compassRadius, unit, pageWidthPx, isDoubleSpread)}"
            GeometryToolShape.DIVIDER -> "d=${GeometryBoxPhysics.formatMeasurement(m.compassRadius, unit, pageWidthPx, isDoubleSpread)}"
        }
        val hudLabel = if (!liveMeasureBadgeText.isNullOrBlank()) {
            "$liveMeasureBadgeText  ·  $angleBadge"
        } else {
            "${shape.shortName} · $sizeText · $angleBadge"
        }
        drawHudPill(canvas, cache, m.cx, hudY, hudLabel, invScale)
    }

    private fun drawRuler3D(
        canvas: Canvas,
        cache: GeometryBoxPaintCache,
        m: GeometryMetrics,
        unit: RulerMeasureUnit,
        ppCm: Float,
        pageWidthPx: Float,
        isDoubleSpread: Boolean,
        invScale: Float,
        activeSnapEdgeTag: Int,
        opacityFraction: Float
    ) {
        val halfL = m.rulerHalfLen
        val halfH = m.rulerHalfH
        val shadowOff = 4f * invScale

        // 3D Shadow
        cache.rectF.set(-halfL + shadowOff * 0.6f, -halfH + shadowOff, halfL + shadowOff * 0.6f, halfH + shadowOff)
        canvas.drawRoundRect(cache.rectF, 8f * invScale, 8f * invScale, cache.shadowPaint)

        // Frosted Acrylic Ruler Body
        cache.rectF.set(-halfL, -halfH, halfL, halfH)
        canvas.drawRoundRect(cache.rectF, 8f * invScale, 8f * invScale, cache.acrylicBodyPaint)

        // 3D Glass Bevel Highlight along top inner rim
        cache.rectF.set(-halfL + 2f * invScale, -halfH + 2f * invScale, halfL - 2f * invScale, halfH - 2f * invScale)
        canvas.drawRoundRect(cache.rectF, 6f * invScale, 6f * invScale, cache.bevelHighlightPaint)

        // Outer border
        cache.rectF.set(-halfL, -halfH, halfL, halfH)
        canvas.drawRoundRect(cache.rectF, 8f * invScale, 8f * invScale, cache.outerEdgePaint)

        // Glow active snap edge if pen is magnetically locked on top or bottom edge
        if (activeSnapEdgeTag == 0 || activeSnapEdgeTag == 1) {
            cache.activeSnapHighlightPaint.color = Color.argb(210, 14, 165, 233)
            cache.activeSnapHighlightPaint.strokeWidth = 3.6f * invScale
            val ey = if (activeSnapEdgeTag == 0) -halfH else halfH
            canvas.drawLine(-halfL, ey, halfL, ey, cache.activeSnapHighlightPaint)
        }

        // Calibrated ticks from left (-halfL + margin) across entire ruler length in selected unit
        val marginPx = 12f * invScale
        val usableLen = (halfL * 2f - marginPx * 2f).coerceAtLeast(10f)
        val originX = -halfL + marginPx
        cache.labelTextPaint.textSize = (halfH * 0.34f).coerceIn(10f * invScale, 17f * invScale)

        val (minorStepPx, majorEvery, unitScaleLabelMul) = when (unit) {
            RulerMeasureUnit.MM -> Triple(ppCm / 10f, 10, 1f)     // 1mm minor, 10mm major
            RulerMeasureUnit.CM -> Triple(ppCm / 10f, 10, 0.1f)   // 1mm minor, 1cm major
            RulerMeasureUnit.M -> Triple(ppCm / 2f, 10, 0.005f)   // 0.005m minor, 0.05m major
            RulerMeasureUnit.INCH -> Triple((ppCm * 2.54f) / 8f, 8, 1f / 8f) // 1/8 in minor, 1 in major
        }
        val safeMinor = minorStepPx.coerceAtLeast(3.5f)
        val totalTicks = (usableLen / safeMinor).toInt().coerceAtMost(600)
        for (i in 0..totalTicks) {
            val tx = originX + i * safeMinor
            val isMajor = i % majorEvery == 0
            val isMid = !isMajor && (i % (majorEvery / 2).coerceAtLeast(1) == 0)
            val tickLen = when {
                isMajor -> halfH * 0.56f
                isMid -> halfH * 0.38f
                else -> halfH * 0.24f
            }
            val p = if (isMajor || isMid) cache.tickPaint else cache.minorTickPaint
            // Top edge scale
            canvas.drawLine(tx, -halfH, tx, -halfH + tickLen, p)
            // Bottom edge mirrored minor guide ticks for dual-edge measurement
            if (isMajor || isMid) {
                canvas.drawLine(tx, halfH, tx, halfH - tickLen * 0.68f, cache.minorTickPaint)
            }
            if (isMajor) {
                val value = i * unitScaleLabelMul
                val numStr = when (unit) {
                    RulerMeasureUnit.M -> String.format(Locale.US, "%.2f", value)
                    else -> value.roundToInt().toString()
                }
                canvas.drawText(numStr, tx, -halfH + tickLen + cache.labelTextPaint.textSize * 0.95f, cache.labelTextPaint)
            }
        }

        // Unit & angle watermark at ruler center
        cache.labelTextPaint.textSize = (halfH * 0.38f).coerceIn(11f * invScale, 18f * invScale)
        val totalMeasure = GeometryBoxPhysics.formatMeasurement(halfL * 2f, unit, pageWidthPx, isDoubleSpread)
        canvas.drawText("${unit.shortUnit.uppercase(Locale.US)} · $totalMeasure", 0f, halfH * 0.28f, cache.labelTextPaint)

        // End resize+rotate handles & bottom center rotate knob
        drawGripHandle(canvas, cache, -halfL, 0f, 7.5f * invScale, invScale, opacityFraction, isPrimary = true)
        drawGripHandle(canvas, cache, halfL, 0f, 7.5f * invScale, invScale, opacityFraction, isPrimary = true)
        drawGripHandle(canvas, cache, 0f, halfH + 22f * invScale, 7.2f * invScale, invScale, opacityFraction, isPrimary = false)
    }

    private fun drawProtractor3D(
        canvas: Canvas,
        cache: GeometryBoxPaintCache,
        m: GeometryMetrics,
        unit: RulerMeasureUnit,
        pageWidthPx: Float,
        isDoubleSpread: Boolean,
        invScale: Float,
        activeSnapEdgeTag: Int,
        opacityFraction: Float
    ) {
        val r = m.protractorRadius
        val innerR = r * 0.44f
        val shadowOff = 4.5f * invScale

        fun buildSemicircleDonutPath(path: Path, offX: Float, offY: Float) {
            path.reset()
            cache.arcRectF.set(-r + offX, -r + offY, r + offX, r + offY)
            path.arcTo(cache.arcRectF, 180f, 180f, true)
            path.lineTo(innerR + offX, offY)
            cache.arcRectF.set(-innerR + offX, -innerR + offY, innerR + offX, innerR + offY)
            path.arcTo(cache.arcRectF, 0f, -180f, false)
            path.close()
        }

        buildSemicircleDonutPath(cache.outerPath, shadowOff * 0.6f, shadowOff)
        canvas.drawPath(cache.outerPath, cache.shadowPaint)

        buildSemicircleDonutPath(cache.outerPath, 0f, 0f)
        canvas.drawPath(cache.outerPath, cache.acrylicBodyPaint)
        canvas.drawPath(cache.outerPath, cache.outerEdgePaint)

        // Center base alignment bridge & crosshair target
        val bridgeH = (r * 0.11f).coerceIn(10f * invScale, 26f * invScale)
        cache.rectF.set(-innerR, -bridgeH * 0.5f, innerR, bridgeH * 0.5f)
        canvas.drawRect(cache.rectF, cache.acrylicBodyPaint)
        canvas.drawLine(-r, 0f, r, 0f, cache.tickPaint)
        canvas.drawCircle(0f, 0f, 5.5f * invScale, cache.outerEdgePaint)
        canvas.drawLine(0f, -10f * invScale, 0f, 10f * invScale, cache.tickPaint)

        if (activeSnapEdgeTag == 0) {
            cache.activeSnapHighlightPaint.color = Color.argb(215, 14, 165, 233)
            cache.activeSnapHighlightPaint.strokeWidth = 3.6f * invScale
            canvas.drawLine(-r, 0f, r, 0f, cache.activeSnapHighlightPaint)
        } else if (activeSnapEdgeTag == 1) {
            cache.activeSnapHighlightPaint.color = Color.argb(215, 14, 165, 233)
            cache.activeSnapHighlightPaint.strokeWidth = 3.6f * invScale
            cache.arcRectF.set(-r, -r, r, r)
            canvas.drawArc(cache.arcRectF, 180f, 180f, false, cache.activeSnapHighlightPaint)
        }

        // Degree ticks every 1°/5°/10° along outer arc (0° right -> 90° top -> 180° left)
        cache.labelTextPaint.textSize = (r * 0.082f).coerceIn(8.5f * invScale, 15f * invScale)
        for (deg in 0..180 step 2) {
            val rad = Math.toRadians(deg.toDouble())
            val cosD = cos(rad).toFloat()
            val sinD = -sin(rad).toFloat() // upper semicircle y <= 0
            val isMajor = deg % 10 == 0
            val isMid = !isMajor && deg % 5 == 0
            val len = when {
                isMajor -> r * 0.14f
                isMid -> r * 0.095f
                else -> r * 0.055f
            }
            val x1 = r * cosD
            val y1 = r * sinD
            val x2 = (r - len) * cosD
            val y2 = (r - len) * sinD
            canvas.drawLine(x1, y1, x2, y2, if (isMajor || isMid) cache.tickPaint else cache.minorTickPaint)

            if (isMajor && deg in 10..170 step 20 || deg == 90 || deg == 0 || deg == 180) {
                val tx = (r - len - cache.labelTextPaint.textSize * 0.85f) * cosD
                val ty = (r - len - cache.labelTextPaint.textSize * 0.85f) * sinD + cache.labelTextPaint.textSize * 0.35f
                canvas.drawText("$deg", tx, ty, cache.labelTextPaint)
            }
        }

        // Diameter scale along baseline
        val diamText = GeometryBoxPhysics.formatMeasurement(r * 2f, unit, pageWidthPx, isDoubleSpread)
        cache.labelTextPaint.textSize = (r * 0.075f).coerceIn(9f * invScale, 14f * invScale)
        canvas.drawText("Ø $diamText", 0f, -r * 0.24f, cache.labelTextPaint)

        drawGripHandle(canvas, cache, -r, 0f, 7.5f * invScale, invScale, opacityFraction, isPrimary = true)
        drawGripHandle(canvas, cache, r, 0f, 7.5f * invScale, invScale, opacityFraction, isPrimary = true)
        drawGripHandle(canvas, cache, 0f, 22f * invScale, 7.2f * invScale, invScale, opacityFraction, isPrimary = false)
    }

    private fun drawSetSquare3D(
        canvas: Canvas,
        cache: GeometryBoxPaintCache,
        shape: GeometryToolShape,
        m: GeometryMetrics,
        unit: RulerMeasureUnit,
        ppCm: Float,
        pageWidthPx: Float,
        isDoubleSpread: Boolean,
        invScale: Float,
        activeSnapEdgeTag: Int,
        opacityFraction: Float
    ) {
        val shadowOff = 4.5f * invScale

        fun buildTriCutoutPath(path: Path, offX: Float, offY: Float) {
            path.reset()
            path.moveTo(m.triAx + offX, m.triAy + offY)
            path.lineTo(m.triBx + offX, m.triBy + offY)
            path.lineTo(m.triCx + offX, m.triCy + offY)
            path.close()
            // Inner similar triangle cutout wound in opposite direction (even-odd / non-zero fill)
            path.moveTo(m.triAx * 0.44f + offX, m.triAy * 0.44f + offY)
            path.lineTo(m.triCx * 0.44f + offX, m.triCy * 0.44f + offY)
            path.lineTo(m.triBx * 0.44f + offX, m.triBy * 0.44f + offY)
            path.close()
        }

        buildTriCutoutPath(cache.outerPath, shadowOff * 0.6f, shadowOff)
        canvas.drawPath(cache.outerPath, cache.shadowPaint)

        buildTriCutoutPath(cache.outerPath, 0f, 0f)
        canvas.drawPath(cache.outerPath, cache.acrylicBodyPaint)
        canvas.drawPath(cache.outerPath, cache.outerEdgePaint)

        // Snap edge highlight
        if (activeSnapEdgeTag in 0..2) {
            cache.activeSnapHighlightPaint.color = Color.argb(215, 14, 165, 233)
            cache.activeSnapHighlightPaint.strokeWidth = 3.8f * invScale
            when (activeSnapEdgeTag) {
                0 -> canvas.drawLine(m.triAx, m.triAy, m.triBx, m.triBy, cache.activeSnapHighlightPaint)
                1 -> canvas.drawLine(m.triAx, m.triAy, m.triCx, m.triCy, cache.activeSnapHighlightPaint)
                2 -> canvas.drawLine(m.triBx, m.triBy, m.triCx, m.triCy, cache.activeSnapHighlightPaint)
            }
        }

        // Calibrated ticks along bottom leg (A->B) and vertical leg (A->C)
        drawEdgeScaleTicks(canvas, cache, m.triAx, m.triAy, m.triBx, m.triBy, inwardX = 0f, inwardY = -1f, unit = unit, ppCm = ppCm, invScale = invScale)
        drawEdgeScaleTicks(canvas, cache, m.triAx, m.triAy, m.triCx, m.triCy, inwardX = 1f, inwardY = 0f, unit = unit, ppCm = ppCm, invScale = invScale)

        // Angle markings etched at corners
        cache.labelTextPaint.textSize = (11.5f * invScale).coerceIn(9f * invScale, 17f * invScale)
        canvas.drawText("90°", m.triAx + 18f * invScale, m.triAy - 12f * invScale, cache.labelTextPaint)
        if (shape == GeometryToolShape.SET_SQUARE_30_60) {
            canvas.drawText("60°", m.triBx - 24f * invScale, m.triBy - 10f * invScale, cache.labelTextPaint)
            canvas.drawText("30°", m.triCx + 18f * invScale, m.triCy + 28f * invScale, cache.labelTextPaint)
        } else {
            canvas.drawText("45°", m.triBx - 24f * invScale, m.triBy - 10f * invScale, cache.labelTextPaint)
            canvas.drawText("45°", m.triCx + 18f * invScale, m.triCy + 26f * invScale, cache.labelTextPaint)
        }

        // Handles at vertices
        drawGripHandle(canvas, cache, m.triBx, m.triBy, 7.5f * invScale, invScale, opacityFraction, isPrimary = true)
        drawGripHandle(canvas, cache, m.triCx, m.triCy, 7.5f * invScale, invScale, opacityFraction, isPrimary = true)
        drawGripHandle(canvas, cache, m.triAx, m.triAy, 7.0f * invScale, invScale, opacityFraction, isPrimary = false)
    }

    private fun drawEdgeScaleTicks(
        canvas: Canvas,
        cache: GeometryBoxPaintCache,
        ax: Float,
        ay: Float,
        bx: Float,
        by: Float,
        inwardX: Float,
        inwardY: Float,
        unit: RulerMeasureUnit,
        ppCm: Float,
        invScale: Float
    ) {
        val len = hypot(bx - ax, by - ay)
        if (len < 24f) return
        val ux = (bx - ax) / len
        val uy = (by - ay) / len
        val minorPx = when (unit) {
            RulerMeasureUnit.MM, RulerMeasureUnit.CM -> (ppCm / 10f).coerceAtLeast(3.5f)
            RulerMeasureUnit.M -> (ppCm / 2f).coerceAtLeast(6f)
            RulerMeasureUnit.INCH -> ((ppCm * 2.54f) / 8f).coerceAtLeast(4f)
        }
        val majorEvery = if (unit == RulerMeasureUnit.INCH) 8 else 10
        val count = ((len - 22f * invScale) / minorPx).toInt().coerceAtMost(350)
        for (i in 1..count) {
            val d = 10f * invScale + i * minorPx
            val px = ax + ux * d
            val py = ay + uy * d
            val isMajor = i % majorEvery == 0
            val tickLen = if (isMajor) 12f * invScale else 6.5f * invScale
            canvas.drawLine(
                px,
                py,
                px + inwardX * tickLen,
                py + inwardY * tickLen,
                if (isMajor) cache.tickPaint else cache.minorTickPaint
            )
        }
    }

    private fun drawCompass3D(
        canvas: Canvas,
        cache: GeometryBoxPaintCache,
        m: GeometryMetrics,
        unit: RulerMeasureUnit,
        pageWidthPx: Float,
        zoomScale: Float,
        isDoubleSpread: Boolean,
        invScale: Float,
        opacityFraction: Float,
        isDivider: Boolean = false
    ) {
        val r = m.compassRadius
        val hingeX = r * 0.50f
        val hingeY = -max(44f, r * 0.72f)

        // Translucent dashed preview circle only for Compass (Divider shows dashed span caliper line)
        if (!isDivider) {
            cache.guideDashPaint.color = Color.argb((opacityFraction * 165f).toInt().coerceIn(55, 190), 37, 99, 235)
            cache.guideDashPaint.strokeWidth = 1.6f * invScale
            cache.guideDashPaint.pathEffect = cache.ensureGuideDash(zoomScale)
            canvas.drawCircle(0f, 0f, r, cache.guideDashPaint)
            cache.guideDashPaint.pathEffect = null
        }

        // Radius / Caliper span line from pivot (0, 0) to tip (r, 0)
        cache.guideDashPaint.color = Color.argb(135, 14, 165, 233)
        cache.guideDashPaint.strokeWidth = 1.3f * invScale
        canvas.drawLine(0f, 0f, r, 0f, cache.guideDashPaint)

        // 3D Shadow of Compass / Divider V-frame
        cache.activeSnapHighlightPaint.color = Color.argb((opacityFraction * 60f).toInt().coerceIn(12, 65), 15, 23, 42)
        cache.activeSnapHighlightPaint.strokeWidth = 8f * invScale
        val sOff = 4f * invScale
        canvas.drawLine(sOff, sOff, hingeX + sOff, hingeY + sOff, cache.activeSnapHighlightPaint)
        canvas.drawLine(r + sOff, sOff, hingeX + sOff, hingeY + sOff, cache.activeSnapHighlightPaint)

        // Brushed-metallic & frosted acrylic legs
        val legPaint = cache.activeSnapHighlightPaint.apply {
            color = Color.argb((opacityFraction * 235f).toInt().coerceIn(85, 245), 71, 85, 105)
            strokeWidth = 7.5f * invScale
        }
        canvas.drawLine(0f, 0f, hingeX, hingeY, legPaint)
        canvas.drawLine(r, 0f, hingeX, hingeY, legPaint)

        // Inner metallic specular highlight down the legs
        cache.bevelHighlightPaint.strokeWidth = 2.4f * invScale
        canvas.drawLine(0f, 0f, hingeX, hingeY, cache.bevelHighlightPaint)
        canvas.drawLine(r, 0f, hingeX, hingeY, cache.bevelHighlightPaint)

        // Top grip stem above hinge
        canvas.drawLine(hingeX, hingeY, hingeX, hingeY - 14f * invScale, legPaint)

        // Pivot needle point at (0, 0)
        cache.handleFillPaint.color = Color.argb(235, 239, 68, 68)
        cache.handleStrokePaint.color = Color.WHITE
        cache.handleStrokePaint.strokeWidth = 2.0f * invScale
        canvas.drawCircle(0f, 0f, 8f * invScale, cache.handleFillPaint)
        canvas.drawCircle(0f, 0f, 8f * invScale, cache.handleStrokePaint)

        // Hinge / Radius Adjust Wheel
        drawGripHandle(canvas, cache, hingeX, hingeY, 9f * invScale, invScale, opacityFraction, isPrimary = false)

        // Second point: Steel Needle (Divider) or Blue Ink Nib (Compass) at (r, 0)
        cache.handleFillPaint.color = if (isDivider) Color.argb(245, 239, 68, 68) else Color.argb(245, 37, 99, 235)
        canvas.drawCircle(r, 0f, 9.5f * invScale, cache.handleFillPaint)
        canvas.drawCircle(r, 0f, 9.5f * invScale, cache.handleStrokePaint)

        // Span text label between the legs
        val rStr = GeometryBoxPhysics.formatMeasurement(r, unit, pageWidthPx, isDoubleSpread)
        cache.labelTextPaint.textSize = (11.5f * invScale).coerceIn(9f * invScale, 16f * invScale)
        canvas.drawText(if (isDivider) "d = $rStr" else "r = $rStr", hingeX, -12f * invScale, cache.labelTextPaint)
    }

    private fun drawGripHandle(
        canvas: Canvas,
        cache: GeometryBoxPaintCache,
        x: Float,
        y: Float,
        radius: Float,
        invScale: Float,
        opacityFraction: Float,
        isPrimary: Boolean
    ) {
        val alpha = (opacityFraction * 245f).toInt().coerceIn(95, 250)
        cache.handleFillPaint.color = if (isPrimary) {
            Color.argb(alpha, 37, 99, 235)
        } else {
            Color.argb(alpha, 14, 165, 233)
        }
        cache.handleStrokePaint.color = Color.argb(alpha, 255, 255, 255)
        cache.handleStrokePaint.strokeWidth = 2.0f * invScale
        canvas.drawCircle(x, y, radius, cache.handleFillPaint)
        canvas.drawCircle(x, y, radius, cache.handleStrokePaint)
    }

    private fun drawHudPill(
        canvas: Canvas,
        cache: GeometryBoxPaintCache,
        centerX: Float,
        y: Float,
        text: String,
        invScale: Float
    ) {
        cache.hudTextPaint.textSize = (12f * invScale).coerceIn(10f * invScale, 18f * invScale)
        val textW = cache.hudTextPaint.measureText(text)
        val padX = 11f * invScale
        val padY = 6.5f * invScale
        val halfW = textW * 0.5f + padX
        val halfH = cache.hudTextPaint.textSize * 0.5f + padY
        cache.rectF.set(centerX - halfW, y - halfH, centerX + halfW, y + halfH)

        cache.hudBadgeFillPaint.color = Color.argb(215, 15, 23, 42)
        cache.hudBadgeBorderPaint.color = Color.argb(180, 96, 165, 250)
        cache.hudBadgeBorderPaint.strokeWidth = 1.2f * invScale
        canvas.drawRoundRect(cache.rectF, halfH, halfH, cache.hudBadgeFillPaint)
        canvas.drawRoundRect(cache.rectF, halfH, halfH, cache.hudBadgeBorderPaint)
        canvas.drawText(text, centerX, y + cache.hudTextPaint.textSize * 0.34f, cache.hudTextPaint)
    }
}
