package com.example.editor

import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.NormalizedPoint
import com.example.pdf.engine.PositionedTextLine
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.recognition.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.recognition.Ink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class AutoCleanLanguageMode(val displayName: String, val shortLabel: String) {
    AUTO("Auto (বাংলা + EN)", "BN+EN"),
    BANGLA("বাংলা (Bangla)", "বাংলা"),
    ENGLISH("English", "EN")
}

data class TimedInkPoint(
    val xNorm: Float,
    val yNorm: Float,
    val timestampMs: Long
)

data class TimedInkStroke(
    val annotationId: Long,
    val points: List<TimedInkPoint>
)

private suspend fun <T> Task<T>.awaitSafe(): T? = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener {
        if (cont.isActive) cont.resume(null)
    }
    addOnCanceledListener {
        if (cont.isActive) cont.resume(null)
    }
}

/**
 * On-Device Bangla & English Handwriting-to-Clean-Typed-Text Engine
 * powered by Google ML Kit Digital Ink Recognition (works offline once models download).
 */
class AutoCleanHandwritingEngine {
    private val modelManager = RemoteModelManager.getInstance()
    private val enModel: DigitalInkRecognitionModel? =
        DigitalInkRecognitionModelIdentifier.fromLanguageTag("en-US")
            ?.let { DigitalInkRecognitionModel.builder(it).build() }
    private val bnModel: DigitalInkRecognitionModel? =
        (DigitalInkRecognitionModelIdentifier.fromLanguageTag("bn")
            ?: DigitalInkRecognitionModelIdentifier.fromLanguageTag("bn-BD"))
            ?.let { DigitalInkRecognitionModel.builder(it).build() }

    private var enRecognizer: DigitalInkRecognizer? = null
    private var bnRecognizer: DigitalInkRecognizer? = null

    private val _statusText = MutableStateFlow("Tap Auto-Clean to enable BN+EN ink typing")
    val statusText: StateFlow<String> = _statusText.asStateFlow()

