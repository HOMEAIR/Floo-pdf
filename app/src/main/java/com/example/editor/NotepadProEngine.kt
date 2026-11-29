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
 * Apple iPad Notes-style Instant Auto-Shape Recognizer:
 * Detects clean Lines, Circles/Ovals, and Rectangles/Squares from freehand strokes.
 */
object SmartShapeRecognizer {
    data class RecognizedShape(
        val toolType: AnnotationToolType,
        val points: List<NormalizedPoint>
    )

    fun recognize(points: List<NormalizedPoint>): RecognizedShape? {
        if (points.size < 6) return null
        val first = points.first()
        val last = points.last()

        var pathLen = 0f
        for (i in 1 until points.size) {
            pathLen += hypot(points[i].x - points[i - 1].x, points[i].y - points[i - 1].y)
        }
        if (pathLen < 0.06f) return null

        val minX = points.minOf { it.x }
        val maxX = points.maxOf { it.x }
        val minY = points.minOf { it.y }
        val maxY = points.maxOf { it.y }
        val bw = (maxX - minX).coerceAtLeast(0.001f)
        val bh = (maxY - minY).coerceAtLeast(0.001f)
        val diag = hypot(bw, bh)
        val startEndDist = hypot(last.x - first.x, last.y - first.y)

        // 1. Straight Line: path length almost equals direct endpoint distance
        if (startEndDist > 0.055f && (pathLen / startEndDist) < 1.11f) {
            // Gently snap near-horizontal or near-vertical lines to exact 0° / 90°
            val dx = abs(last.x - first.x)
            val dy = abs(last.y - first.y)
            val snappedEnd = when {
                dy < dx * 0.12f -> last.copy(y = first.y)
                dx < dy * 0.12f -> last.copy(x = first.x)
                else -> last
            }
            return RecognizedShape(
                toolType = AnnotationToolType.LINE,
                points = listOf(first.copy(pressure = 1f), snappedEnd.copy(pressure = 1f))
            )
        }

        // 2. Closed Shapes (Circle/Oval vs Rectangle/Square)
        val isClosed = startEndDist < diag * 0.28f && bw > 0.045f && bh > 0.045f
        if (isClosed) {
            val cx = (minX + maxX) * 0.5f
            val cy = (minY + maxY) * 0.5f
            val rx = bw * 0.5f
            val ry = bh * 0.5f

            // Measure normalized distance to ellipse boundary vs rectangle boundary
            var ellipseErr = 0f
            var rectErr = 0f
            for (p in points) {
                val nx = (p.x - cx) / rx
                val ny = (p.y - cy) / ry
                ellipseErr += abs(hypot(nx, ny) - 1f)

                val dxEdge = min(abs(p.x - minX), abs(p.x - maxX)) / rx
                val dyEdge = min(abs(p.y - minY), abs(p.y - maxY)) / ry
                rectErr += min(dxEdge, dyEdge)
            }
            ellipseErr /= points.size
            rectErr /= points.size

            if (ellipseErr < 0.20f && ellipseErr <= rectErr * 1.15f) {
                return RecognizedShape(
                    toolType = AnnotationToolType.CIRCLE,
                    points = listOf(NormalizedPoint(minX, minY, 1f), NormalizedPoint(maxX, maxY, 1f))
                )
            }
            if (rectErr < 0.19f) {
                return RecognizedShape(
                    toolType = AnnotationToolType.RECTANGLE,
                    points = listOf(NormalizedPoint(minX, minY, 1f), NormalizedPoint(maxX, maxY, 1f))
                )
            }
        }
        return null
    }
}

/**
 * Samsung Notes-style "Straighten & Align Handwriting" Engine:
 * Clusters freehand Pen/Pencil strokes into horizontal text rows, deskews tilted rows to 0°,
 * and aligns every row cleanly onto evenly spaced horizontal baselines.
 */
object SamsungHandwritingAligner {
    fun alignPageHandwriting(pageAnnotations: List<AnnotationEntity>): List<AnnotationEntity> {
        val strokeAnns = pageAnnotations.filter {
            it.toolType == AnnotationToolType.PEN.name || it.toolType == AnnotationToolType.PENCIL.name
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