    private val _isDownloadingModels = MutableStateFlow(false)
    val isDownloadingModels: StateFlow<Boolean> = _isDownloadingModels.asStateFlow()

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    suspend fun ensureModelsReady(languageMode: AutoCleanLanguageMode): Boolean = withContext(Dispatchers.IO) {
        val targets = when (languageMode) {
            AutoCleanLanguageMode.BANGLA -> listOfNotNull(bnModel)
            AutoCleanLanguageMode.ENGLISH -> listOfNotNull(enModel)
            AutoCleanLanguageMode.AUTO -> listOfNotNull(bnModel, enModel)
        }
        if (targets.isEmpty()) return@withContext false

        var anyReady = false
        val needDownload = mutableListOf<DigitalInkRecognitionModel>()
        for (model in targets) {
            val downloaded = modelManager.isModelDownloaded(model).awaitSafe() == true
            if (downloaded) {
                anyReady = true
            } else {
                needDownload.add(model)
            }
        }

        if (needDownload.isNotEmpty()) {
            _isDownloadingModels.value = true
            _statusText.value = "Preparing Bangla & English handwriting model…"
            val conditions = DownloadConditions.Builder().build()
            for (model in needDownload) {
                modelManager.download(model, conditions).awaitSafe()
                if (modelManager.isModelDownloaded(model).awaitSafe() == true) {
                    anyReady = true
                }
            }
            _isDownloadingModels.value = false
        }

        if (enModel != null && enRecognizer == null && modelManager.isModelDownloaded(enModel).awaitSafe() == true) {
            enRecognizer = DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(enModel).build())
        }
        if (bnModel != null && bnRecognizer == null && modelManager.isModelDownloaded(bnModel).awaitSafe() == true) {
            bnRecognizer = DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(bnModel).build())
        }

        val readyNow = when (languageMode) {
            AutoCleanLanguageMode.BANGLA -> bnRecognizer != null
            AutoCleanLanguageMode.ENGLISH -> enRecognizer != null
            AutoCleanLanguageMode.AUTO -> bnRecognizer != null || enRecognizer != null
        }
        _isReady.value = readyNow
        _statusText.value = when {
            bnRecognizer != null && enRecognizer != null -> "Auto-Clean Ready (বাংলা + EN)"
            bnRecognizer != null -> "Auto-Clean Ready (বাংলা)"
            enRecognizer != null -> "Auto-Clean Ready (English)"
            else -> "Connect once to download BN/EN handwriting model"
        }
        readyNow
    }

    /**
     * Recognizes a batch of timed strokes (scaled into 1000x1414 virtual page coordinates)
     * into crisp Unicode Bangla or English text, and auto-solves trailing '=' Math Notes equations!
     */
    suspend fun recognizeStrokes(
        strokes: List<TimedInkStroke>,
        languageMode: AutoCleanLanguageMode
    ): String? = withContext(Dispatchers.IO) {
        if (strokes.isEmpty()) return@withContext null
        val ready = ensureModelsReady(languageMode)
        if (!ready) return@withContext null

        val inkBuilder = Ink.builder()
        for (stroke in strokes) {
            if (stroke.points.isEmpty()) continue
            val sb = Ink.Stroke.builder()
            for (pt in stroke.points) {
                sb.addPoint(Ink.Point.create(pt.xNorm * 1000f, pt.yNorm * 1414f, pt.timestampMs))
            }
            inkBuilder.addStroke(sb.build())
        }
        val ink = inkBuilder.build()
        if (ink.strokes.isEmpty()) return@withContext null

        val rawRecognized = when (languageMode) {
            AutoCleanLanguageMode.BANGLA -> recognizeWith(bnRecognizer, ink)?.first
            AutoCleanLanguageMode.ENGLISH -> recognizeWith(enRecognizer, ink)?.first
            AutoCleanLanguageMode.AUTO -> {
                val bnRes = recognizeWith(bnRecognizer, ink)
                val enRes = recognizeWith(enRecognizer, ink)
                pickBestBanglaOrEnglish(bnRes, enRes)
            }
        }?.trim()?.replace(Regex("\\s+"), " ")

        if (rawRecognized.isNullOrBlank()) return@withContext null

        // Apple iPad Math Notes magic: if user wrote an expression ending in '=', append solved answer!
        MathNotesEvaluator.tryAutoCompleteEquation(rawRecognized) ?: rawRecognized
    }

    private suspend fun recognizeWith(
        recognizer: DigitalInkRecognizer?,
        ink: Ink
    ): Pair<String, Float>? {
        if (recognizer == null) return null
        val result = recognizer.recognize(ink).awaitSafe() ?: return null
        val top = result.candidates.firstOrNull() ?: return null
        val text = top.text.trim()
        if (text.isBlank()) return null
        // Lower score in ML Kit Digital Ink = higher confidence (negative log-likelihood or distance)
        val score = top.score ?: 0f
        return text to score
    }

    private fun pickBestBanglaOrEnglish(
        bnRes: Pair<String, Float>?,
        enRes: Pair<String, Float>?
    ): String? {
        if (bnRes == null) return enRes?.first
        if (enRes == null) return bnRes.first
        val bnHasBengaliChars = bnRes.first.any { it in '\u0980'..'\u09FF' }
        val enLooksCleanLatin = enRes.first.all { it.code in 32..126 } &&
            enRes.first.any { it.isLetterOrDigit() }
        return when {
            // ML Kit scores: smaller score means stronger match
            bnHasBengaliChars && bnRes.second <= enRes.second + 0.35f -> bnRes.first
            enLooksCleanLatin && enRes.second < bnRes.second -> enRes.first
            bnHasBengaliChars -> bnRes.first
            else -> enRes.first
        }
    }

    fun close() {
        runCatching { enRecognizer?.close() }
        runCatching { bnRecognizer?.close() }
        enRecognizer = null
        bnRecognizer = null
    }
}

/**
 * Laser-Straight Auto-Highlighter & Text-Line Magnetic Snapper.
 * Straightens wavy hand-drawn highlight or underline strokes onto exact PDF text lines
 * or razor-straight horizontal/vertical bands.
 */
object HighlighterStraightener {
    data class StraightenedResult(
        val points: List<NormalizedPoint>,
        val suggestedStrokeWidth: Float? = null,
        val snappedToTextLine: Boolean = false
    )

    fun straightenIfApplicable(
        points: List<NormalizedPoint>,
        positionedTextLines: List<PositionedTextLine>,
        currentStrokeWidth: Float
    ): StraightenedResult {
        if (points.size < 2) return StraightenedResult(points)

        val minX = points.minOf { it.x }
        val maxX = points.maxOf { it.x }
        val minY = points.minOf { it.y }
        val maxY = points.maxOf { it.y }
        val spanX = maxX - minX
        val spanY = maxY - minY

        // 1. Horizontal line / word highlight detection
        if (spanX >= 0.022f && spanX >= spanY * 1.45f) {
            val avgY = points.map { it.y }.average().toFloat()
            val startX = if (points.first().x <= points.last().x) minX else maxX
            val endX = if (points.first().x <= points.last().x) maxX else minX

            // Check if a PDF text line lies directly under this highlight stroke
            val matchedLine = positionedTextLines.firstOrNull { line ->
                val lineMidY = (line.topNorm + line.bottomNorm) * 0.5f
                val lineHalfH = max((line.bottomNorm - line.topNorm) * 0.65f, 0.018f)
                val yMatches = abs(avgY - lineMidY) <= lineHalfH
                val xOverlaps = max(minX, line.leftNorm) <= min(maxX, line.rightNorm) + 0.02f
                yMatches && xOverlaps
            }

            if (matchedLine != null) {
                val snapY = (matchedLine.topNorm + matchedLine.bottomNorm) * 0.5f
                val lineHeightStroke = ((matchedLine.bottomNorm - matchedLine.topNorm) * 780f)
                    .coerceIn(12f, 28f)
                val clampedStartX = startX.coerceIn(
                    (matchedLine.leftNorm - 0.008f).coerceAtLeast(0.01f),
                    (matchedLine.rightNorm + 0.008f).coerceAtMost(0.99f)
                )
                val clampedEndX = endX.coerceIn(
                    (matchedLine.leftNorm - 0.008f).coerceAtLeast(0.01f),
                    (matchedLine.rightNorm + 0.008f).coerceAtMost(0.99f)
                )
                return StraightenedResult(
                    points = listOf(
                        NormalizedPoint(clampedStartX, snapY, 1.0f),
                        NormalizedPoint(clampedEndX, snapY, 1.0f)
                    ),
                    suggestedStrokeWidth = lineHeightStroke,
                    snappedToTextLine = true
                )
            }

            // Straighten cleanly onto mean horizontal axis (works on Notebooks & scanned PDFs too!)
            return StraightenedResult(
                points = listOf(
                    NormalizedPoint(startX, avgY, 1.0f),
                    NormalizedPoint(endX, avgY, 1.0f)
                ),
                suggestedStrokeWidth = currentStrokeWidth,
                snappedToTextLine = false
            )
        }

        // 2. Vertical margin highlight detection
        if (spanY >= 0.03f && spanY >= spanX * 2.4f) {
            val avgX = points.map { it.x }.average().toFloat()
            val startY = if (points.first().y <= points.last().y) minY else maxY
            val endY = if (points.first().y <= points.last().y) maxY else minY
            return StraightenedResult(
                points = listOf(
                    NormalizedPoint(avgX, startY, 1.0f),
                    NormalizedPoint(avgX, endY, 1.0f)
                ),
                suggestedStrokeWidth = currentStrokeWidth,
                snappedToTextLine = false
            )
        }

        return StraightenedResult(points)
    }
}

/**
 * Redmi Notes / Apple iPad Notes Draw-and-Hold Geometric Shape Perfection Engine:
 * Detects clean Triangles (3 corners), Rotated Diamonds / Rectangles / Squares (4 corners),
 * Circles / Ovals, and Straight Lines when the user holds their finger still at the end of a stroke,
 * and generates a smooth perfected polyline that preserves the active Pencil / Fountain Pen / Pen texture!
 */
object SmartShapeRecognizer {
    data class RecognizedShape(
        val toolType: AnnotationToolType,
        val points: List<NormalizedPoint>,
        val shapeLabel: String = ""
    )

    fun recognize(
        points: List<NormalizedPoint>,
        preserveBrushTool: AnnotationToolType? = null
    ): RecognizedShape? {
        if (points.size < 6) return null
        val first = points.first()
        val last = points.last()

        var pathLen = 0f
        for (i in 1 until points.size) {
            pathLen += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        if (pathLen < 0.045f) return null

        val minX = points.minOf { it.x }
        val maxX = points.maxOf { it.x }
        val minY = points.minOf { it.y }
        val maxY = points.maxOf { it.y }
        val bw = (maxX - minX).coerceAtLeast(0.001f)
        val bh = (maxY - minY).coerceAtLeast(0.001f)
        val diag = hypot(bw, bh)
        val startEndDist = hypot(last.x - first.x, last.y - first.y)

        // 1. Straight Line: path length almost equals direct endpoint distance
        if (startEndDist > 0.045f && (pathLen / startEndDist) < 1.13f) {
            val dx = abs(last.x - first.x)
            val dy = abs(last.y - first.y)
            val snappedEnd = when {
                dy < dx * 0.11f -> last.copy(y = first.y)
                dx < dy * 0.11f -> last.copy(x = first.x)
                else -> last
            }
            val outTool = preserveBrushTool ?: AnnotationToolType.LINE
            val linePts = if (preserveBrushTool != null) {
                interpolateSegment(first, snappedEnd, steps = 28)
            } else {
                listOf(first.copy(pressure = 1f), snappedEnd.copy(pressure = 1f))
            }
            return RecognizedShape(
                toolType = outTool,
                points = linePts,
                shapeLabel = "Line"
            )
        }

        // Check if stroke forms a closed loop (either end is near start, or end crosses near early portion of stroke)
        var loopStartIdx = 0
        var minCloseDist = startEndDist
        val earlySearchLimit = (points.size * 0.30f).toInt().coerceAtLeast(1)
        for (i in 0 until earlySearchLimit) {
            val d = hypot(last.x - points[i].x, last.y - points[i].y)
            if (d < minCloseDist) {
                minCloseDist = d
                loopStartIdx = i
            }
        }

        val isClosed = minCloseDist < diag * 0.36f && bw > 0.032f && bh > 0.032f && pathLen > diag * 1.55f
        if (!isClosed) return null

        val loopPoints = if (loopStartIdx > 0 && points.size - loopStartIdx >= 8) {
            points.subList(loopStartIdx, points.size)
        } else {
            points
        }

        val cx = (minX + maxX) * 0.5f
        val cy = (minY + maxY) * 0.5f
        val rx = bw * 0.5f
        val ry = bh * 0.5f

        // Measure ellipse fit error
        var ellipseErr = 0f
        for (p in loopPoints) {
            val nx = (p.x - cx) / rx
            val ny = (p.y - cy) / ry
            ellipseErr += abs(hypot(nx, ny) - 1f)
        }
        ellipseErr /= loopPoints.size

        // Extract dominant corner vertices of the closed loop using Ramer-Douglas-Peucker simplification
        val corners = extractClosedPolygonCorners(loopPoints, diag)

        // 2. TRIANGLE Detection (3 distinct corners — just like Redmi Notes!)
        if (corners.size == 3 && ellipseErr > 0.075f) {
            val regularizedTri = regularizeTriangleEdges(corners)
            val triPoly = buildClosedPolygonPolyline(regularizedTri, stepsPerEdge = 26)
            return RecognizedShape(
                toolType = preserveBrushTool ?: AnnotationToolType.PEN,
                points = triPoly,
                shapeLabel = "Triangle"
            )
        }

        // 3. QUADRILATERAL / ROTATED DIAMOND / SQUARE / RECTANGLE Detection (4 distinct corners)
        if (corners.size == 4 && ellipseErr > 0.082f) {
            val regularizedQuad = regularizeOrientedRectangle(corners)
            val outTool = preserveBrushTool ?: AnnotationToolType.PEN
            val quadPoly = buildClosedPolygonPolyline(regularizedQuad, stepsPerEdge = 24)
            return RecognizedShape(
                toolType = outTool,
                points = quadPoly,
                shapeLabel = "Rectangle"
            )
        }

        // 4. CIRCLE / OVAL Detection
        if (ellipseErr < 0.23f || (corners.size >= 5 && ellipseErr < 0.27f)) {
            val isNearCircle = abs(bw - bh) / max(bw, bh) < 0.16f
            val finalRx = if (isNearCircle) (rx + ry) * 0.5f else rx
            val finalRy = if (isNearCircle) (rx + ry) * 0.5f else ry
            return if (preserveBrushTool != null) {
                val steps = 72
                val circlePoly = (0..steps).map { idx ->
                    val ang = (2.0 * PI * idx) / steps
                    NormalizedPoint(
                        x = cx + finalRx * cos(ang).toFloat(),
                        y = cy + finalRy * sin(ang).toFloat(),
                        pressure = 0.92f
                    )
                }
                RecognizedShape(
                    toolType = preserveBrushTool,
                    points = circlePoly,
                    shapeLabel = if (isNearCircle) "Circle" else "Oval"
                )
            } else {
                RecognizedShape(
                    toolType = AnnotationToolType.CIRCLE,
                    points = listOf(
                        NormalizedPoint(cx - finalRx, cy - finalRy, 1f),
                        NormalizedPoint(cx + finalRx, cy + finalRy, 1f)
                    ),
                    shapeLabel = if (isNearCircle) "Circle" else "Oval"
                )
            }
        }

        // Fallback: if 3 corners were found even with slightly lower ellipseErr, snap to Triangle
        if (corners.size == 3) {
            val regularizedTri = regularizeTriangleEdges(corners)
            return RecognizedShape(
                toolType = preserveBrushTool ?: AnnotationToolType.PEN,
                points = buildClosedPolygonPolyline(regularizedTri, stepsPerEdge = 26),
                shapeLabel = "Triangle"
            )
        }

        return null
    }

    private fun extractClosedPolygonCorners(loopPoints: List<NormalizedPoint>, diag: Float): List<NormalizedPoint> {
        if (loopPoints.size < 6) return emptyList()
        // Simplify open chain from first to last with RDP
        val eps = (diag * 0.072f).coerceAtLeast(0.012f)
        val simplified = rdpSimplify(loopPoints, eps).toMutableList()
        // If last vertex is close to first vertex (closure), drop last
        if (simplified.size > 2 && hypot(simplified.last().x - simplified.first().x, simplified.last().y - simplified.first().y) < diag * 0.25f) {
            simplified.removeAt(simplified.lastIndex)
        }
        if (simplified.size < 3) return simplified

        // Iteratively remove vertices with very flat turn angles (> 148° interior collinearity) or too close together
        var changed = true
        while (changed && simplified.size > 3) {
            changed = false
            val n = simplified.size
            for (i in 0 until n) {
                val prev = simplified[(i - 1 + n) % n]
                val curr = simplified[i]
                val next = simplified[(i + 1) % n]
                val dPrev = hypot(curr.x - prev.x, curr.y - prev.y)
                if (dPrev < diag * 0.14f) {
                    simplified.removeAt(i)
                    changed = true
                    break
                }
                val v1x = curr.x - prev.x
                val v1y = curr.y - prev.y
                val v2x = next.x - curr.x
                val v2y = next.y - curr.y
                val len1 = hypot(v1x, v1y).coerceAtLeast(1e-5f)
                val len2 = hypot(v2x, v2y).coerceAtLeast(1e-5f)
                val cosTurn = ((v1x * v2x + v1y * v2y) / (len1 * len2)).coerceIn(-1f, 1f)
                // If deflection angle is less than ~28 degrees (cosTurn > 0.88f), it's along a straight side, not a corner
                if (cosTurn > 0.87f) {
                    simplified.removeAt(i)
                    changed = true
                    break
                }
            }
        }
        return simplified
    }

    private fun rdpSimplify(pts: List<NormalizedPoint>, epsilon: Float): List<NormalizedPoint> {
        if (pts.size < 3) return pts
        val first = pts.first()
        val last = pts.last()
        var maxDist = -1f
        var index = 0
        for (i in 1 until pts.lastIndex) {
            val d = perpendicularDistance(pts[i], first, last)
            if (d > maxDist) {
                maxDist = d
                index = i
            }
        }
        return if (maxDist > epsilon) {
            val left = rdpSimplify(pts.subList(0, index + 1), epsilon)
            val right = rdpSimplify(pts.subList(index, pts.size), epsilon)
            left.dropLast(1) + right
        } else {
            listOf(first, last)
        }
    }

    private fun perpendicularDistance(pt: NormalizedPoint, lineStart: NormalizedPoint, lineEnd: NormalizedPoint): Float {
        val dx = lineEnd.x - lineStart.x
        val dy = lineEnd.y - lineStart.y
        val mag = hypot(dx, dy)
        if (mag < 1e-6f) return hypot(pt.x - lineStart.x, pt.y - lineStart.y)
        val u = (((pt.x - lineStart.x) * dx + (pt.y - lineStart.y) * dy) / (mag * mag)).coerceIn(0f, 1f)
        val projX = lineStart.x + u * dx
        val projY = lineStart.y + u * dy
        return hypot(pt.x - projX, pt.y - projY)
    }

    /**
     * Regularizes a 3-vertex triangle: if any edge is within ~7.5° of horizontal or vertical,
     * snaps that edge to clean horizontal or vertical (matching Redmi Notes right/isosceles triangles).
     */
    private fun regularizeTriangleEdges(corners: List<NormalizedPoint>): List<NormalizedPoint> {
        if (corners.size != 3) return corners
        val out = corners.toMutableList()
        for (i in 0 until 3) {
            val a = out[i]
            val b = out[(i + 1) % 3]
            val dx = abs(b.x - a.x)
            val dy = abs(b.y - a.y)
            if (dx > 0.02f && dy < dx * 0.13f) {
                val avgY = (a.y + b.y) * 0.5f
                out[i] = a.copy(y = avgY)
                out[(i + 1) % 3] = b.copy(y = avgY)
            } else if (dy > 0.02f && dx < dy * 0.13f) {
                val avgX = (a.x + b.x) * 0.5f
                out[i] = a.copy(x = avgX)
                out[(i + 1) % 3] = b.copy(x = avgX)
            }
        }
        return out
    }

    /**
     * Regularizes a 4-vertex quadrilateral into a crisp 90°-cornered rectangle or square
     * while preserving its natural rotation angle (so tilted diamonds stay tilted diamonds!).
     */
    private fun regularizeOrientedRectangle(corners: List<NormalizedPoint>): List<NormalizedPoint> {
        if (corners.size != 4) return corners
        val cx = corners.map { it.x }.average().toFloat()
        val cy = corners.map { it.y }.average().toFloat()

        // Determine dominant edge orientation angle from the first edge
        val e0x = corners[1].x - corners[0].x
        val e0y = corners[1].y - corners[0].y
        var angle = atan2(e0y.toDouble(), e0x.toDouble()).toFloat()

        // Snap near-axis-aligned angles (within 8 degrees of 0, 90, 180, -90) to exact axis alignment
        val deg = Math.toDegrees(angle.toDouble()).toFloat()
        val nearest90 = kotlin.math.round(deg / 90f) * 90f
        if (abs(deg - nearest90) <= 8.5f) {
            angle = Math.toRadians(nearest90.toDouble()).toFloat()
        }

        val cosA = cos(angle)
        val sinA = sin(angle)

        var minU = Float.MAX_VALUE
        var maxU = -Float.MAX_VALUE
        var minV = Float.MAX_VALUE
        var maxV = -Float.MAX_VALUE
        for (p in corners) {
            val dx = p.x - cx
            val dy = p.y - cy
            val u = dx * cosA + dy * sinA
            val v = -dx * sinA + dy * cosA
            if (u < minU) minU = u
            if (u > maxU) maxU = u
            if (v < minV) minV = v
            if (v > maxV) maxV = v
        }

        var halfU = (maxU - minU) * 0.5f
        var halfV = (maxV - minV) * 0.5f
        // If nearly square (within 14%), snap to equal sides
        if (abs(halfU - halfV) / max(halfU, halfV).coerceAtLeast(1e-4f) < 0.14f) {
            val avgHalf = (halfU + halfV) * 0.5f
            halfU = avgHalf
            halfV = avgHalf
        }

        fun toWorld(u: Float, v: Float): NormalizedPoint {
            val wx = cx + u * cosA - v * sinA
            val wy = cy + u * sinA + v * cosA
            return NormalizedPoint(wx, wy, 0.92f)
        }

        return listOf(
            toWorld(-halfU, -halfV),
            toWorld(halfU, -halfV),
            toWorld(halfU, halfV),
            toWorld(-halfU, halfV)
        )
    }

    private fun interpolateSegment(a: NormalizedPoint, b: NormalizedPoint, steps: Int): List<NormalizedPoint> {
        return (0..steps).map { idx ->
            val t = idx.toFloat() / steps
            NormalizedPoint(
                x = a.x + (b.x - a.x) * t,
                y = a.y + (b.y - a.y) * t,
                pressure = 0.90f
            )
        }
    }

    private fun buildClosedPolygonPolyline(vertices: List<NormalizedPoint>, stepsPerEdge: Int): List<NormalizedPoint> {
        if (vertices.isEmpty()) return emptyList()
        val result = ArrayList<NormalizedPoint>(vertices.size * stepsPerEdge + 2)
        val n = vertices.size
        for (i in 0 until n) {
            val a = vertices[i]
            val b = vertices[(i + 1) % n]
            val limit = if (i == n - 1) stepsPerEdge else stepsPerEdge - 1
            for (s in 0..limit) {
                val t = s.toFloat() / stepsPerEdge
                result.add(
                    NormalizedPoint(
                        x = a.x + (b.x - a.x) * t,
                        y = a.y + (b.y - a.y) * t,
                        pressure = 0.92f
                    )
                )
            }
        }
        return result
    }
}

/**
 * Samsung Notes-style "Straighten & Align Handwriting" Engine:
 * Clusters freehand Pen/Pencil/Fountain strokes into horizontal text rows, deskews tilted rows to 0°,
 * and aligns every row cleanly onto evenly spaced horizontal baselines.
 */
object SamsungHandwritingAligner {
    fun alignPageHandwriting(pageAnnotations: List<AnnotationEntity>): List<AnnotationEntity> {
        val strokeAnns = pageAnnotations.filter {
            it.toolType == AnnotationToolType.PEN.name ||
                it.toolType == AnnotationToolType.FOUNTAIN_PEN.name ||
                it.toolType == AnnotationToolType.PENCIL.name
        }
        if (strokeAnns.isEmpty()) return emptyList()

        data class StrokeBox(
            val ann: AnnotationEntity,
            val pts: List<NormalizedPoint>,
            val minY: Float,
            val maxY: Float,
            val centerY: Float,
            val centerX: Float
        )

        val boxes = strokeAnns.mapNotNull { ann ->
            val pts = ann.getPoints()
            if (pts.isEmpty()) null
            else {
                val minY = pts.minOf { it.y }
                val maxY = pts.maxOf { it.y }
                val minX = pts.minOf { it.x }
                val maxX = pts.maxOf { it.x }
                StrokeBox(ann, pts, minY, maxY, (minY + maxY) * 0.5f, (minX + maxX) * 0.5f)
            }
        }.sortedBy { it.centerY }

        if (boxes.isEmpty()) return emptyList()

        // Cluster strokes into writing lines based on vertical proximity
        val rows = mutableListOf<MutableList<StrokeBox>>()
        for (box in boxes) {
            val existingRow = rows.firstOrNull { row ->
                val rowAvgY = row.map { it.centerY }.average().toFloat()
                val rowAvgH = row.map { (it.maxY - it.minY).coerceAtLeast(0.022f) }.average().toFloat()
                abs(box.centerY - rowAvgY) <= max(rowAvgH * 1.15f, 0.035f)
            }
            if (existingRow != null) {
                existingRow.add(box)
            } else {
                rows.add(mutableListOf(box))
            }
        }

        val updated = mutableListOf<AnnotationEntity>()
        val firstRowY = rows.first().map { it.centerY }.average().toFloat().coerceIn(0.08f, 0.85f)
        val lineStepY = 0.056f

        rows.forEachIndexed { rowIdx, row ->
            val targetRowY = (firstRowY + rowIdx * lineStepY).coerceAtMost(0.94f)
            // Compute gentle linear regression slope across strokes in this row to deskew tilt
            val meanX = row.map { it.centerX }.average().toFloat()
            val meanY = row.map { it.centerY }.average().toFloat()
            var num = 0f
            var den = 0f
            if (row.size >= 2) {
                for (b in row) {
                    val dx = b.centerX - meanX
                    num += dx * (b.centerY - meanY)
                    den += dx * dx
                }
            }
            val slope = if (den > 0.0005f) (num / den).coerceIn(-0.35f, 0.35f) else 0f
            val angleRad = -atan2(slope.toDouble(), 1.0)
            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()

            for (box in row) {
                val alignedPts = box.pts.map { p ->
                    // Rotate around row center to level tilt, then shift onto neat horizontal baseline
                    val rx = p.x - meanX
                    val ry = p.y - meanY
                    val rotX = rx * cosA - ry * sinA + meanX
                    val rotY = rx * sinA + ry * cosA + targetRowY
                    p.copy(
                        x = rotX.coerceIn(0.02f, 0.98f),
                        y = rotY.coerceIn(0.02f, 0.98f)
                    )
                }
                updated.add(
                    box.ann.copy(pointsEncoded = NormalizedPoint.encodeList(alignedPts))
                )
            }
        }
        return updated
    }
}

/**
 * Apple iPad Math Notes-style Expression Evaluator.
 * Supports +, -, *, ×, /, ÷, ^, (), %, sqrt(), sin(), cos(), tan(), pi, AND Bengali digits (০-৯)!
 */
object MathNotesEvaluator {
    private val bnToAscii = mapOf(
        '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
        '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
    )
    private val asciiToBn = bnToAscii.entries.associate { (k, v) -> v to k }

    fun tryAutoCompleteEquation(text: String): String? {
        val trimmed = text.trim()
        if (!trimmed.endsWith("=")) return null
        val exprPart = trimmed.dropLast(1).trim()
        if (exprPart.isBlank()) return null
        val useBanglaDigits = exprPart.any { it in bnToAscii }
        val result = evaluate(exprPart) ?: return null
        val formatted = formatNumber(result, useBanglaDigits)
        return "$exprPart = $formatted"
    }

    fun evaluateFormatted(expression: String): String? {
        val cleaned = expression.trim().removeSuffix("=").trim()
        if (cleaned.isBlank()) return null
        val useBangla = cleaned.any { it in bnToAscii }
        val value = evaluate(cleaned) ?: return null
        return formatNumber(value, useBangla)
    }

    fun evaluate(rawExpression: String): Double? {
        val normalized = buildString {
            for (ch in rawExpression) {
                append(
                    when (ch) {
                        in bnToAscii -> bnToAscii[ch]!!
                        '×', 'x', 'X' -> '*'
                        '÷' -> '/'
                        '−', '–', '—' -> '-'
                        ',' -> ""
                        else -> ch
                    }
                )
            }
        }.replace(Regex("(\\d+(?:\\.\\d+)?)\\s*%\\s*of\\s*(\\d+(?:\\.\\d+)?)", RegexOption.IGNORE_CASE)) { m ->
            "((${m.groupValues[1]}/100.0)*${m.groupValues[2]})"
        }.replace("%", "/100.0")
            .replace("pi", PI.toString(), ignoreCase = true)
            .replace("π", PI.toString())
            .replace(" ", "")

        if (normalized.isBlank()) return null
        return runCatching {
            val parser = ExprParser(normalized)
            val v = parser.parseExpression()
            if (parser.pos == normalized.length && v.isFinite()) v else null
        }.getOrNull()
    }

    private fun formatNumber(value: Double, useBanglaDigits: Boolean): String {
        val rounded = if (abs(value - value.toLong()) < 1e-9) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')
        }
        return if (!useBanglaDigits) rounded else rounded.map { asciiToBn[it] ?: it }.joinToString("")
    }

    private class ExprParser(private val s: String) {
        var pos = 0

        fun parseExpression(): Double {
            var x = parseTerm()
            while (pos < s.length) {
                when (s[pos]) {
                    '+' -> { pos++; x += parseTerm() }
                    '-' -> { pos++; x -= parseTerm() }
                    else -> break
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (pos < s.length) {
                when (s[pos]) {
                    '*' -> { pos++; x *= parsePower() }
                    '/' -> { pos++; x /= parsePower() }
                    else -> break
                }
            }
            return x
        }

        private fun parsePower(): Double {
            var x = parseFactor()
            if (pos < s.length && s[pos] == '^') {
                pos++
                x = x.pow(parsePower())
            }
            return x
        }

        private fun parseFactor(): Double {
            if (pos < s.length && s[pos] == '+') { pos++; return parseFactor() }
            if (pos < s.length && s[pos] == '-') { pos++; return -parseFactor() }
            val start = pos
            if (pos < s.length && s[pos] == '(') {
                pos++
                val x = parseExpression()
                if (pos < s.length && s[pos] == ')') pos++
                return x
            }
            while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
            if (pos > start) {
                return s.substring(start, pos).toDouble()
            }
            while (pos < s.length && s[pos].isLetter()) pos++
            val func = s.substring(start, pos).lowercase(Locale.US)
            if (func.isNotEmpty()) {
                val arg = parseFactor()
                return when (func) {
                    "sqrt" -> sqrt(arg)
                    "sin" -> sin(Math.toRadians(arg))
                    "cos" -> cos(Math.toRadians(arg))
                    "tan" -> kotlin.math.tan(Math.toRadians(arg))
                    "abs" -> abs(arg)
                    else -> throw IllegalArgumentException("Unknown func $func")
                }
            }
            throw IllegalArgumentException("Unexpected char at $pos")
        }
    }
}
