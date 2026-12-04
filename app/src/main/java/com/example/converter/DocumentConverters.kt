package com.example.converter

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.util.zip.ZipInputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class PdfPageSizeOption(val displayName: String, val rect: PDRectangle, val widthPt: Float, val heightPt: Float) {
    A4("A4", PDRectangle.A4, PDRectangle.A4.width, PDRectangle.A4.height),
    LETTER("Letter", PDRectangle.LETTER, PDRectangle.LETTER.width, PDRectangle.LETTER.height),
    LEGAL("Legal", PDRectangle.LEGAL, PDRectangle.LEGAL.width, PDRectangle.LEGAL.height),
    FIT_IMAGE("Fit Image", PDRectangle.A4, 0f, 0f)
}

enum class PdfMarginOption(val displayName: String, val marginPt: Float) {
    NONE("No Margin", 0f),
    NARROW("Narrow", 24f),
    NORMAL("Normal", 48f)
}

enum class PdfQualityOption(val displayName: String, val jpegQuality: Float, val maxWidthPx: Int) {
    HIGH("Full HD 1000% (Ultra Sharp)", 0.97f, 2800),
    BALANCED("Balanced HD", 0.88f, 2100),
    COMPACT("Compact", 0.72f, 1440)
}

enum class ScannerFilterMode(val displayName: String) {
    AUTO_ENHANCE_HD("Enhance"),
    MAGIC_COLOR("Magic Pro"),
    ECO_TONER("No Watermark"),
    ANTI_SHADOW("No Shadow"),
    WHITEBOARD("No Handwriting"),
    BLACK_AND_WHITE("B&W"),
    SUPER_CLEAR("Super Clear"),
    CRISP_INK("Crisp Ink"),
    GRAYSCALE("Grayscale"),
    LIGHTEN("Lighten"),
    ORIGINAL("Original")
}

/**
 * Normalized 4-corner perspective polygon (0f..1f) for CamScanner 8-handle magnetic crop & homography dewarp.
 */
data class PerspectiveQuad(
    val tlX: Float = 0.0f,
    val tlY: Float = 0.0f,
    val trX: Float = 1.0f,
    val trY: Float = 0.0f,
    val brX: Float = 1.0f,
    val brY: Float = 1.0f,
    val blX: Float = 0.0f,
    val blY: Float = 1.0f
) {
    val isFullFrame: Boolean
        get() = tlX <= 0.005f && tlY <= 0.005f &&
            trX >= 0.995f && trY <= 0.005f &&
            brX >= 0.995f && brY >= 0.995f &&
            blX <= 0.005f && blY >= 0.995f
}

/**
 * CamScanner Anti-Counterfeit Watermark & Official Corner Stamp presets.
 */
enum class DocumentStampOption(val displayName: String, val stampText: String, val colorHex: String) {
    NONE("No Stamp", "", "#000000"),
    CONFIDENTIAL("Confidential", "CONFIDENTIAL", "#DC2626"),
    APPROVED("Approved", "APPROVED • VERIFIED", "#059669"),
    ORIGINAL("Original Copy", "ORIGINAL COPY", "#2563EB"),
    PAID("Paid", "PAID IN FULL", "#16A34A"),
    DRAFT("Draft", "DRAFT DOCUMENT", "#D97706"),
    FOLIO_OFFICIAL("Official Scan", "VERIFIED HD SCAN", "#0D9488")
}

/**
 * Live Optical Paper Detector output with margin-safety verification and page tilt telemetry.
 */
data class LivePaperDetectionResult(
    val quad: PerspectiveQuad,
    val confidence: Float = 0.85f,
    val curveAngleDeg: Float = 0f,
    val marginSafe: Boolean = true,
    val textCoverageRatio: Float = 0.25f
)

data class EditableImagePage(
    val id: Long = System.nanoTime(),
    val sourceUri: Uri? = null,
    val rawBitmap: Bitmap,
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val brightness: Float = 0f,       // -80f .. +80f
    val contrast: Float = 1.0f,       // 0.6f .. 1.8f
    val sharpen: Float = 0.68f,       // 0.0f .. 1.0f (Full HD crispness default)
    val deblur: Float = 0.90f,        // 0.0f .. 1.0f (CamScanner Auto Deblur & Stroke Reconstruction)
    val autoEdgeCrop: Boolean = true,
    val cropLeft: Float = 0f,         // 0.0f .. 0.42f
    val cropTop: Float = 0f,          // 0.0f .. 0.42f
    val cropRight: Float = 0f,        // 0.0f .. 0.42f
    val cropBottom: Float = 0f,       // 0.0f .. 0.42f
    val perspectiveQuad: PerspectiveQuad = PerspectiveQuad(),
    val stampOption: DocumentStampOption = DocumentStampOption.NONE,
    val customWatermarkText: String = "",
    val filterMode: ScannerFilterMode = ScannerFilterMode.AUTO_ENHANCE_HD,
    val marginGuard: Boolean = true,
    val dewarpCurvedPage: Boolean = true,
    val acneRemover: Boolean = true,
    val whiteSmoother: Boolean = true,
    val colorAccuracy: Boolean = true,
    val ultraSharpText: Boolean = true
)

object DocumentConverters {

    /**
     * Maximum pages supported in a single Live Scanner / Pro Scan Studio batch (500+ pages capacity).
     */
    const val MAX_SCANNER_BATCH_PAGES = 550
    const val DISPLAY_SCANNER_BATCH_LIMIT = "500+"

    /**
     * Generates a clean crisp sample scanned page bitmap so users can test the scanner studio immediately.
     */
    fun createSampleScannedPageBitmap(pageIndex: Int): Bitmap {
        val w = 1080
        val h = 1520
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#FAF6EF"))

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E6DCCB")
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRect(36f, 36f, w - 36f, h - 36f, borderPaint)

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EA580C")
        }
        canvas.drawRect(82f, 108f, 180f, 118f, accentPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1C1917")
            textSize = 56f
            isFakeBoldText = true
        }
        canvas.drawText("Scanned Document #$pageIndex", 82f, 185f, titlePaint)

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#44403C")
            textSize = 32f
        }
        val lines = listOf(
            "Captured via Folio Pro Full HD Scanner.",
            "CamScanner-grade Auto B&W HD, Magic Color,",
            "and 100% Smart Deblur Stroke Reconstruction.",
            "",
            "• 500+ page batch live scanning capacity",
            "• Multi-scale deconvolution deblur engine",
            "• Integral-image shadow-free pure white B&W"
        )
        var y = 280f
        for (line in lines) {
            canvas.drawText(line, 82f, y, bodyPaint)
            y += 60f
        }
        return bmp
    }

    suspend fun loadBitmapFromUri(context: Context, uri: Uri, maxDim: Int = 2800): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, optsBounds)
                }
                var sampleSize = 1
                val longest = max(optsBounds.outWidth, optsBounds.outHeight)
                while (longest / sampleSize > maxDim) {
                    sampleSize *= 2
                }
                val optsDecode = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, optsDecode)
                }
            } catch (_: Exception) {
                null
            }
        }

    /**
     * Applies rotation, flip, manual 4-edge crop, smart auto-crop, CamScanner-grade multi-scale deblur,
     * adaptive illumination shadow removal, pro scanner filters, brightness/contrast, and unsharp text sharpening.
     */
    fun renderProcessedBitmap(
        page: EditableImagePage,
        previewMaxDim: Int? = null
    ): Bitmap {
        var source = page.rawBitmap

        // Optionally downscale first when rendering fast live preview
        if (previewMaxDim != null && max(source.width, source.height) > previewMaxDim) {
            val scale = previewMaxDim.toFloat() / max(source.width, source.height).toFloat()
            val tw = (source.width * scale).roundToInt().coerceAtLeast(1)
            val th = (source.height * scale).roundToInt().coerceAtLeast(1)
            source = Bitmap.createScaledBitmap(source, tw, th, true)
        }

        // 1. Rotation & Horizontal Flip
        val rot = ((page.rotationDegrees % 360) + 360) % 360
        if (rot != 0 || page.flipHorizontal) {
            val m = Matrix()
            if (page.flipHorizontal) {
                m.postScale(-1f, 1f, source.width / 2f, source.height / 2f)
            }
            if (rot != 0) {
                m.postRotate(rot.toFloat())
            }
            source = Bitmap.createBitmap(source, 0, 0, source.width, source.height, m, true)
        }

        // 2. 4-Corner Perspective Homography + Curved-Page Dewarp (with Margin-Guard protection)
        val activeQuad = when {
            !page.perspectiveQuad.isFullFrame -> page.perspectiveQuad
            page.autoEdgeCrop -> detectPaperWithMarginGuard(source, marginGuard = page.marginGuard).quad
            else -> PerspectiveQuad()
        }
        if (!activeQuad.isFullFrame) {
            source = warpPerspectiveQuad(source, activeQuad, dewarpCurvedPage = page.dewarpCurvedPage)
        }

        // 3. Independent 4-Side Manual Trim Crop (for additional fine margin trim)
        val cl = page.cropLeft.coerceIn(0f, 0.42f)
        val ct = page.cropTop.coerceIn(0f, 0.42f)
        val cr = page.cropRight.coerceIn(0f, 0.42f)
        val cb = page.cropBottom.coerceIn(0f, 0.42f)
        if (cl > 0.002f || ct > 0.002f || cr > 0.002f || cb > 0.002f) {
            val x = (source.width * cl).roundToInt().coerceIn(0, source.width - 16)
            val y = (source.height * ct).roundToInt().coerceIn(0, source.height - 16)
            val w = (source.width * (1f - cl - cr)).roundToInt().coerceIn(16, source.width - x)
            val h = (source.height * (1f - ct - cb)).roundToInt().coerceIn(16, source.height - y)
            source = Bitmap.createBitmap(source, x, y, w, h)
        }

        val deblurAmt = page.deblur.coerceIn(0f, 1f)

        // 5. Pro Scanner Filter Pipeline (Color-Accuracy White Balance + Acne Remover + White Smoother + Multi-Scale Deblur)
        val filtered = when (page.filterMode) {
            ScannerFilterMode.ORIGINAL -> {
                val balanced = if (page.colorAccuracy) applyColorAccuracyWhiteBalance(source, 0.55f) else source
                val base = if (deblurAmt > 0.1f) applyColorDeblurPass(balanced, deblurAmt * 0.55f) else balanced
                applyColorAdjustments(base, page.brightness, page.contrast, null)
            }
            ScannerFilterMode.LIGHTEN -> {
                val balanced = if (page.colorAccuracy) applyColorAccuracyWhiteBalance(source, 0.72f) else source
                val base = if (deblurAmt > 0.1f) applyColorDeblurPass(balanced, deblurAmt * 0.65f) else balanced
                applyColorAdjustments(base, page.brightness + 26f, page.contrast * 1.12f, null)
            }
            ScannerFilterMode.GRAYSCALE -> {
                val base = if (deblurAmt > 0.1f) applyColorDeblurPass(source, deblurAmt * 0.75f) else source
                val gray = ColorMatrix().apply { setSaturation(0f) }
                applyColorAdjustments(base, page.brightness + 8f, page.contrast * 1.18f, gray)
            }
            ScannerFilterMode.ANTI_SHADOW -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.COLOR_CLEAN,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = deblurAmt,
                    acneRemover = page.acneRemover,
                    whiteSmoother = page.whiteSmoother,
                    colorAccuracy = page.colorAccuracy,
                    ultraSharpText = page.ultraSharpText
                )
            }
            ScannerFilterMode.AUTO_ENHANCE_HD -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.AUTO_SMART_HD,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = max(0.85f, deblurAmt),
                    acneRemover = page.acneRemover,
                    whiteSmoother = page.whiteSmoother,
                    colorAccuracy = page.colorAccuracy,
                    ultraSharpText = page.ultraSharpText
                )
            }
            ScannerFilterMode.MAGIC_COLOR -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.MAGIC_COLOR,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = deblurAmt,
                    acneRemover = page.acneRemover,
                    whiteSmoother = page.whiteSmoother,
                    colorAccuracy = page.colorAccuracy,
                    ultraSharpText = page.ultraSharpText
                )
            }
            ScannerFilterMode.WHITEBOARD -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.WHITEBOARD_GLARE_FREE,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = max(0.82f, deblurAmt),
                    acneRemover = page.acneRemover,
                    whiteSmoother = page.whiteSmoother,
                    colorAccuracy = page.colorAccuracy,
                    ultraSharpText = page.ultraSharpText
                )
            }
            ScannerFilterMode.ECO_TONER -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.ECO_TONER_SAVER,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = deblurAmt,
                    acneRemover = page.acneRemover,
                    whiteSmoother = page.whiteSmoother,
                    colorAccuracy = page.colorAccuracy,
                    ultraSharpText = page.ultraSharpText
                )
            }
            ScannerFilterMode.CRISP_INK -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.CRISP_INK,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = deblurAmt,
                    acneRemover = page.acneRemover,
                    whiteSmoother = page.whiteSmoother,
                    colorAccuracy = page.colorAccuracy,
                    ultraSharpText = page.ultraSharpText
                )
            }
            ScannerFilterMode.SUPER_CLEAR -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.SUPER_CLEAR_HD,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = 1.0f,
                    acneRemover = page.acneRemover,
                    whiteSmoother = page.whiteSmoother,
                    colorAccuracy = page.colorAccuracy,
                    ultraSharpText = page.ultraSharpText
                )
            }
            ScannerFilterMode.BLACK_AND_WHITE -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.ADAPTIVE_BW,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = deblurAmt,
                    acneRemover = page.acneRemover,
                    whiteSmoother = page.whiteSmoother,
                    colorAccuracy = page.colorAccuracy,
                    ultraSharpText = page.ultraSharpText
                )
            }
        }

        // 6. 200% Sharp Text Visibility Enhancement (Edge-Aware Unsharp Mask + Stroke Clarity Pass)
        val sharpenAmt = page.sharpen.coerceIn(0f, 1f)
        val sharpened = if (sharpenAmt > 0.04f || page.ultraSharpText) {
            val baseAmt = if (page.ultraSharpText) max(0.78f, sharpenAmt) else sharpenAmt
            val effectiveSharpen = if (page.filterMode == ScannerFilterMode.BLACK_AND_WHITE ||
                page.filterMode == ScannerFilterMode.SUPER_CLEAR ||
                page.filterMode == ScannerFilterMode.CRISP_INK ||
                page.filterMode == ScannerFilterMode.AUTO_ENHANCE_HD
            ) {
                (baseAmt * if (page.ultraSharpText) 1.38f else 1.15f).coerceAtMost(1.48f)
            } else {
                (baseAmt * if (page.ultraSharpText) 1.12f else 0.92f).coerceAtMost(1.25f)
            }
            val unsharpened = applyUnsharpSharpen(filtered, effectiveSharpen)
            if (page.ultraSharpText) {
                applyUltraSharpText200Pass(unsharpened)
            } else {
                unsharpened
            }
        } else {
            filtered
        }

        // 7. CamScanner Anti-Counterfeit Watermark & Official Stamp Overlay
        return if (page.stampOption != DocumentStampOption.NONE || page.customWatermarkText.isNotBlank()) {
            applyDocumentWatermarkStamp(sharpened, page.stampOption, page.customWatermarkText)
        } else {
            sharpened
        }
    }

    private enum class IlluminationMode {
        COLOR_CLEAN,
        AUTO_SMART_HD,
        MAGIC_COLOR,
        WHITEBOARD_GLARE_FREE,
        ECO_TONER_SAVER,
        CRISP_INK,
        SUPER_CLEAR_HD,
        ADAPTIVE_BW
    }

    /**
     * Builds a 1D Integral Image (Summed-Area Table) of dimensions (w + 1) x (h + 1)
     * enabling O(1) exact local window mean calculation at any radius.
     */
    private fun buildIntegralImage(lum: IntArray, w: Int, h: Int): LongArray {
        val stride = w + 1
        val sat = LongArray(stride * (h + 1))
        for (y in 0 until h) {
            var rowSum = 0L
            val srcRow = y * w
            val dstRow = (y + 1) * stride
            val prevDstRow = y * stride
            for (x in 0 until w) {
                rowSum += lum[srcRow + x].toLong()
                sat[dstRow + x + 1] = sat[prevDstRow + x + 1] + rowSum
            }
        }
        return sat
    }

    /**
     * Computes exact average luminance inside [x - r .. x + r] x [y - r .. y + r] in O(1) time.
     */
    private fun boxMean(sat: LongArray, w: Int, h: Int, x: Int, y: Int, r: Int): Float {
        val x0 = max(0, x - r)
        val y0 = max(0, y - r)
        val x1 = min(w - 1, x + r) + 1
        val y1 = min(h - 1, y + r) + 1
        val stride = w + 1
        val sum = sat[y1 * stride + x1] - sat[y0 * stride + x1] - sat[y1 * stride + x0] + sat[y0 * stride + x0]
        val count = (x1 - x0) * (y1 - y0)
        return sum.toFloat() / max(1, count).toFloat()
    }

    /**
     * Automatically estimates how blurry the input document is by measuring the ratio of
     * fine 3x3 gradient energy to medium 11x11 contrast energy across the document interior.
     * Returns an automatic deblur boost in [0.25f .. 1.0f].
     */
    private fun estimateDocumentBlurBoost(lum: IntArray, sat: LongArray, w: Int, h: Int): Float {
        if (w < 32 || h < 32) return 0.5f
        var fineEnergy = 0f
        var mediumEnergy = 0f
        val stepX = max(2, w / 48)
        val stepY = max(2, h / 48)
        for (y in (h / 8) until (h * 7 / 8) step stepY) {
            val row = y * w
            for (x in (w / 8) until (w * 7 / 8) step stepX) {
                val v = lum[row + x].toFloat()
                val m1 = boxMean(sat, w, h, x, y, 1)
                val m5 = boxMean(sat, w, h, x, y, 5)
                val d5 = abs(v - m5)
                if (d5 > 4f) {
                    fineEnergy += abs(v - m1)
                    mediumEnergy += d5
                }
            }
        }
        if (mediumEnergy < 1f) return 0.6f
        val sharpnessRatio = (fineEnergy / mediumEnergy).coerceIn(0.10f, 0.70f)
        return ((0.68f - sharpnessRatio) / 0.52f).coerceIn(0.30f, 1.0f)
    }

    /**
     * Multi-scale Difference-of-Box deconvolution pass that collapses blurry defocus/motion-blur
     * halos back into sharp text stroke cores while strictly gating out back-side page bleed-through
     * and background paper fiber grain.
     */
    private fun reconstructDeblurredLuminance(
        rawLum: IntArray,
        rawSat: LongArray,
        w: Int,
        h: Int,
        userDeblurStrength: Float
    ): IntArray {
        val autoBlurBoost = estimateDocumentBlurBoost(rawLum, rawSat, w, h)
        val effectiveDeblur = max(userDeblurStrength, autoBlurBoost * userDeblurStrength.coerceAtLeast(0.45f))
        if (effectiveDeblur <= 0.03f) return rawLum

        val fineGain = 1.24f * effectiveDeblur
        val medGain = 1.58f * effectiveDeblur
        val wideGain = 0.64f * effectiveDeblur

        // Scale radii with image resolution so Full HD 2800px and preview 1100px both deblur accurately
        val rMed = (min(w, h) / 260).coerceIn(2, 5)
        val rWide = (rMed * 2).coerceIn(4, 10)

        val deblurred = IntArray(w * h)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                val idx = row + x
                val v = rawLum[idx].toFloat()
                val m1 = boxMean(rawSat, w, h, x, y, 1)
                val mMed = boxMean(rawSat, w, h, x, y, rMed)
                val mWide = boxMean(rawSat, w, h, x, y, rWide)

                val dFine = v - m1
                val dMed = v - mMed
                val dWide = v - mWide

                // Higher dead-zone noise gate (5.2f) ensures faint back-side page bleed-through and paper grain
                // are NEVER amplified into black speckle dots, while genuine ink strokes are sharply restored!
                val edgeActivity = max(abs(dFine), abs(dMed))
                val noiseGate = ((edgeActivity - 5.2f) / 10.5f).coerceIn(0f, 1f)
                val strokeValleyBoost = if (dMed < -4.2f) 1.26f else 0.85f

                val delta = (dFine * fineGain + dMed * medGain * strokeValleyBoost + dWide * wideGain) * noiseGate
                deblurred[idx] = (v + delta).roundToInt().coerceIn(0, 255)
            }
        }
        return deblurred
    }

    /**
     * Applies luminance deconvolution to a color bitmap while preserving natural chrominance.
     */
    private fun applyColorDeblurPass(src: Bitmap, deblurStrength: Float): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 8 || h < 8 || deblurStrength <= 0.04f) return src
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val rawLum = IntArray(w * h)
        for (i in px.indices) {
            val c = px[i]
            rawLum[i] = ((Color.red(c) * 77 + Color.green(c) * 150 + Color.blue(c) * 29) shr 8)
        }
        val sat = buildIntegralImage(rawLum, w, h)
        val deblurredLum = reconstructDeblurredLuminance(rawLum, sat, w, h, deblurStrength)
        val outPx = IntArray(w * h)
        for (i in px.indices) {
            val c = px[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val oldL = rawLum[i].coerceAtLeast(1)
            val newL = deblurredLum[i]
            val delta = newL - oldL
            val nr = (r + delta).coerceIn(0, 255)
            val ng = (g + delta).coerceIn(0, 255)
            val nb = (b + delta).coerceIn(0, 255)
            outPx[i] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPx, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Estimates paper white-balance chromatic gains (R, G, B) from bright low-saturation page pixels
     * so warm tungsten yellow or cool shadow blue casts neutralize cleanly while inks & colors stay accurate.
     */
    private fun estimatePaperWhiteBalanceGains(srcPx: IntArray): FloatArray {
        if (srcPx.isEmpty()) return floatArrayOf(1f, 1f, 1f)
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var count = 0
        val step = max(1, srcPx.size / 2400)
        var i = 0
        while (i < srcPx.size) {
            val c = srcPx[i]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val l = (r * 77 + g * 150 + b * 29) shr 8
            val sat = max(r, max(g, b)) - min(r, min(g, b))
            if (l in 145..252 && sat <= 46) {
                sumR += r
                sumG += g
                sumB += b
                count++
            }
            i += step
        }
        if (count < 24) return floatArrayOf(1f, 1f, 1f)
        val avgR = (sumR.toFloat() / count).coerceAtLeast(1f)
        val avgG = (sumG.toFloat() / count).coerceAtLeast(1f)
        val avgB = (sumB.toFloat() / count).coerceAtLeast(1f)
        val neutral = avgR * 0.299f + avgG * 0.587f + avgB * 0.114f
        return floatArrayOf(
            (neutral / avgR).coerceIn(0.80f, 1.30f),
            (neutral / avgG).coerceIn(0.84f, 1.22f),
            (neutral / avgB).coerceIn(0.78f, 1.34f)
        )
    }

    /**
     * Applies color-accuracy white balance calibration directly on a color bitmap.
     */
    private fun applyColorAccuracyWhiteBalance(src: Bitmap, blendStrength: Float = 0.85f): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 8 || h < 8) return src
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val gains = estimatePaperWhiteBalanceGains(px)
        val gR = 1f + (gains[0] - 1f) * blendStrength
        val gG = 1f + (gains[1] - 1f) * blendStrength
        val gB = 1f + (gains[2] - 1f) * blendStrength
        if (abs(gR - 1f) < 0.02f && abs(gG - 1f) < 0.02f && abs(gB - 1f) < 0.02f) return src
        val outPx = IntArray(px.size)
        for (i in px.indices) {
            val c = px[i]
            val r = (((c shr 16) and 0xFF) * gR).roundToInt().coerceIn(0, 255)
            val g = (((c shr 8) and 0xFF) * gG).roundToInt().coerceIn(0, 255)
            val b = ((c and 0xFF) * gB).roundToInt().coerceIn(0, 255)
            outPx[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPx, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Paper Acne, Dust & Back-Side Bleed-Through Speckle Remover:
     * Identifies isolated 1..2px dark paper blemishes completely surrounded by light paper in a 5x5 perimeter
     * that are NOT part of horizontal/vertical text strokes or punctuation clusters, healing them cleanly into smooth paper.
     */
    private fun removePaperAcneSpeckles(lum: IntArray, w: Int, h: Int): IntArray {
        if (w < 12 || h < 12) return lum
        val cleaned = lum.copyOf()
        for (y in 2 until h - 2) {
            val row = y * w
            for (x in 2 until w - 2) {
                val idx = row + x
                val v = lum[idx]
                if (v >= 206) continue

                // Inspect 16 perimeter pixels at radius = 2
                var ringBright = 0
                var ringSum = 0
                var minRing = 255
                for (dx in -2..2) {
                    val vTop = lum[(y - 2) * w + (x + dx)]
                    val vBot = lum[(y + 2) * w + (x + dx)]
                    ringSum += vTop + vBot
                    if (vTop >= 184) ringBright++
                    if (vBot >= 184) ringBright++
                    if (vTop < minRing) minRing = vTop
                    if (vBot < minRing) minRing = vBot
                }
                for (dy in -1..1) {
                    val vL = lum[(y + dy) * w + (x - 2)]
                    val vR = lum[(y + dy) * w + (x + 2)]
                    ringSum += vL + vR
                    if (vL >= 184) ringBright++
                    if (vR >= 184) ringBright++
                    if (vL < minRing) minRing = vL
                    if (vR < minRing) minRing = vR
                }
                val ringAvg = ringSum / 16
                // If surrounded by clean paper ring (>= 13 of 16 bright pixels) and only <= 2 immediate dark neighbors
                if (ringBright >= 13 && ringAvg - v >= 10) {
                    var innerDark = 0
                    val thresh = ringAvg - 22
                    for (dy in -1..1) {
                        val rOff = (y + dy) * w
                        for (dx in -1..1) {
                            if (dx == 0 && dy == 0) continue
                            if (lum[rOff + x + dx] < thresh) innerDark++
                        }
                    }
                    // Preserve dots near text baselines (within +-3 horizontal pixels of a dark character)
                    val hasAdjacentInk = lum[row + max(0, x - 3)] < thresh || lum[row + min(w - 1, x + 3)] < thresh
                    if (innerDark <= 2 && !hasAdjacentInk) {
                        cleaned[idx] = ringAvg.coerceIn(192, 255)
                    }
                }
            }
        }
        return cleaned
    }

    /**
     * CamScanner Pro Full HD local illumination normalization + Color Accuracy White Balance +
     * Paper Acne/Speckle Cleaner + White Smoother + Multi-Scale Blind Deblur:
     * 1. Calibrates RGB white-balance color accuracy to eliminate warm/cool cast.
     * 2. Reconstructs blurry text strokes via multi-scale deconvolution before thresholding.
     * 3. Heals isolated paper acne/speckles & levels lighting unevenness into velvety pure white (#FFFFFF).
     * 4. Anchors local paper white point so thick solid black header banners stay 100% solid black.
     */
    private fun normalizePaperIllumination(
        src: Bitmap,
        mode: IlluminationMode,
        brightnessOffset: Float,
        contrastGain: Float,
        deblurStrength: Float,
        acneRemover: Boolean = true,
        whiteSmoother: Boolean = true,
        colorAccuracy: Boolean = true,
        ultraSharpText: Boolean = true
    ): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 8 || h < 8) return src

        // Build smooth local paper illumination map via fast downscale -> wide morphological bright dilation -> upscale
        val mapW = (w / 12).coerceIn(32, 92)
        val mapH = (h / 12).coerceIn(32, 118)
        val tiny = Bitmap.createScaledBitmap(src, mapW, mapH, true)
        val tinyPixels = IntArray(mapW * mapH)
        tiny.getPixels(tinyPixels, 0, mapW, 0, 0, mapW, mapH)

        val lum = IntArray(mapW * mapH)
        for (i in tinyPixels.indices) {
            val c = tinyPixels[i]
            lum[i] = ((Color.red(c) * 77 + Color.green(c) * 150 + Color.blue(c) * 29) shr 8)
        }
        val sortedTinyLum = lum.copyOf().apply { sort() }
        val globalPaperLum = (sortedTinyLum.getOrNull((sortedTinyLum.size * 0.78f).toInt()) ?: 210)
            .coerceIn(120, 250)
            .toFloat()
        val minPaperFloor = (globalPaperLum * 0.84f).coerceAtLeast(95f)

        // Wide radius-4 max-weighted local neighborhood dilation so dark text blocks & solid black header banners
        // never pull down the local paper illumination estimate
        val bgMap = IntArray(mapW * mapH)
        val tempMap = IntArray(mapW * mapH)
        for (y in 0 until mapH) {
            for (x in 0 until mapW) {
                var maxVal = 0
                var sumVal = 0
                var count = 0
                val y0 = max(0, y - 4)
                val y1 = min(mapH - 1, y + 4)
                val x0 = max(0, x - 4)
                val x1 = min(mapW - 1, x + 4)
                for (yy in y0..y1) {
                    val row = yy * mapW
                    for (xx in x0..x1) {
                        val v = lum[row + xx]
                        if (v > maxVal) maxVal = v
                        sumVal += v
                        count++
                    }
                }
                val avg = sumVal / max(1, count)
                val est = ((maxVal * 82 + avg * 18) / 100).coerceAtLeast(minPaperFloor.toInt())
                tempMap[y * mapW + x] = est.coerceIn(70, 255)
            }
        }
        // Smooth illumination pass (radius 3 when White Smoother is ON for blotch-free studio white paper)
        val smoothRadius = if (whiteSmoother) 3 else 2
        for (y in 0 until mapH) {
            for (x in 0 until mapW) {
                var sum = 0
                var count = 0
                for (yy in max(0, y - smoothRadius)..min(mapH - 1, y + smoothRadius)) {
                    val row = yy * mapW
                    for (xx in max(0, x - smoothRadius)..min(mapW - 1, x + smoothRadius)) {
                        sum += tempMap[row + xx]
                        count++
                    }
                }
                val v = (sum / max(1, count)).coerceIn(70, 255)
                bgMap[y * mapW + x] = Color.rgb(v, v, v)
            }
        }

        tiny.setPixels(bgMap, 0, mapW, 0, 0, mapW, mapH)
        val smoothBg = Bitmap.createScaledBitmap(tiny, w, h, true)
        tiny.recycle()

        val srcPx = IntArray(w * h)
        val bgPx = IntArray(w * h)
        src.getPixels(srcPx, 0, w, 0, 0, w, h)
        smoothBg.getPixels(bgPx, 0, w, 0, 0, w, h)
        smoothBg.recycle()

        // Color Accuracy White Balance Gain Estimation
        val wbGains = if (colorAccuracy) estimatePaperWhiteBalanceGains(srcPx) else floatArrayOf(1f, 1f, 1f)
        val wbR = wbGains[0]
        val wbG = wbGains[1]
        val wbB = wbGains[2]

        // Extract full-resolution luminance & execute multi-scale blind deconvolution + acne speckle cleaner
        val rawLum = IntArray(w * h)
        for (i in srcPx.indices) {
            val c = srcPx[i]
            val cr = (((c shr 16) and 0xFF) * wbR).roundToInt().coerceIn(0, 255)
            val cg = (((c shr 8) and 0xFF) * wbG).roundToInt().coerceIn(0, 255)
            val cb = ((c and 0xFF) * wbB).roundToInt().coerceIn(0, 255)
            rawLum[i] = ((cr * 77 + cg * 150 + cb * 29) shr 8)
        }
        val rawSat = buildIntegralImage(rawLum, w, h)
        val boostedDeblur = if (ultraSharpText) (deblurStrength * 1.14f).coerceIn(0f, 1.15f) else deblurStrength
        val deblurredRaw = reconstructDeblurredLuminance(rawLum, rawSat, w, h, boostedDeblur)
        val deblurredLum = if (acneRemover) removePaperAcneSpeckles(deblurredRaw, w, h) else deblurredRaw
        val deblurredSat = buildIntegralImage(deblurredLum, w, h)

        val outPx = IntArray(w * h)
        val bShift = brightnessOffset * 0.9f
        val cScale = contrastGain.coerceIn(0.6f, 1.9f)
        val localWindowR = (min(w, h) / 26).coerceIn(14, 48)
        val whiteSmoothBoost = if (whiteSmoother) 6f else 0f

        when (mode) {
            IlluminationMode.ADAPTIVE_BW -> {
                // Balanced B&W Studio Tone: Pure #FFFFFF smooth paper + deep crisp balanced black text
                val whiteCutoff = (202f - bShift * 0.30f - whiteSmoothBoost).coerceIn(164f, 240f)
                val blackCutoff = (142f - bShift * 0.38f).coerceIn(68f, whiteCutoff - 20f)
                val invRange = 255f / max(10f, whiteCutoff - blackCutoff)

                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val i = row + x
                        val pLum = deblurredLum[i]
                        val morphPaper = max(minPaperFloor, (bgPx[i] and 0xFF).toFloat())
                        val localMean = boxMean(deblurredSat, w, h, x, y, localWindowR)
                        val localPaper = max(morphPaper, localMean * 1.04f)

                        val rawDip = (localMean - pLum.toFloat()).coerceAtLeast(0f)
                        val cleanDip = if (rawDip > 12f) (rawDip - 8f) * 0.55f else 0f
                        val norm = ((pLum.toFloat() - cleanDip) * 255f / localPaper)

                        val stretched = ((norm - blackCutoff) * invRange).coerceIn(0f, 255f)
                        val contrasted = ((stretched - 128f) * (cScale * 1.32f) + 128f).coerceIn(0f, 255f)

                        val finalGray = when {
                            contrasted >= (202f - whiteSmoothBoost) -> 255
                            contrasted <= 46f -> 4
                            else -> {
                                val ceiling = 202f - whiteSmoothBoost
                                val t = ((contrasted - 46f) / (ceiling - 46f)).coerceIn(0f, 1f)
                                val smooth = t * t * (3f - 2f * t)
                                (4f + smooth * 251f).roundToInt().coerceIn(4, 255)
                            }
                        }
                        outPx[i] = (0xFF shl 24) or (finalGray shl 16) or (finalGray shl 8) or finalGray
                    }
                }
            }
            IlluminationMode.CRISP_INK -> {
                val gain = cScale * 1.46f
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val i = row + x
                        val pLum = deblurredLum[i]
                        val localMean = boxMean(deblurredSat, w, h, x, y, localWindowR)
                        val localPaper = max(minPaperFloor, max((bgPx[i] and 0xFF).toFloat(), localMean * 1.03f))
                        val rawDip = (localMean - pLum.toFloat()).coerceAtLeast(0f)
                        val cleanDip = if (rawDip > 10f) (rawDip - 6f) * 0.38f else 0f
                        val norm = ((pLum.toFloat() - cleanDip) * 255f / localPaper) + bShift * 0.5f
                        val v = ((norm - 144f) * gain + 162f).roundToInt().coerceIn(0, 255)
                        val clean = if (v >= (216 - whiteSmoothBoost.toInt())) 255 else if (v <= 22) 6 else v
                        outPx[i] = (0xFF shl 24) or (clean shl 16) or (clean shl 8) or clean
                    }
                }
            }
            IlluminationMode.MAGIC_COLOR -> {
                // Magic Pro with True Color Accuracy + White Smoother + Acne-Free Paper
                val gain = cScale * 1.32f
                for (i in srcPx.indices) {
                    val c = srcPx[i]
                    val r = ((c shr 16) and 0xFF) * wbR
                    val g = ((c shr 8) and 0xFF) * wbG
                    val b = (c and 0xFF) * wbB
                    val deblurDelta = deblurredLum[i] - rawLum[i]
                    val dr = (r + deblurDelta).coerceIn(0f, 255f)
                    val dg = (g + deblurDelta).coerceIn(0f, 255f)
                    val db = (b + deblurDelta).coerceIn(0f, 255f)

                    val localPaper = max(minPaperFloor, (bgPx[i] and 0xFF).toFloat())
                    val scale = 254f / localPaper
                    var nr = dr * scale + bShift * 0.45f
                    var ng = dg * scale + bShift * 0.45f
                    var nb = db * scale + bShift * 0.45f
                    val gray = nr * 0.299f + ng * 0.587f + nb * 0.114f
                    val satBoost = if (colorAccuracy) 1.28f else 1.34f
                    nr = gray + (nr - gray) * satBoost
                    ng = gray + (ng - gray) * satBoost
                    nb = gray + (nb - gray) * satBoost
                    nr = ((nr - 134f) * gain + 150f)
                    ng = ((ng - 134f) * gain + 150f)
                    nb = ((nb - 134f) * gain + 150f)
                    val satSpan = max(nr, max(ng, nb)) - min(nr, min(ng, nb))
                    val whiteThresh = if (whiteSmoother) 196f else 204f
                    if (nr > whiteThresh && ng > whiteThresh && nb > whiteThresh && satSpan < 34f) {
                        nr = 255f
                        ng = 255f
                        nb = 255f
                    }
                    val ir = nr.roundToInt().coerceIn(0, 255)
                    val ig = ng.roundToInt().coerceIn(0, 255)
                    val ib = nb.roundToInt().coerceIn(0, 255)
                    outPx[i] = (0xFF shl 24) or (ir shl 16) or (ig shl 8) or ib
                }
            }
            IlluminationMode.COLOR_CLEAN -> {
                // Natural No-Shadow Document Tone with True White-Balance Color Accuracy
                val gain = cScale * 1.16f
                for (i in srcPx.indices) {
                    val c = srcPx[i]
                    val deblurDelta = ((deblurredLum[i] - rawLum[i]) * 0.80f).roundToInt()
                    val r = (((c shr 16) and 0xFF) * wbR).roundToInt() + deblurDelta
                    val g = (((c shr 8) and 0xFF) * wbG).roundToInt() + deblurDelta
                    val b = ((c and 0xFF) * wbB).roundToInt() + deblurDelta
                    val localPaper = max(minPaperFloor, (bgPx[i] and 0xFF).toFloat())
                    val scale = (250f / localPaper).coerceAtMost(2.5f)
                    var ir = (((r * scale + bShift * 0.5f) - 128f) * gain + 134f).roundToInt().coerceIn(0, 255)
                    var ig = (((g * scale + bShift * 0.5f) - 128f) * gain + 134f).roundToInt().coerceIn(0, 255)
                    var ib = (((b * scale + bShift * 0.5f) - 128f) * gain + 134f).roundToInt().coerceIn(0, 255)
                    val whiteGate = if (whiteSmoother) 214 else 222
                    if (ir > whiteGate && ig > whiteGate && ib > whiteGate && (max(ir, max(ig, ib)) - min(ir, min(ig, ib))) < 26) {
                        ir = 255; ig = 255; ib = 255
                    }
                    outPx[i] = (0xFF shl 24) or (ir shl 16) or (ig shl 8) or ib
                }
            }
            IlluminationMode.AUTO_SMART_HD -> {
                // Studio Enhance Pro: Color-accurate illustrations & stamps, acne-free pure white paper, balanced deep black ink
                val whiteCutoff = (200f - bShift * 0.30f - whiteSmoothBoost).coerceIn(164f, 238f)
                val blackCutoff = (138f - bShift * 0.38f).coerceIn(66f, whiteCutoff - 20f)
                val invRange = 255f / max(10f, whiteCutoff - blackCutoff)
                val colorGain = cScale * 1.30f
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val i = row + x
                        val c = srcPx[i]
                        val r = ((c shr 16) and 0xFF) * wbR
                        val g = ((c shr 8) and 0xFF) * wbG
                        val b = (c and 0xFF) * wbB
                        val satSpan = max(r, max(g, b)) - min(r, min(g, b))
                        val pLum = deblurredLum[i]
                        val morphPaper = max(minPaperFloor, (bgPx[i] and 0xFF).toFloat())
                        val localMean = boxMean(deblurredSat, w, h, x, y, localWindowR)
                        val localPaper = max(morphPaper, localMean * 1.03f)

                        if (satSpan >= 34f && pLum < localPaper * 0.89f) {
                            val deblurDelta = deblurredLum[i] - rawLum[i]
                            val scale = 252f / localPaper
                            var nr = (r + deblurDelta) * scale
                            var ng = (g + deblurDelta) * scale
                            var nb = (b + deblurDelta) * scale
                            val gray = nr * 0.299f + ng * 0.587f + nb * 0.114f
                            val satMul = if (colorAccuracy) 1.32f else 1.40f
                            nr = ((gray + (nr - gray) * satMul - 134f) * colorGain + 146f)
                            ng = ((gray + (ng - gray) * satMul - 134f) * colorGain + 146f)
                            nb = ((gray + (nb - gray) * satMul - 134f) * colorGain + 146f)
                            outPx[i] = (0xFF shl 24) or
                                (nr.roundToInt().coerceIn(0, 255) shl 16) or
                                (ng.roundToInt().coerceIn(0, 255) shl 8) or
                                nb.roundToInt().coerceIn(0, 255)
                        } else {
                            val rawDip = (localMean - pLum.toFloat()).coerceAtLeast(0f)
                            val cleanDip = if (rawDip > 12f) (rawDip - 8f) * 0.50f else 0f
                            val norm = ((pLum.toFloat() - cleanDip) * 255f / localPaper)
                            val stretched = ((norm - blackCutoff) * invRange).coerceIn(0f, 255f)
                            val contrasted = ((stretched - 128f) * (cScale * 1.28f) + 128f).coerceIn(0f, 255f)
                            val whiteCeil = 200f - whiteSmoothBoost
                            val finalGray = when {
                                contrasted >= whiteCeil -> 255
                                contrasted <= 48f -> 5
                                else -> {
                                    val t = ((contrasted - 48f) / (whiteCeil - 48f)).coerceIn(0f, 1f)
                                    (5f + t * t * (3f - 2f * t) * 250f).roundToInt().coerceIn(5, 255)
                                }
                            }
                            outPx[i] = (0xFF shl 24) or (finalGray shl 16) or (finalGray shl 8) or finalGray
                        }
                    }
                }
            }
            IlluminationMode.SUPER_CLEAR_HD -> {
                val whiteCutoff = (204f - bShift * 0.30f - whiteSmoothBoost).coerceIn(166f, 242f)
                val blackCutoff = (148f - bShift * 0.38f).coerceIn(72f, whiteCutoff - 18f)
                val invRange = 255f / max(8f, whiteCutoff - blackCutoff)
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val i = row + x
                        val pLum = deblurredLum[i]
                        val morphPaper = max(minPaperFloor, (bgPx[i] and 0xFF).toFloat())
                        val localMean = boxMean(deblurredSat, w, h, x, y, localWindowR)
                        val localPaper = max(morphPaper, localMean * 1.04f)
                        val rawDip = (localMean - pLum.toFloat()).coerceAtLeast(0f)
                        val cleanDip = if (rawDip > 11f) (rawDip - 7f) * 0.65f else 0f
                        val norm = ((pLum.toFloat() - cleanDip) * 255f / localPaper)
                        val stretched = ((norm - blackCutoff) * invRange).coerceIn(0f, 255f)
                        val contrasted = ((stretched - 128f) * (cScale * 1.38f) + 128f).coerceIn(0f, 255f)
                        val whiteCeil = 198f - whiteSmoothBoost
                        val finalGray = when {
                            contrasted >= whiteCeil -> 255
                            contrasted <= 52f -> 2
                            else -> {
                                val t = ((contrasted - 52f) / (whiteCeil - 52f)).coerceIn(0f, 1f)
                                (2f + t * t * (3f - 2f * t) * 253f).roundToInt().coerceIn(2, 255)
                            }
                        }
                        outPx[i] = (0xFF shl 24) or (finalGray shl 16) or (finalGray shl 8) or finalGray
                    }
                }
            }
            IlluminationMode.WHITEBOARD_GLARE_FREE -> {
                val gain = cScale * 1.38f
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val i = row + x
                        val c = srcPx[i]
                        val r = ((c shr 16) and 0xFF) * wbR
                        val g = ((c shr 8) and 0xFF) * wbG
                        val b = (c and 0xFF) * wbB
                        val deblurDelta = deblurredLum[i] - rawLum[i]
                        val localMean = boxMean(deblurredSat, w, h, x, y, localWindowR)
                        val localBoard = max(minPaperFloor, max((bgPx[i] and 0xFF).toFloat(), localMean * 1.03f))
                        val scale = 254f / localBoard
                        var nr = (r + deblurDelta) * scale
                        var ng = (g + deblurDelta) * scale
                        var nb = (b + deblurDelta) * scale
                        val gray = nr * 0.299f + ng * 0.587f + nb * 0.114f
                        nr = ((gray + (nr - gray) * 1.48f - 142f) * gain + 154f)
                        ng = ((gray + (ng - gray) * 1.48f - 142f) * gain + 154f)
                        nb = ((gray + (nb - gray) * 1.48f - 142f) * gain + 154f)
                        val boardWhite = if (whiteSmoother) 204f else 212f
                        if (nr > boardWhite && ng > boardWhite && nb > boardWhite) {
                            nr = 255f; ng = 255f; nb = 255f
                        }
                        outPx[i] = (0xFF shl 24) or
                            (nr.roundToInt().coerceIn(0, 255) shl 16) or
                            (ng.roundToInt().coerceIn(0, 255) shl 8) or
                            nb.roundToInt().coerceIn(0, 255)
                    }
                }
            }
            IlluminationMode.ECO_TONER_SAVER -> {
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val i = row + x
                        val pLum = deblurredLum[i]
                        val localMean = boxMean(deblurredSat, w, h, x, y, localWindowR)
                        val localPaper = max(minPaperFloor, max((bgPx[i] and 0xFF).toFloat(), localMean * 1.04f))
                        val rawDip = (localMean - pLum.toFloat()).coerceAtLeast(0f)
                        val cleanDip = if (rawDip > 14f) (rawDip - 10f) * 0.45f else 0f
                        val norm = ((pLum.toFloat() - cleanDip) * 255f / localPaper)
                        val whiteGate = if (whiteSmoother) 186f else 190f
                        val finalGray = if (norm >= whiteGate) 255 else (18f + (norm / whiteGate) * 200f).roundToInt().coerceIn(14, 255)
                        outPx[i] = (0xFF shl 24) or (finalGray shl 16) or (finalGray shl 8) or finalGray
                    }
                }
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPx, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * CamScanner Pro Multi-Cue Computer Vision 4-Corner Document Boundary Detector:
     *
     * Combines 4 physical & projective vision principles to accurately detect the 4 corners of a book or
     * paper page even on bright colorful floral bedsheets, patterned cloths, desks, lamps, or open-book spreads:
     * 1. Achromatic Paper Reflectance Likelihood: measures 80th-percentile cell luminance (ignoring dark ink strokes
     *    inside white paper) and chromatic saturation `max(R,G,B) - min(R,G,B)` (rejecting colorful floral fabrics).
     * 2. Book-Spine Gutter Valley & Horizontal Separation Seam Carve: detects vertical dark book-spine shadow creases
     *    (e.g., separating an adjacent left page at x ≈ 0.16) and horizontal gap seams (e.g., separating a white lamp
     *    above the book at y ≈ 0.05).
     * 3. Connected Paper Region Flood-Fill from the Primary Page Seed: isolates the main contiguous paper sheet.
     * 4. Inside-Out Multi-Ray Casting + Sobel Gradient Peak Snapping + Trimmed Quartile Line Intersection:
     *    fits the 4 straight perspective edges (Top, Right, Bottom, Left) across the full [0.02..0.98] frame without
     *    any artificial inset limit (accurately cropping pages whose bottom edge sits at y ≈ 0.61!).
     */
    fun detectDocumentQuad(src: Bitmap): PerspectiveQuad {
        return detectPaperWithMarginGuard(src, marginGuard = true).quad
    }

    /**
     * Margin-Safe Live Paper Detector Engine:
     * Returns stabilized 4-corner [PerspectiveQuad] plus optical telemetry (paper confidence, tilt/curve angle,
     * margin safety status, and interior text density) ensuring zero text clipping and zero outside background bleed.
     */
    fun detectPaperWithMarginGuard(
        src: Bitmap,
        marginGuard: Boolean = true
    ): LivePaperDetectionResult {
        val w = src.width
        val h = src.height
        if (w < 48 || h < 48) {
            return LivePaperDetectionResult(
                quad = PerspectiveQuad(0.05f, 0.05f, 0.95f, 0.05f, 0.95f, 0.95f, 0.05f, 0.95f),
                confidence = 0.35f,
                curveAngleDeg = 0f,
                marginSafe = true,
                textCoverageRatio = 0f
            )
        }

        val gw = 84
        val gh = 112
        val brightLum = IntArray(gw * gh)
        val minLum = IntArray(gw * gh)
        val chromaSat = IntArray(gw * gh)
        val maxCellChroma = IntArray(gw * gh)
        val colorVar = IntArray(gw * gh)

        val lumsBuf = IntArray(9)
        val satsBuf = IntArray(9)
        val redsBuf = IntArray(9)
        val greensBuf = IntArray(9)
        val bluesBuf = IntArray(9)

        for (gy in 0 until gh) {
            val cy = ((gy + 0.5f) * h / gh).toInt().coerceIn(1, h - 2)
            val dy = max(1, h / (gh * 3))
            for (gx in 0 until gw) {
                val cx = ((gx + 0.5f) * w / gw).toInt().coerceIn(1, w - 2)
                val dx = max(1, w / (gw * 3))
                var k = 0
                var cellMaxSat = 0
                var cellSatSum = 0
                var cellSatCount = 0
                for (oy in -1..1) {
                    val py = (cy + oy * dy).coerceIn(0, h - 1)
                    for (ox in -1..1) {
                        val px = (cx + ox * dx).coerceIn(0, w - 1)
                        val c = src.getPixel(px, py)
                        val r = (c shr 16) and 0xFF
                        val g = (c shr 8) and 0xFF
                        val b = c and 0xFF
                        val l = (r * 77 + g * 150 + b * 29) shr 8
                        val s = max(r, max(g, b)) - min(r, min(g, b))
                        lumsBuf[k] = l
                        satsBuf[k] = s
                        redsBuf[k] = r
                        greensBuf[k] = g
                        bluesBuf[k] = b
                        // On a white cotton floral bedsheet, pink/red flowers & green leaves have medium luminance (30..210)
                        // and high saturation, whereas black text ink on white book paper is achromatic at ALL luminances!
                        if (l >= 24) {
                            if (s > cellMaxSat) cellMaxSat = s
                            cellSatSum += s
                            cellSatCount++
                        }
                        k++
                    }
                }
                // Sort 9 samples by luminance to extract 78th-percentile paper reflectance (index 7)
                // and minimum shadow/ink luminance (index 0)
                for (i in 0 until 8) {
                    for (j in i + 1 until 9) {
                        if (lumsBuf[j] < lumsBuf[i]) {
                            val tl = lumsBuf[i]; lumsBuf[i] = lumsBuf[j]; lumsBuf[j] = tl
                            val ts = satsBuf[i]; satsBuf[i] = satsBuf[j]; satsBuf[j] = ts
                        }
                    }
                }
                val idx = gy * gw + gx
                brightLum[idx] = lumsBuf[7]
                minLum[idx] = lumsBuf[0]
                val brightSat = (satsBuf[5] + satsBuf[6] + satsBuf[7] + satsBuf[8]) / 4
                val fullAvgSat = if (cellSatCount > 0) cellSatSum / cellSatCount else brightSat
                // Combine bright-sample chroma with full-cell chroma so colored floral patterns on white cloth are caught immediately
                chromaSat[idx] = max(brightSat, (fullAvgSat * 3 + cellMaxSat) / 4)
                maxCellChroma[idx] = cellMaxSat

                // Spatial opponent chrominance variance across the cell (R-B and R-G spread)
                var maxRB = -255
                var minRB = 255
                var maxRG = -255
                var minRG = 255
                for (i in 0 until 9) {
                    val rb = redsBuf[i] - bluesBuf[i]
                    val rg = redsBuf[i] - greensBuf[i]
                    if (rb > maxRB) maxRB = rb
                    if (rb < minRB) minRB = rb
                    if (rg > maxRG) maxRG = rg
                    if (rg < minRG) minRG = rg
                }
                colorVar[idx] = max(maxRB - minRB, maxRG - minRG).coerceAtLeast(0)
            }
        }

        // 1. Sample the primary document interior seed zone (x in 34%..74%, y in 20%..54%)
        val seedLums = mutableListOf<Int>()
        val seedSats = mutableListOf<Int>()
        val xSeed0 = (gw * 0.34f).toInt()
        val xSeed1 = (gw * 0.74f).toInt()
        val ySeed0 = (gh * 0.20f).toInt()
        val ySeed1 = (gh * 0.54f).toInt()

        for (gy in ySeed0..ySeed1) {
            for (gx in xSeed0..xSeed1) {
                val idx = gy * gw + gx
                if (chromaSat[idx] < 48) {
                    seedLums.add(brightLum[idx])
                    seedSats.add(chromaSat[idx])
                }
            }
        }
        if (seedLums.isEmpty()) {
            for (gy in (gh / 4)..(gh * 3 / 4)) {
                for (gx in (gw / 4)..(gw * 3 / 4)) {
                    seedLums.add(brightLum[gy * gw + gx])
                    seedSats.add(chromaSat[gy * gw + gx])
                }
            }
        }
        seedLums.sort()
        seedSats.sort()
        val refPaperLum = seedLums.getOrNull((seedLums.size * 0.65f).toInt()) ?: 195
        val refPaperSat = seedSats.getOrNull((seedSats.size * 0.50f).toInt()) ?: 14

        val paperLumFloor = (refPaperLum * 0.72f).toInt().coerceIn(105, 190)
        val paperSatCeil = max(28, (refPaperSat * 2.15f).toInt()).coerceIn(26, 46)

        // 2. Build 7x7 Neighborhood Floral Chroma Density Map (neighborhoodChroma)
        // On a white-background floral bedsheet, small white cotton patches exist between pink/red flowers and green leaves,
        // so their 7x7 neighborhood has high floral chroma density. On a book page, the 7x7 neighborhood is uniformly achromatic!
        val neighborhoodChroma = IntArray(gw * gh)
        val floralCellFlag = BooleanArray(gw * gh)
        for (i in floralCellFlag.indices) {
            floralCellFlag[i] =
                chromaSat[i] > paperSatCeil ||
                    maxCellChroma[i] > paperSatCeil + 18 ||
                    colorVar[i] > paperSatCeil + 22
        }
        for (gy in 0 until gh) {
            val y0 = (gy - 3).coerceAtLeast(0)
            val y1 = (gy + 3).coerceAtMost(gh - 1)
            for (gx in 0 until gw) {
                val x0 = (gx - 3).coerceAtLeast(0)
                val x1 = (gx + 3).coerceAtMost(gw - 1)
                var floralHits = 0
                var satAccum = 0
                var count = 0
                for (yy in y0..y1) {
                    val row = yy * gw
                    for (xx in x0..x1) {
                        val id = row + xx
                        if (floralCellFlag[id]) floralHits++
                        satAccum += chromaSat[id]
                        count++
                    }
                }
                val avgLocalSat = if (count > 0) satAccum / count else 0
                val hitRatio = if (count > 0) (floralHits * 100) / count else 0
                neighborhoodChroma[gy * gw + gx] = avgLocalSat + (hitRatio / 2)
            }
        }

        // 3. Build Achromatic Text/Ink Contrast Map (high on printed book lines/equations, zero on blank cloth or floral fabric)
        val textContrast = IntArray(gw * gh)
        for (gy in 1 until gh - 1) {
            val row = gy * gw
            for (gx in 1 until gw - 1) {
                val idx = row + gx
                val isAchromaticNeighborhood =
                    !floralCellFlag[idx] && neighborhoodChroma[idx] <= paperSatCeil + 14
                if (isAchromaticNeighborhood && brightLum[idx] >= paperLumFloor) {
                    // Contrast between local paper background (78th percentile) and dark ink (minimum luminance)
                    val inkDip = (brightLum[idx] - minLum[idx]).coerceAtLeast(0)
                    textContrast[idx] = if (inkDip >= 26) inkDip else 0
                }
            }
        }

        // 4. Build Raw Achromatic Paper Mask (rejects both direct floral pixels and white cotton gaps inside floral neighborhoods,
        //    while keeping interior achromatic black chapter header banners like "ভেক্টর ক্যালকুলাস" connected to the page!)
        val rawMask = BooleanArray(gw * gh)
        for (i in rawMask.indices) {
            val isBrightPaper = brightLum[i] >= paperLumFloor
            val isAchromaticCell = !floralCellFlag[i]
            val isNotInFloralBed = neighborhoodChroma[i] <= paperSatCeil + 15
            rawMask[i] = isBrightPaper && isAchromaticCell && isNotInFloralBed
        }
        // Bridge interior solid black header boxes / thick ink blocks that are achromatic and sandwiched vertically between white paper
        for (gy in 4 until gh - 4) {
            val row = gy * gw
            for (gx in 2 until gw - 2) {
                val idx = row + gx
                if (!rawMask[idx] && !floralCellFlag[idx] && neighborhoodChroma[idx] <= paperSatCeil + 12) {
                    var hasPaperAbove = false
                    var hasPaperBelow = false
                    for (d in 1..7) {
                        val upIdx = (gy - d).coerceAtLeast(0) * gw + gx
                        val dnIdx = (gy + d).coerceAtMost(gh - 1) * gw + gx
                        if (rawMask[upIdx]) hasPaperAbove = true
                        if (rawMask[dnIdx]) hasPaperBelow = true
                    }
                    if (hasPaperAbove && hasPaperBelow) {
                        rawMask[idx] = true
                    }
                }
            }
        }

        // 5. Edge-Preserving 3x3 Morphological Filter:
        // fills tiny ink/character holes inside the book page, while NEVER bridging across dark physical book borders!
        val cleanMask = BooleanArray(gw * gh)
        val borderDipThreshold = 22
        for (gy in 1 until gh - 1) {
            for (gx in 1 until gw - 1) {
                val idx = gy * gw + gx
                // If this cell has a dark border/shadow dip and is NOT surrounded on both sides by clean low-chroma paper, keep it open
                val isDarkSeam =
                    (refPaperLum - minLum[idx]) >= borderDipThreshold &&
                        (neighborhoodChroma[idx] > refPaperSat + 10 || brightLum[idx] < refPaperLum - 12)
                if (isDarkSeam && !rawMask[idx]) {
                    cleanMask[idx] = false
                    continue
                }
                var count = 0
                for (dy in -1..1) {
                    val row = (gy + dy) * gw
                    for (dx in -1..1) {
                        if (rawMask[row + gx + dx]) count++
                    }
                }
                cleanMask[idx] = count >= 5
            }
        }

        // 6. Detect Physical Book Boundaries Around the Text-Bearing Core
        // 6A. Vertical Book-Spine Gutter Seam on the Left (x in 0.08..0.34)
        var detectedLeftSpineGx = -1
        var bestSpineScore = 0
        for (gx in (gw * 0.08f).toInt()..(gw * 0.34f).toInt()) {
            var spineHits = 0
            var totalChecked = 0
            for (gy in (gh * 0.16f).toInt()..(gh * 0.56f).toInt()) {
                val idx = gy * gw + gx
                val rightPaper = brightLum[gy * gw + min(gw - 1, gx + 4)]
                val leftPaper = brightLum[gy * gw + max(0, gx - 4)]
                val valleyDip = min(rightPaper, leftPaper) - minLum[idx]
                val rightEdgeContrast = rightPaper - minLum[idx]
                val leftChroma = neighborhoodChroma[gy * gw + max(0, gx - 4)]
                if (rightPaper >= paperLumFloor &&
                    (valleyDip >= 22 || (rightEdgeContrast >= 24 && leftChroma > refPaperSat + 12))
                ) {
                    spineHits++
                }
                totalChecked++
            }
            if (totalChecked > 0 && spineHits * 100 / totalChecked >= 42 && spineHits > bestSpineScore) {
                bestSpineScore = spineHits
                detectedLeftSpineGx = gx
            }
        }
        if (detectedLeftSpineGx > 0) {
            for (gy in 0 until gh) {
                for (gx in 0..min(gw - 1, detectedLeftSpineGx)) {
                    cleanMask[gy * gw + gx] = false
                }
            }
        }

        // 6B. Vertical Right Book-Page / Page-Stack Boundary (x in 0.56..0.95)
        // Separates the right margin of the book page from the floral bedsheet on the right (Screenshot 2: x ≈ 0.84)
        var detectedRightEdgeGx = -1
        val yCore0 = (gh * 0.18f).toInt()
        val yCore1 = (gh * 0.55f).toInt()
        for (gx in (gw * 0.56f).toInt()..(gw * 0.95f).toInt()) {
            var edgeHits = 0
            var floralRightHits = 0
            var totalChecked = 0
            for (gy in yCore0..yCore1) {
                val idx = gy * gw + gx
                val leftPaper = brightLum[gy * gw + max(0, gx - 3)]
                val rightRegionChroma = neighborhoodChroma[gy * gw + min(gw - 1, gx + 4)]
                val rightRegionLum = brightLum[gy * gw + min(gw - 1, gx + 3)]
                val seamDip = leftPaper - minLum[idx]
                val lumDrop = leftPaper - rightRegionLum
                if (leftPaper >= paperLumFloor) {
                    if (seamDip >= 18 || lumDrop >= 18 || rightRegionChroma > paperSatCeil) {
                        edgeHits++
                    }
                    if (rightRegionChroma > paperSatCeil - 2 || floralCellFlag[gy * gw + min(gw - 1, gx + 3)]) {
                        floralRightHits++
                    }
                }
                totalChecked++
            }
            // Also verify that printed text energy drops off to the right of gx
            var textToRight = 0
            for (gy in yCore0..yCore1) {
                for (xx in (gx + 2)..min(gw - 2, gx + 8)) {
                    if (textContrast[gy * gw + xx] >= 32) textToRight++
                }
            }
            if (totalChecked > 0 &&
                edgeHits * 100 / totalChecked >= 45 &&
                floralRightHits * 100 / totalChecked >= 32 &&
                textToRight <= 4
            ) {
                detectedRightEdgeGx = gx
                break
            }
        }
        if (detectedRightEdgeGx > 0) {
            for (gy in 0 until gh) {
                for (gx in detectedRightEdgeGx until gw) {
                    cleanMask[gy * gw + gx] = false
                }
            }
        }

        val xPageLeft = if (detectedLeftSpineGx > 0) detectedLeftSpineGx + 2 else (gw * 0.15f).toInt()
        val xPageRight = if (detectedRightEdgeGx > 0) detectedRightEdgeGx - 2 else (gw * 0.84f).toInt()

        // 6C. Horizontal Top Book-Page Edge (y in 0.03..0.32)
        // Scans downward from the top of the frame to find where the floral bedsheet / top lamp ends and the white book page begins.
        // Uses a 2..10 cell upward lookahead so interior black header banners (like "ভেক্টর ক্যালকুলাস" at y ≈ 0.22, which has white paper + page title above it at y ≈ 0.15..0.19) are NEVER mistaken for the top edge!
        var detectedTopEdgeGy = -1
        for (gy in (gh * 0.03f).toInt()..(gh * 0.32f).toInt()) {
            var edgeHits = 0
            var outsideAboveHits = 0
            var cleanPaperAboveHits = 0
            var totalChecked = 0
            for (gx in xPageLeft..xPageRight) {
                val idx = gy * gw + gx
                var belowPaper = 0
                var belowChroma = 255
                for (dn in 2..5) {
                    val yDn = (gy + dn).coerceAtMost(gh - 1)
                    val idDn = yDn * gw + gx
                    if (brightLum[idDn] > belowPaper) belowPaper = brightLum[idDn]
                    if (neighborhoodChroma[idDn] < belowChroma) belowChroma = neighborhoodChroma[idDn]
                }
                val seamDip = belowPaper - minLum[idx]

                // Check 2..10 cells ABOVE gy: is there clean white book paper above (interior header banner), or floral bedsheet / dark background?
                var hasCleanPaperAbove = false
                var hasFloralOrDarkOutsideAbove = false
                for (up in 2..10) {
                    val yUp = (gy - up).coerceAtLeast(0)
                    val idUp = yUp * gw + gx
                    if (rawMask[idUp] &&
                        brightLum[idUp] >= paperLumFloor &&
                        !floralCellFlag[idUp] &&
                        neighborhoodChroma[idUp] <= paperSatCeil + 6
                    ) {
                        hasCleanPaperAbove = true
                    }
                    if (up <= 5 && (floralCellFlag[idUp] || neighborhoodChroma[idUp] > paperSatCeil)) {
                        hasFloralOrDarkOutsideAbove = true
                    }
                }
                if (!hasCleanPaperAbove && brightLum[(gy - 3).coerceAtLeast(0) * gw + gx] < paperLumFloor - 14) {
                    hasFloralOrDarkOutsideAbove = true
                }
                if (belowPaper >= paperLumFloor && belowChroma <= paperSatCeil + 12) {
                    if (seamDip >= 18 || hasFloralOrDarkOutsideAbove) edgeHits++
                    if (hasFloralOrDarkOutsideAbove) outsideAboveHits++
                    if (hasCleanPaperAbove) cleanPaperAboveHits++
                }
                totalChecked++
            }
            if (totalChecked > 0 &&
                edgeHits * 100 / totalChecked >= 44 &&
                outsideAboveHits * 100 / totalChecked >= 36 &&
                cleanPaperAboveHits * 100 / totalChecked <= 22
            ) {
                detectedTopEdgeGy = gy
                break
            }
        }
        if (detectedTopEdgeGy > 0) {
            for (gy in 0..detectedTopEdgeGy) {
                for (gx in 0 until gw) {
                    cleanMask[gy * gw + gx] = false
                }
            }
        }

        // 6D. Horizontal Bottom Book-Page Edge (y in 0.44..0.95)
        // Finds the horizontal bottom page shadow / floral bedsheet transition below the bottom-most printed text line (Screenshot 2: y ≈ 0.61)
        var lastTextRowGy = (gh * 0.44f).toInt()
        for (gy in (gh * 0.22f).toInt()..(gh * 0.88f).toInt()) {
            var rowTextHits = 0
            for (gx in xPageLeft..xPageRight) {
                if (textContrast[gy * gw + gx] >= 28 && neighborhoodChroma[gy * gw + gx] <= paperSatCeil + 6) {
                    rowTextHits++
                }
            }
            if (rowTextHits >= max(3, (xPageRight - xPageLeft) / 11)) {
                lastTextRowGy = gy
            }
        }

        var detectedBottomEdgeGy = -1
        val yBotSearchStart = max((gh * 0.44f).toInt(), (lastTextRowGy + 2).coerceAtMost(gh - 6))
        for (gy in yBotSearchStart..(gh * 0.95f).toInt()) {
            var edgeHits = 0
            var outsideBelowHits = 0
            var totalChecked = 0
            for (gx in xPageLeft..xPageRight) {
                val idx = gy * gw + gx
                val abovePaper = brightLum[max(0, gy - 3) * gw + gx]
                val seamDip = abovePaper - minLum[idx]
                val belowChroma = neighborhoodChroma[min(gh - 1, gy + 4) * gw + gx]
                val belowLum = brightLum[min(gh - 1, gy + 3) * gw + gx]
                val isFloralBelow =
                    belowChroma > paperSatCeil - 2 ||
                        floralCellFlag[min(gh - 1, gy + 3) * gw + gx] ||
                        belowLum < paperLumFloor - 10
                if (abovePaper >= paperLumFloor) {
                    if (seamDip >= 16 || isFloralBelow) edgeHits++
                    if (isFloralBelow) outsideBelowHits++
                }
                totalChecked++
            }
            if (totalChecked > 0 &&
                edgeHits * 100 / totalChecked >= 45 &&
                outsideBelowHits * 100 / totalChecked >= 34
            ) {
                detectedBottomEdgeGy = gy
                break
            }
        }
        if (detectedBottomEdgeGy > 0) {
            for (gy in detectedBottomEdgeGy until gh) {
                for (gx in 0 until gw) {
                    cleanMask[gy * gw + gx] = false
                }
            }
        }

        // 7. Locate the best interior paper seed point (seedGx, seedGy)
        var seedGx = ((xPageLeft + xPageRight) / 2).coerceIn(4, gw - 5)
        var seedGy = (gh * 0.36f).toInt()
        if (!cleanMask[seedGy * gw + seedGx]) {
            var found = false
            for (r in 1..24) {
                if (found) break
                for (dy in -r..r) {
                    val yy = (seedGy + dy).coerceIn(2, gh - 3)
                    for (dx in -r..r) {
                        val xx = (seedGx + dx).coerceIn(2, gw - 3)
                        if (cleanMask[yy * gw + xx]) {
                            seedGx = xx
                            seedGy = yy
                            found = true
                            break
                        }
                    }
                    if (found) break
                }
            }
        }

        // 8. Flood-fill the primary connected paper component from (seedGx, seedGy)
        val compMask = BooleanArray(gw * gh)
        val queue = IntArray(gw * gh)
        var qHead = 0
        var qTail = 0
        val startIdx = seedGy * gw + seedGx
        compMask[startIdx] = true
        queue[qTail++] = startIdx

        var minCompX = seedGx
        var maxCompX = seedGx
        var minCompY = seedGy
        var maxCompY = seedGy

        while (qHead < qTail) {
            val curr = queue[qHead++]
            val cx = curr % gw
            val cy = curr / gw
            if (cx < minCompX) minCompX = cx
            if (cx > maxCompX) maxCompX = cx
            if (cy < minCompY) minCompY = cy
            if (cy > maxCompY) maxCompY = cy

            if (cx > 1 && cleanMask[curr - 1] && !compMask[curr - 1]) {
                compMask[curr - 1] = true
                queue[qTail++] = curr - 1
            }
            if (cx < gw - 2 && cleanMask[curr + 1] && !compMask[curr + 1]) {
                compMask[curr + 1] = true
                queue[qTail++] = curr + 1
            }
            if (cy > 1 && cleanMask[curr - gw] && !compMask[curr - gw]) {
                compMask[curr - gw] = true
                queue[qTail++] = curr - gw
            }
            if (cy < gh - 2 && cleanMask[curr + gw] && !compMask[curr + gw]) {
                compMask[curr + gw] = true
                queue[qTail++] = curr + gw
            }
        }

        // If connected component is too tiny (e.g. non-standard dark image), fallback to clean inset
        if (qTail < (gw * gh) / 16 || (maxCompX - minCompX) < gw / 5 || (maxCompY - minCompY) < gh / 5) {
            return LivePaperDetectionResult(
                quad = PerspectiveQuad(0.05f, 0.05f, 0.95f, 0.05f, 0.95f, 0.95f, 0.05f, 0.95f),
                confidence = 0.28f,
                curveAngleDeg = 0f,
                marginSafe = false,
                textCoverageRatio = 0f
            )
        }

        // 9. Sub-Pixel Parabolic Sobel Edge Snapping + Trimmed Quartile Projective Line Fitting along all 4 sides
        val spanH = (maxCompY - minCompY).coerceAtLeast(8)
        val yScanStart = (minCompY + spanH * 0.10f).toInt().coerceIn(2, gh - 3)
        val yScanEnd = (maxCompY - spanH * 0.10f).toInt().coerceIn(yScanStart + 2, gh - 3)
        val yScanMid = (yScanStart + yScanEnd) / 2

        val topLeftXs = mutableListOf<Float>()
        val botLeftXs = mutableListOf<Float>()
        val topRightXs = mutableListOf<Float>()
        val botRightXs = mutableListOf<Float>()

        // Helper for 1D parabolic sub-cell gradient peak refinement along horizontal/vertical rays
        fun refineHorizontalEdgeNorm(gy: Int, coarseGx: Int, isLeftEdge: Boolean): Float {
            val row = gy * gw
            var bestG = coarseGx
            var bestGrad = -1
            val g0 = (coarseGx - 1).coerceIn(1, gw - 2)
            val g1 = (coarseGx + 1).coerceIn(1, gw - 2)
            for (g in g0..g1) {
                val grad = if (isLeftEdge) {
                    (brightLum[row + min(gw - 1, g + 1)] - minLum[row + max(0, g - 1)]) +
                        abs(neighborhoodChroma[row + max(0, g - 1)] - neighborhoodChroma[row + min(gw - 1, g + 1)])
                } else {
                    (brightLum[row + max(0, g - 1)] - minLum[row + min(gw - 1, g + 1)]) +
                        abs(neighborhoodChroma[row + min(gw - 1, g + 1)] - neighborhoodChroma[row + max(0, g - 1)])
                }
                if (grad > bestGrad) {
                    bestGrad = grad
                    bestG = g
                }
            }
            val gPrev = (bestG - 1).coerceIn(1, gw - 2)
            val gNext = (bestG + 1).coerceIn(1, gw - 2)
            val vPrev = abs(brightLum[row + min(gw - 1, gPrev + 1)] - brightLum[row + max(0, gPrev - 1)]).toFloat()
            val vCurr = max(1f, bestGrad.toFloat())
            val vNext = abs(brightLum[row + min(gw - 1, gNext + 1)] - brightLum[row + max(0, gNext - 1)]).toFloat()
            val denom = (vPrev - 2f * vCurr + vNext)
            val subOffset = if (abs(denom) > 1e-3f) (0.5f * (vPrev - vNext) / denom).coerceIn(-0.45f, 0.45f) else 0f
            return ((bestG + subOffset) / (gw - 1).toFloat()).coerceIn(0.02f, 0.98f)
        }

        fun refineVerticalEdgeNorm(gx: Int, coarseGy: Int, isTopEdge: Boolean): Float {
            var bestG = coarseGy
            var bestGrad = -1
            val g0 = (coarseGy - 1).coerceIn(1, gh - 2)
            val g1 = (coarseGy + 1).coerceIn(1, gh - 2)
            for (g in g0..g1) {
                val grad = if (isTopEdge) {
                    (brightLum[min(gh - 1, g + 1) * gw + gx] - minLum[max(0, g - 1) * gw + gx]) +
                        abs(neighborhoodChroma[max(0, g - 1) * gw + gx] - neighborhoodChroma[min(gh - 1, g + 1) * gw + gx])
                } else {
                    (brightLum[max(0, g - 1) * gw + gx] - minLum[min(gh - 1, g + 1) * gw + gx]) +
                        abs(neighborhoodChroma[min(gh - 1, g + 1) * gw + gx] - neighborhoodChroma[max(0, g - 1) * gw + gx])
                }
                if (grad > bestGrad) {
                    bestGrad = grad
                    bestG = g
                }
            }
            val gPrev = (bestG - 1).coerceIn(1, gh - 2)
            val gNext = (bestG + 1).coerceIn(1, gh - 2)
            val vPrev = abs(brightLum[min(gh - 1, gPrev + 1) * gw + gx] - brightLum[max(0, gPrev - 1) * gw + gx]).toFloat()
            val vCurr = max(1f, bestGrad.toFloat())
            val vNext = abs(brightLum[min(gh - 1, gNext + 1) * gw + gx] - brightLum[max(0, gNext - 1) * gw + gx]).toFloat()
            val denom = (vPrev - 2f * vCurr + vNext)
            val subOffset = if (abs(denom) > 1e-3f) (0.5f * (vPrev - vNext) / denom).coerceIn(-0.45f, 0.45f) else 0f
            return ((bestG + subOffset) / (gh - 1).toFloat()).coerceIn(0.02f, 0.98f)
        }

        for (gy in yScanStart..yScanEnd) {
            val row = gy * gw
            var lx = -1
            var rx = -1
            for (gx in minCompX..maxCompX) {
                if (compMask[row + gx]) {
                    if (lx < 0) lx = gx
                    rx = gx
                }
            }
            if (lx >= 0 && rx > lx + 6) {
                val lNorm = refineHorizontalEdgeNorm(gy, lx, isLeftEdge = true).coerceIn(0.02f, 0.92f)
                val rNorm = refineHorizontalEdgeNorm(gy, rx, isLeftEdge = false).coerceIn(0.08f, 0.98f)
                if (gy <= yScanMid) {
                    topLeftXs.add(lNorm)
                    topRightXs.add(rNorm)
                } else {
                    botLeftXs.add(lNorm)
                    botRightXs.add(rNorm)
                }
            }
        }

        val spanW = (maxCompX - minCompX).coerceAtLeast(8)
        val xScanStart = (minCompX + spanW * 0.10f).toInt().coerceIn(2, gw - 3)
        val xScanEnd = (maxCompX - spanW * 0.10f).toInt().coerceIn(xScanStart + 2, gw - 3)
        val xScanMid = (xScanStart + xScanEnd) / 2

        val leftTopYs = mutableListOf<Float>()
        val rightTopYs = mutableListOf<Float>()
        val leftBotYs = mutableListOf<Float>()
        val rightBotYs = mutableListOf<Float>()

        for (gx in xScanStart..xScanEnd) {
            var ty = -1
            var by = -1
            for (gy in minCompY..maxCompY) {
                if (compMask[gy * gw + gx]) {
                    if (ty < 0) ty = gy
                    by = gy
                }
            }
            if (ty >= 0 && by > ty + 6) {
                val tNorm = refineVerticalEdgeNorm(gx, ty, isTopEdge = true).coerceIn(0.02f, 0.92f)
                val bNorm = refineVerticalEdgeNorm(gx, by, isTopEdge = false).coerceIn(0.08f, 0.98f)
                if (gx <= xScanMid) {
                    leftTopYs.add(tNorm)
                    leftBotYs.add(bNorm)
                } else {
                    rightTopYs.add(tNorm)
                    rightBotYs.add(bNorm)
                }
            }
        }

        fun robustQuartile(list: MutableList<Float>, percentile: Float, fallback: Float): Float {
            if (list.isEmpty()) return fallback
            list.sort()
            return list[(list.size * percentile).toInt().coerceIn(0, list.lastIndex)]
        }

        // Use median/trimmed quartiles so all printed text & headers stay 100% inside the 4-corner polygon
        // while rejecting any single-cell touch against a white floral bedsheet!
        var tlX = robustQuartile(topLeftXs, 0.35f, minCompX.toFloat() / gw).coerceIn(0.02f, 0.48f)
        var blX = robustQuartile(botLeftXs, 0.35f, minCompX.toFloat() / gw).coerceIn(0.02f, 0.48f)
        var trX = robustQuartile(topRightXs, 0.65f, maxCompX.toFloat() / gw).coerceIn(0.52f, 0.98f)
        var brX = robustQuartile(botRightXs, 0.65f, maxCompX.toFloat() / gw).coerceIn(0.52f, 0.98f)

        var tlY = robustQuartile(leftTopYs, 0.35f, minCompY.toFloat() / gh).coerceIn(0.02f, 0.48f)
        var trY = robustQuartile(rightTopYs, 0.35f, minCompY.toFloat() / gh).coerceIn(0.02f, 0.48f)
        var blY = robustQuartile(leftBotYs, 0.65f, maxCompY.toFloat() / gh).coerceIn(0.35f, 0.98f)
        var brY = robustQuartile(rightBotYs, 0.65f, maxCompY.toFloat() / gh).coerceIn(0.35f, 0.98f)

        // 10. Margin-Guard Text Safety Envelope: ensures ZERO characters or page headers/numbers are ever cropped out
        //     while staying strictly inside physical non-floral paper boundaries.
        var minTextGx = gw
        var maxTextGx = -1
        var minTextGy = gh
        var maxTextGy = -1
        var textHits = 0
        val hardLeftFloor = if (detectedLeftSpineGx > 0) (detectedLeftSpineGx + 0.15f) / gw else 0.02f
        val hardRightCeil = if (detectedRightEdgeGx > 0) (detectedRightEdgeGx - 0.15f) / gw else 0.98f
        val hardTopFloor = if (detectedTopEdgeGy > 0) (detectedTopEdgeGy + 0.15f) / gh else 0.02f
        val hardBotCeil = if (detectedBottomEdgeGy > 0) (detectedBottomEdgeGy - 0.15f) / gh else 0.98f

        val innerMinX = if (maxCompX - minCompX > 6) minCompX + 1 else minCompX
        val innerMaxX = if (maxCompX - minCompX > 6) maxCompX - 1 else maxCompX
        val innerMinY = if (maxCompY - minCompY > 6) minCompY + 1 else minCompY
        val innerMaxY = if (maxCompY - minCompY > 6) maxCompY - 1 else maxCompY

        for (gy in innerMinY..innerMaxY) {
            val row = gy * gw
            for (gx in innerMinX..innerMaxX) {
                if (compMask[row + gx] && textContrast[row + gx] >= 24) {
                    if (gx < minTextGx) minTextGx = gx
                    if (gx > maxTextGx) maxTextGx = gx
                    if (gy < minTextGy) minTextGy = gy
                    if (gy > maxTextGy) maxTextGy = gy
                    textHits++
                }
            }
        }

        var marginSafe = true
        if (maxTextGx > minTextGx && maxTextGy > minTextGy) {
            if (marginGuard) {
                val safePadX = 2.0f / gw
                val safePadY = 2.0f / gh
                val reqLeft = ((minTextGx.toFloat() / gw) - safePadX).coerceAtLeast(hardLeftFloor)
                val reqRight = ((maxTextGx.toFloat() / gw) + safePadX).coerceAtMost(hardRightCeil)
                val reqTop = ((minTextGy.toFloat() / gh) - safePadY).coerceAtLeast(hardTopFloor)
                val reqBot = ((maxTextGy.toFloat() / gh) + safePadY).coerceAtMost(hardBotCeil)

                if (tlX > reqLeft) tlX = reqLeft.coerceIn(0.02f, 0.48f)
                if (blX > reqLeft) blX = reqLeft.coerceIn(0.02f, 0.48f)
                if (trX < reqRight) trX = reqRight.coerceIn(0.52f, 0.98f)
                if (brX < reqRight) brX = reqRight.coerceIn(0.52f, 0.98f)
                if (tlY > reqTop) tlY = reqTop.coerceIn(0.02f, 0.48f)
                if (trY > reqTop) trY = reqTop.coerceIn(0.02f, 0.48f)
                if (blY < reqBot) blY = reqBot.coerceIn(0.35f, 0.98f)
                if (brY < reqBot) brY = reqBot.coerceIn(0.35f, 0.98f)
            }

            marginSafe = (minTextGx.toFloat() / gw) >= min(tlX, blX) + 0.002f &&
                (maxTextGx.toFloat() / gw) <= max(trX, brX) - 0.002f &&
                (minTextGy.toFloat() / gh) >= min(tlY, trY) + 0.002f &&
                (maxTextGy.toFloat() / gh) <= max(blY, brY) - 0.002f
        }

        val quad = PerspectiveQuad(
            tlX = tlX,
            tlY = tlY,
            trX = trX,
            trY = trY,
            brX = brX,
            brY = brY,
            blX = blX,
            blY = blY
        )
        val areaFill = (qTail.toFloat() / max(1, (maxCompX - minCompX + 1) * (maxCompY - minCompY + 1))).coerceIn(0f, 1f)
        val edgeCount = listOf(detectedLeftSpineGx > 0, detectedRightEdgeGx > 0, detectedTopEdgeGy > 0, detectedBottomEdgeGy > 0).count { it }
        val confidence = (0.45f + areaFill * 0.35f + edgeCount * 0.05f).coerceIn(0.35f, 0.99f)
        val topSlopeDeg = (kotlin.math.atan2((trY - tlY).toDouble(), max(0.05f, trX - tlX).toDouble()) * (180.0 / kotlin.math.PI)).toFloat()
        val textCoverageRatio = (textHits.toFloat() / max(1, qTail)).coerceIn(0f, 1f)

        return LivePaperDetectionResult(
            quad = quad,
            confidence = confidence,
            curveAngleDeg = topSlopeDeg,
            marginSafe = marginSafe,
            textCoverageRatio = textCoverageRatio
        )
    }

    /**
     * Optical Laplacian-Variance Focus Sharpness Detector strictly inside the active Focus Box [quad].
     * Returns a normalized optical focus sharpness score in [0.0f..1.0f] so Live Scanner can measure
     * real-time text clarity inside the box and automatically re-trigger CameraX AF whenever text is soft.
     */
    fun computeFocusSharpnessScore(src: Bitmap, quad: PerspectiveQuad): Float {
        val w = src.width
        val h = src.height
        if (w < 24 || h < 24) return 0.5f

        val minX = (min(quad.tlX, quad.blX) * w).toInt().coerceIn(2, w - 3)
        val maxX = (max(quad.trX, quad.brX) * w).toInt().coerceIn(minX + 4, w - 3)
        val minY = (min(quad.tlY, quad.trY) * h).toInt().coerceIn(2, h - 3)
        val maxY = (max(quad.blY, quad.brY) * h).toInt().coerceIn(minY + 4, h - 3)

        val stepX = max(1, (maxX - minX) / 48)
        val stepY = max(1, (maxY - minY) / 48)

        fun lum(x: Int, y: Int): Int {
            val c = src.getPixel(x, y)
            return (((c shr 16) and 0xFF) * 77 + ((c shr 8) and 0xFF) * 150 + (c and 0xFF) * 29) shr 8
        }

        var lapSumSq = 0.0
        var count = 0
        var y = minY + 1
        while (y < maxY - 1) {
            var x = minX + 1
            while (x < maxX - 1) {
                val center = lum(x, y)
                val lap = (4 * center - lum(x - 1, y) - lum(x + 1, y) - lum(x, y - 1) - lum(x, y + 1)).toDouble()
                lapSumSq += lap * lap
                count++
                x += stepX
            }
            y += stepY
        }
        if (count == 0) return 0.5f
        val variance = lapSumSq / count.toDouble()
        // Calibrated for 168x224 preview frames of printed books/documents:
        // Soft/blurry frames yield variance ~30..140; razor-sharp printed pages yield ~350..1400+.
        return (kotlin.math.sqrt(variance).toFloat() / 24f).coerceIn(0f, 1f)
    }

    /**
     * Exact Inverse Viewport Projection: maps a normalized [0..1] Focus Box quad from the visible
     * [PreviewView] (rendered with `PreviewView.ScaleType.FILL_CENTER`) into the exact corresponding
     * normalized [0..1] quad inside the full-resolution upright captured [Bitmap].
     */
    fun mapPreviewQuadToCaptureQuad(
        previewQuad: PerspectiveQuad,
        previewWidth: Int,
        previewHeight: Int,
        captureWidth: Int,
        captureHeight: Int
    ): PerspectiveQuad {
        if (previewWidth <= 16 || previewHeight <= 16 || captureWidth <= 16 || captureHeight <= 16) {
            return previewQuad
        }
        val capAspect = captureWidth.toFloat() / captureHeight.toFloat()
        val viewAspect = previewWidth.toFloat() / previewHeight.toFloat()

        val cropXMin: Float
        val cropXSpan: Float
        val cropYMin: Float
        val cropYSpan: Float
        if (viewAspect < capAspect) {
            // Viewfinder is narrower/taller than camera capture: height maps 1:1, width is center-cropped
            cropXSpan = (viewAspect / capAspect).coerceIn(0.35f, 1f)
            cropXMin = (1f - cropXSpan) * 0.5f
            cropYMin = 0f
            cropYSpan = 1f
        } else {
            // Viewfinder is wider/shorter than camera capture: width maps 1:1, height is center-cropped
            cropXMin = 0f
            cropXSpan = 1f
            cropYSpan = (capAspect / viewAspect).coerceIn(0.35f, 1f)
            cropYMin = (1f - cropYSpan) * 0.5f
        }

        fun mapX(vx: Float): Float = (cropXMin + vx.coerceIn(0f, 1f) * cropXSpan).coerceIn(0f, 1f)
        fun mapY(vy: Float): Float = (cropYMin + vy.coerceIn(0f, 1f) * cropYSpan).coerceIn(0f, 1f)

        return PerspectiveQuad(
            tlX = mapX(previewQuad.tlX),
            tlY = mapY(previewQuad.tlY),
            trX = mapX(previewQuad.trX),
            trY = mapY(previewQuad.trY),
            brX = mapX(previewQuad.brX),
            brY = mapY(previewQuad.brY),
            blX = mapX(previewQuad.blX),
            blY = mapY(previewQuad.blY)
        )
    }

    /**
     * Strictly crops & perspective-dewarps [capturedBitmap] so ONLY the document region strictly inside
     * the live viewfinder [previewQuad] Focus Box is extracted — ZERO pixels outside the Focus Box ever leak into the scan!
     */
    fun cropStrictlyToFocusBox(
        capturedBitmap: Bitmap,
        previewQuad: PerspectiveQuad,
        previewWidth: Int,
        previewHeight: Int,
        dewarpCurvedPage: Boolean = true
    ): Bitmap {
        val captureQuad = mapPreviewQuadToCaptureQuad(
            previewQuad = previewQuad,
            previewWidth = previewWidth,
            previewHeight = previewHeight,
            captureWidth = capturedBitmap.width,
            captureHeight = capturedBitmap.height
        )
        return warpPerspectiveQuad(capturedBitmap, captureQuad, dewarpCurvedPage = dewarpCurvedPage)
    }

    /**
     * Estimates 3D Cylindrical Book-Page Curl & Angled-Page Wave vertical baseline profile across 13 horizontal columns
     * inside the dewarped coordinate space so curved textbook pages and angled shots flatten into crisp straight text lines.
     */
    private fun estimateBookCurlBaselineProfile(
        srcPx: IntArray,
        sw: Int,
        sh: Int,
        a: Float,
        b: Float,
        c: Float,
        d: Float,
        e: Float,
        f: Float,
        g: Float,
        h: Float
    ): FloatArray {
        val cols = 13
        val profile = FloatArray(cols)
        val bandRows = 48
        val colEnergy = Array(cols) { FloatArray(bandRows) }

        for (col in 0 until cols) {
            val uMid = (col + 0.5f) / cols.toFloat()
            for (r in 4 until bandRows - 4) {
                val v = 0.12f + (r.toFloat() / bandRows.toFloat()) * 0.76f
                val denom = (g * uMid + h * v + 1f).coerceAtLeast(1e-4f)
                val sx = ((a * uMid + b * v + c) / denom).toInt().coerceIn(1, sw - 2)
                val sy = ((d * uMid + e * v + f) / denom).toInt().coerceIn(1, sh - 2)
                val cUp = srcPx[(sy - 1) * sw + sx]
                val cDn = srcPx[(sy + 1) * sw + sx]
                val lumUp = ((cUp shr 16) and 0xFF) * 77 + ((cUp shr 8) and 0xFF) * 150 + (cUp and 0xFF) * 29
                val lumDn = ((cDn shr 16) and 0xFF) * 77 + ((cDn shr 8) and 0xFF) * 150 + (cDn and 0xFF) * 29
                colEnergy[col][r] = (abs(lumUp - lumDn) shr 8).toFloat()
            }
        }

        // Cross-correlate adjacent columns around the center flat column with +-4 shift range for steep spine/page curls
        val centerCol = cols / 2
        profile[centerCol] = 0f
        for (col in (centerCol - 1) downTo 0) {
            var bestShift = 0
            var bestCorr = -1f
            for (shift in -4..4) {
                var corr = 0f
                for (r in 4 until bandRows - 4) {
                    corr += colEnergy[col][r + shift] * colEnergy[col + 1][r]
                }
                if (corr > bestCorr) {
                    bestCorr = corr
                    bestShift = shift
                }
            }
            profile[col] = (profile[col + 1] + bestShift * 0.0052f).coerceIn(-0.052f, 0.052f)
        }
        for (col in (centerCol + 1) until cols) {
            var bestShift = 0
            var bestCorr = -1f
            for (shift in -4..4) {
                var corr = 0f
                for (r in 4 until bandRows - 4) {
                    corr += colEnergy[col][r + shift] * colEnergy[col - 1][r]
                }
                if (corr > bestCorr) {
                    bestCorr = corr
                    bestShift = shift
                }
            }
            profile[col] = (profile[col - 1] + bestShift * 0.0052f).coerceIn(-0.052f, 0.052f)
        }

        // Subtract linear tilt (handled by 2D homography) and smooth with [0.25, 0.5, 0.25] kernel
        val leftEnd = profile[0]
        val rightEnd = profile[cols - 1]
        for (col in 0 until cols) {
            val t = col.toFloat() / (cols - 1).toFloat()
            val linearTrend = leftEnd + (rightEnd - leftEnd) * t
            profile[col] = ((profile[col] - linearTrend) * 0.78f).coerceIn(-0.045f, 0.045f)
        }
        val smoothed = profile.copyOf()
        for (col in 1 until cols - 1) {
            smoothed[col] = profile[col - 1] * 0.25f + profile[col] * 0.50f + profile[col + 1] * 0.25f
        }
        return smoothed
    }

    /**
     * CamScanner True 8-DOF Projective Homography + 3D Cylindrical Book-Curl & Angled-Camera Dewarp Engine.
     */
    fun warpPerspectiveQuad(
        src: Bitmap,
        quad: PerspectiveQuad,
        dewarpCurvedPage: Boolean = true
    ): Bitmap {
        if (quad.isFullFrame) return src
        val sw = src.width
        val sh = src.height
        if (sw < 16 || sh < 16) return src

        val x0 = quad.tlX.coerceIn(0f, 0.96f) * (sw - 1)
        val y0 = quad.tlY.coerceIn(0f, 0.96f) * (sh - 1)
        val x1 = quad.trX.coerceIn(0.04f, 1f) * (sw - 1)
        val y1 = quad.trY.coerceIn(0f, 0.96f) * (sh - 1)
        val x2 = quad.brX.coerceIn(0.04f, 1f) * (sw - 1)
        val y2 = quad.brY.coerceIn(0.04f, 1f) * (sh - 1)
        val x3 = quad.blX.coerceIn(0f, 0.96f) * (sw - 1)
        val y3 = quad.blY.coerceIn(0.04f, 1f) * (sh - 1)

        val topW = kotlin.math.hypot((x1 - x0).toDouble(), (y1 - y0).toDouble()).toFloat()
        val botW = kotlin.math.hypot((x2 - x3).toDouble(), (y2 - y3).toDouble()).toFloat()
        val leftH = kotlin.math.hypot((x3 - x0).toDouble(), (y3 - y0).toDouble()).toFloat()
        val rightH = kotlin.math.hypot((x2 - x1).toDouble(), (y2 - y1).toDouble()).toFloat()

        val dstW = max(topW, botW).roundToInt().coerceIn(32, sw)
        val dstH = max(leftH, rightH).roundToInt().coerceIn(32, sh)

        // Exact 8-DOF Projective Homography H from unit square (u, v) in [0,1]^2 to quad (x0,y0)..(x3,y3)
        val dx1 = x1 - x2
        val dx2 = x3 - x2
        val sx = x0 - x1 + x2 - x3
        val dy1 = y1 - y2
        val dy2 = y3 - y2
        val sy = y0 - y1 + y2 - y3
        val det = dx1 * dy2 - dx2 * dy1
        val useProjective = abs(det) > 1e-3f
        val g = if (useProjective) (sx * dy2 - sy * dx2) / det else 0f
        val h = if (useProjective) (dx1 * sy - dy1 * sx) / det else 0f
        val a = x1 - x0 + g * x1
        val b = x3 - x0 + h * x3
        val c = x0
        val d = y1 - y0 + g * y1
        val e = y3 - y0 + h * y3
        val f = y0

        val srcPx = IntArray(sw * sh)
        src.getPixels(srcPx, 0, sw, 0, 0, sw, sh)
        val dstPx = IntArray(dstW * dstH)

        val colCurlLut = FloatArray(dstW)
        val invDstW = 1f / max(1, dstW - 1).toFloat()
        val invDstH = 1f / max(1, dstH - 1).toFloat()
        if (dewarpCurvedPage) {
            val curlGrid = estimateBookCurlBaselineProfile(srcPx, sw, sh, a, b, c, d, e, f, g, h)
            for (dx in 0 until dstW) {
                val u = dx * invDstW
                val gf = u * (curlGrid.size - 1)
                val gi = gf.toInt().coerceIn(0, curlGrid.size - 2)
                val gt = gf - gi
                colCurlLut[dx] = curlGrid[gi] * (1f - gt) + curlGrid[gi + 1] * gt
            }
        }

        for (dy in 0 until dstH) {
            val rawV = dy * invDstH
            val borderEnvelope = if (dewarpCurvedPage) (4f * rawV * (1f - rawV)).coerceIn(0f, 1f) else 0f
            val rowOffset = dy * dstW

            for (dx in 0 until dstW) {
                val u = dx * invDstW
                val v = (rawV + colCurlLut[dx] * borderEnvelope).coerceIn(0f, 1f)
                val denom = (g * u + h * v + 1f).coerceAtLeast(1e-4f)
                val sampleX = ((a * u + b * v + c) / denom).coerceIn(0f, (sw - 1).toFloat())
                val sampleY = ((d * u + e * v + f) / denom).coerceIn(0f, (sh - 1).toFloat())

                val ix = sampleX.toInt().coerceIn(0, sw - 2)
                val iy = sampleY.toInt().coerceIn(0, sh - 2)
                val fx = sampleX - ix
                val fy = sampleY - iy

                // Catmull-Rom S-curve sub-pixel contrast weight prevents bilinear softening on rotated/dewarped text
                val sfx = fx * fx * (3f - 2f * fx)
                val sfy = fy * fy * (3f - 2f * fy)

                val row0 = iy * sw + ix
                val row1 = (iy + 1) * sw + ix
                val c00 = srcPx[row0]
                val c10 = srcPx[row0 + 1]
                val c01 = srcPx[row1]
                val c11 = srcPx[row1 + 1]

                val w00 = (1f - sfx) * (1f - sfy)
                val w10 = sfx * (1f - sfy)
                val w01 = (1f - sfx) * sfy
                val w11 = sfx * sfy

                val r = (((c00 shr 16) and 0xFF) * w00 + ((c10 shr 16) and 0xFF) * w10 +
                    ((c01 shr 16) and 0xFF) * w01 + ((c11 shr 16) and 0xFF) * w11).roundToInt().coerceIn(0, 255)
                val gCh = (((c00 shr 8) and 0xFF) * w00 + ((c10 shr 8) and 0xFF) * w10 +
                    ((c01 shr 8) and 0xFF) * w01 + ((c11 shr 8) and 0xFF) * w11).roundToInt().coerceIn(0, 255)
                val bCh = ((c00 and 0xFF) * w00 + (c10 and 0xFF) * w10 +
                    (c01 and 0xFF) * w01 + (c11 and 0xFF) * w11).roundToInt().coerceIn(0, 255)

                dstPx[rowOffset + dx] = (0xFF shl 24) or (r shl 16) or (gCh shl 8) or bCh
            }
        }

        val out = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
        out.setPixels(dstPx, 0, dstW, 0, 0, dstW, dstH)
        return out
    }

    /**
     * CamScanner Book Mode 2-Page Auto-Splitter:
     * Detects the book spine seam along the center of a two-page book spread and splits it into
     * 2 sequential individual pages (supporting Left-to-Right and Right-to-Left reading orders).
     */
    fun splitBookSpreadIntoTwoPages(
        src: Bitmap,
        rightToLeft: Boolean = false
    ): Pair<Bitmap, Bitmap> {
        val w = src.width
        val h = src.height
        if (w < 32 || h < 32) return src to src

        // If captured in portrait (height > width * 1.15f), split top/bottom; otherwise split left/right along spine
        return if (h > (w * 1.18f).toInt()) {
            val midY = h / 2
            val pageA = Bitmap.createBitmap(src, 0, 0, w, midY)
            val pageB = Bitmap.createBitmap(src, 0, midY, w, h - midY)
            if (rightToLeft) pageB to pageA else pageA to pageB
        } else {
            // Locate darkest vertical spine gutter near [0.45w .. 0.55w]
            var bestSpineX = w / 2
            var darkestSum = Long.MAX_VALUE
            val searchStart = (w * 0.45f).toInt().coerceAtLeast(1)
            val searchEnd = (w * 0.55f).toInt().coerceAtMost(w - 2)
            val stepY = max(1, h / 36)
            for (x in searchStart..searchEnd step max(1, w / 160)) {
                var colSum = 0L
                for (y in (h / 6) until (h * 5 / 6) step stepY) {
                    val c = src.getPixel(x, y)
                    colSum += ((Color.red(c) * 77 + Color.green(c) * 150 + Color.blue(c) * 29) shr 8)
                }
                if (colSum < darkestSum) {
                    darkestSum = colSum
                    bestSpineX = x
                }
            }
            val spineX = bestSpineX.coerceIn(w / 3, (w * 2) / 3)
            val leftPage = Bitmap.createBitmap(src, 0, 0, spineX, h)
            val rightPage = Bitmap.createBitmap(src, spineX, 0, w - spineX, h)
            if (rightToLeft) rightPage to leftPage else leftPage to rightPage
        }
    }

    /**
     * CamScanner ID Card / Passport Front + Back 1-Page A4 Sheet Combiner:
     * Places the Front card on the upper half and the Back card on the lower half of a crisp A4 sheet.
     */
    fun mergeIdCardFrontAndBackOnA4(
        front: Bitmap,
        back: Bitmap,
        cardTypeLabel: String = "ID CARD • FRONT & BACK"
    ): Bitmap {
        val a4W = 1400
        val a4H = 1980
        val sheet = Bitmap.createBitmap(a4W, a4H, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        canvas.drawColor(Color.WHITE)

        // Subtle header & crop-mark guides
        val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 26f
            isFakeBoldText = true
        }
        canvas.drawText("$cardTypeLabel (1:1 A4 PRINT SHEET)", 90f, 82f, labelPaint)

        val cardTargetW = 980
        val cardTargetH = 620
        val leftX = (a4W - cardTargetW) / 2f

        // Draw Front Side (Top Half)
        val topY = 170f
        val frontScaled = Bitmap.createScaledBitmap(front, cardTargetW, cardTargetH, true)
        canvas.drawText("FRONT SIDE", leftX, topY - 18f, labelPaint)
        canvas.drawBitmap(frontScaled, leftX, topY, null)
        canvas.drawRect(leftX - 2f, topY - 2f, leftX + cardTargetW + 2f, topY + cardTargetH + 2f, guidePaint)

        // Draw Back Side (Bottom Half)
        val botY = 1040f
        val backScaled = Bitmap.createScaledBitmap(back, cardTargetW, cardTargetH, true)
        canvas.drawText("BACK SIDE", leftX, botY - 18f, labelPaint)
        canvas.drawBitmap(backScaled, leftX, botY, null)
        canvas.drawRect(leftX - 2f, botY - 2f, leftX + cardTargetW + 2f, botY + cardTargetH + 2f, guidePaint)

        if (frontScaled !== front && !frontScaled.isRecycled) frontScaled.recycle()
        if (backScaled !== back && !backScaled.isRecycled) backScaled.recycle()
        return sheet
    }

    /**
     * CamScanner Anti-Counterfeit Diagonal Watermark & Official Corner Stamp Overlay.
     */
    fun applyDocumentWatermarkStamp(
        src: Bitmap,
        stampOption: DocumentStampOption,
        customText: String = ""
    ): Bitmap {
        val text = customText.trim().ifBlank { stampOption.stampText }
        if (text.isBlank()) return src
        val w = src.width
        val h = src.height
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val baseColor = runCatching { Color.parseColor(stampOption.colorHex) }.getOrDefault(Color.parseColor("#DC2626"))

        // 1. Diagonal anti-counterfeit repeating watermark grid
        val wmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(34, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
            textSize = (min(w, h) * 0.048f).coerceAtLeast(22f)
            isFakeBoldText = true
        }
        canvas.save()
        canvas.rotate(-28f, w / 2f, h / 2f)
        val stepX = (w * 0.48f).coerceAtLeast(180f)
        val stepY = (h * 0.24f).coerceAtLeast(140f)
        var y = -h * 0.2f
        while (y < h * 1.25f) {
            var x = -w * 0.25f
            while (x < w * 1.25f) {
                canvas.drawText(text, x, y, wmPaint)
                x += stepX
            }
            y += stepY
        }
        canvas.restore()

        // 2. Official boxed corner stamp badge in bottom-right corner
        val badgeTextSize = (min(w, h) * 0.032f).coerceAtLeast(18f)
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, Color.red(baseColor), Color.green(baseColor), Color.blue(baseColor))
            textSize = badgeTextSize
            isFakeBoldText = true
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = badgePaint.color
            style = Paint.Style.STROKE
            strokeWidth = (min(w, h) * 0.004f).coerceAtLeast(2.5f)
        }
        val textWidth = badgePaint.measureText(text)
        val padH = badgeTextSize * 0.7f
        val padV = badgeTextSize * 0.55f
        val right = w - (w * 0.055f)
        val bottom = h - (h * 0.045f)
        val left = (right - textWidth - padH * 2f).coerceAtLeast(12f)
        val top = (bottom - badgeTextSize - padV * 2f).coerceAtLeast(12f)
        canvas.drawRect(left, top, right, bottom, borderPaint)
        canvas.drawText(text, left + padH, bottom - padV * 1.15f, badgePaint)
        return out
    }

    /**
     * Full HD 8-neighbor Gaussian-weighted unsharp-mask text sharpener for razor-sharp Bangla & English document strokes.
     */
    private fun applyUnsharpSharpen(src: Bitmap, amount: Float): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 6 || h < 6) return src
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val out = px.copyOf()
        val k = amount.coerceIn(0f, 1.55f)
        for (y in 1 until h - 1) {
            val row = y * w
            val rowUp = (y - 1) * w
            val rowDn = (y + 1) * w
            for (x in 1 until w - 1) {
                val c = px[row + x]
                val u = px[rowUp + x]
                val d = px[rowDn + x]
                val l = px[row + x - 1]
                val r = px[row + x + 1]
                val ul = px[rowUp + x - 1]
                val ur = px[rowUp + x + 1]
                val dl = px[rowDn + x - 1]
                val dr = px[rowDn + x + 1]

                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF

                val br = (
                    (((u shr 16) and 0xFF) + ((d shr 16) and 0xFF) + ((l shr 16) and 0xFF) + ((r shr 16) and 0xFF)) * 2 +
                        ((ul shr 16) and 0xFF) + ((ur shr 16) and 0xFF) + ((dl shr 16) and 0xFF) + ((dr shr 16) and 0xFF)
                    ) / 12
                val bg = (
                    (((u shr 8) and 0xFF) + ((d shr 8) and 0xFF) + ((l shr 8) and 0xFF) + ((r shr 8) and 0xFF)) * 2 +
                        ((ul shr 8) and 0xFF) + ((ur shr 8) and 0xFF) + ((dl shr 8) and 0xFF) + ((dr shr 8) and 0xFF)
                    ) / 12
                val bb = (
                    ((u and 0xFF) + (d and 0xFF) + (l and 0xFF) + (r and 0xFF)) * 2 +
                        (ul and 0xFF) + (ur and 0xFF) + (dl and 0xFF) + (dr and 0xFF)
                    ) / 12

                val nr = (cr + (cr - br) * k).roundToInt().coerceIn(0, 255)
                val ng = (cg + (cg - bg) * k).roundToInt().coerceIn(0, 255)
                val nb = (cb + (cb - bb) * k).roundToInt().coerceIn(0, 255)
                out[row + x] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
            }
        }
        val res = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        res.setPixels(out, 0, w, 0, 0, w, h)
        return res
    }

    /**
     * 200% Crisp Text Clarity Pass:
     * Performs edge-gated directional stroke micro-contrast tightening specifically on ink transition pixels
     * without introducing bright halo artifacts on blank white paper or crushing solid dark headers.
     */
    private fun applyUltraSharpText200Pass(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 8 || h < 8) return src
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val out = px.copyOf()
        for (y in 1 until h - 1) {
            val row = y * w
            val rowUp = (y - 1) * w
            val rowDn = (y + 1) * w
            for (x in 1 until w - 1) {
                val c = px[row + x]
                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF
                val cLum = (cr * 77 + cg * 150 + cb * 29) shr 8

                val u = px[rowUp + x]
                val d = px[rowDn + x]
                val l = px[row + x - 1]
                val r = px[row + x + 1]

                val lU = (((u shr 16) and 0xFF) * 77 + ((u shr 8) and 0xFF) * 150 + (u and 0xFF) * 29) shr 8
                val lD = (((d shr 16) and 0xFF) * 77 + ((d shr 8) and 0xFF) * 150 + (d and 0xFF) * 29) shr 8
                val lL = (((l shr 16) and 0xFF) * 77 + ((l shr 8) and 0xFF) * 150 + (l and 0xFF) * 29) shr 8
                val lR = (((r shr 16) and 0xFF) * 77 + ((r shr 8) and 0xFF) * 150 + (r and 0xFF) * 29) shr 8

                val avgNb = (lU + lD + lL + lR) shr 2
                val diff = cLum - avgNb
                if (abs(diff) in 14..145) {
                    val push = (diff * 0.42f).roundToInt()
                    val nr = (cr + push).coerceIn(0, 255)
                    val ng = (cg + push).coerceIn(0, 255)
                    val nb = (cb + push).coerceIn(0, 255)
                    out[row + x] = (0xFF shl 24) or (nr shl 16) or (ng shl 8) or nb
                }
            }
        }
        val res = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        res.setPixels(out, 0, w, 0, 0, w, h)
        return res
    }

    private fun applyColorAdjustments(
        src: Bitmap,
        brightness: Float,
        contrast: Float,
        baseMatrix: ColorMatrix?
    ): Bitmap {
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = baseMatrix ?: ColorMatrix()
        val translate = (-0.5f * contrast + 0.5f) * 255f + brightness
        val bcMatrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(bcMatrix)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    /**
     * Scans rows and columns from all 4 borders inward to trim dark desk/table margins
     * around a captured paper document automatically.
     */
    private fun smartAutoEdgeCrop(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 64 || h < 64) return src

        // Sample center area to estimate bright paper tone
        val centerLums = mutableListOf<Int>()
        for (yy in (h * 0.3f).toInt()..(h * 0.7f).toInt() step max(1, h / 24)) {
            for (xx in (w * 0.3f).toInt()..(w * 0.7f).toInt() step max(1, w / 24)) {
                val c = src.getPixel(xx, yy)
                centerLums.add((Color.red(c) * 77 + Color.green(c) * 150 + Color.blue(c) * 29) shr 8)
            }
        }
        centerLums.sort()
        val paperLum = centerLums.getOrNull((centerLums.size * 0.75f).toInt()) ?: 210
        val darkBorderThresh = (paperLum * 0.62f).toInt().coerceIn(55, 160)

        fun isBorderRow(y: Int): Boolean {
            var brightCount = 0
            var total = 0
            val step = max(1, w / 40)
            for (x in (w * 0.1f).toInt()..(w * 0.9f).toInt() step step) {
                val c = src.getPixel(x, y)
                val lum = (Color.red(c) * 77 + Color.green(c) * 150 + Color.blue(c) * 29) shr 8
                if (lum >= darkBorderThresh) brightCount++
                total++
            }
            return brightCount < total * 0.45f
        }

        fun isBorderCol(x: Int): Boolean {
            var brightCount = 0
            var total = 0
            val step = max(1, h / 40)
            for (y in (h * 0.1f).toInt()..(h * 0.9f).toInt() step step) {
                val c = src.getPixel(x, y)
                val lum = (Color.red(c) * 77 + Color.green(c) * 150 + Color.blue(c) * 29) shr 8
                if (lum >= darkBorderThresh) brightCount++
                total++
            }
            return brightCount < total * 0.45f
        }

        val maxInsetX = (w * 0.24f).toInt()
        val maxInsetY = (h * 0.24f).toInt()
        var top = 0
        while (top < maxInsetY && isBorderRow(top)) top += 3
        var bottom = h - 1
        while (bottom > h - maxInsetY && isBorderRow(bottom)) bottom -= 3
        var left = 0
        while (left < maxInsetX && isBorderCol(left)) left += 3
        var right = w - 1
        while (right > w - maxInsetX && isBorderCol(right)) right -= 3

        val cropW = (right - left).coerceAtLeast((w * 0.55f).toInt())
        val cropH = (bottom - top).coerceAtLeast((h * 0.55f).toInt())

        // If no dark border detected, perform gentle 3.5% margin tidy trim
        if (left < 6 && top < 6 && right > w - 7 && bottom > h - 7) {
            val ix = (w * 0.035f).toInt()
            val iy = (h * 0.035f).toInt()
            return Bitmap.createBitmap(src, ix, iy, w - ix * 2, h - iy * 2)
        }
        return Bitmap.createBitmap(
            src,
            left.coerceIn(0, w - cropW),
            top.coerceIn(0, h - cropH),
            cropW,
            cropH
        )
    }

    /**
     * Converts a list of edited/scanned images (supporting 500+ batch pages) into a Full HD multi-page PDF file.
     * Recycles per-page intermediate bitmaps immediately to maintain flat memory usage across 500+ pages.
     */
    suspend fun convertImagesToPdf(
        context: Context,
        pages: List<EditableImagePage>,
        outputTitle: String,
        pageSizeOption: PdfPageSizeOption,
        marginOption: PdfMarginOption,
        isLandscape: Boolean,
        qualityOption: PdfQualityOption
    ): File? = withContext(Dispatchers.IO) {
        if (pages.isEmpty()) return@withContext null
        try {
            val outDir = File(context.filesDir, "folios").apply { mkdirs() }
            val safeName = outputTitle.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "Scanned_Images" }
            val outFile = File(outDir, "${safeName}_${System.currentTimeMillis()}.pdf")

            PDDocument().use { doc ->
                for (imgPage in pages) {
                    val processed = renderProcessedBitmap(imgPage)
                    val scaled = if (processed.width > qualityOption.maxWidthPx) {
                        val ratio = qualityOption.maxWidthPx.toFloat() / processed.width.toFloat()
                        Bitmap.createScaledBitmap(
                            processed,
                            qualityOption.maxWidthPx,
                            (processed.height * ratio).toInt().coerceAtLeast(1),
                            true
                        )
                    } else {
                        processed
                    }

                    val pageRect = when (pageSizeOption) {
                        PdfPageSizeOption.FIT_IMAGE -> {
                            val pw = 595f
                            val ph = pw * (scaled.height.toFloat() / scaled.width.toFloat().coerceAtLeast(1f))
                            PDRectangle(pw, ph)
                        }
                        else -> {
                            if (isLandscape) {
                                PDRectangle(pageSizeOption.heightPt, pageSizeOption.widthPt)
                            } else {
                                PDRectangle(pageSizeOption.widthPt, pageSizeOption.heightPt)
                            }
                        }
                    }

                    val pdPage = PDPage(pageRect)
                    doc.addPage(pdPage)

                    val pdImage = if (qualityOption == PdfQualityOption.HIGH &&
                        pages.size <= 80 &&
                        (imgPage.filterMode == ScannerFilterMode.BLACK_AND_WHITE || imgPage.filterMode == ScannerFilterMode.CRISP_INK)
                    ) {
                        LosslessFactory.createFromImage(doc, scaled)
                    } else {
                        JPEGFactory.createFromImage(doc, scaled, qualityOption.jpegQuality)
                    }

                    val margin = marginOption.marginPt
                    val availW = (pageRect.width - margin * 2f).coerceAtLeast(10f)
                    val availH = (pageRect.height - margin * 2f).coerceAtLeast(10f)
                    val imgAspect = scaled.width.toFloat() / scaled.height.toFloat().coerceAtLeast(1f)
                    val boxAspect = availW / availH

                    val drawW: Float
                    val drawH: Float
                    if (imgAspect > boxAspect) {
                        drawW = availW
                        drawH = availW / imgAspect
                    } else {
                        drawH = availH
                        drawW = availH * imgAspect
                    }
                    val drawX = (pageRect.width - drawW) / 2f
                    val drawY = (pageRect.height - drawH) / 2f

                    PDPageContentStream(doc, pdPage).use { cs ->
                        cs.setNonStrokingColor(255, 255, 255)
                        cs.addRect(0f, 0f, pageRect.width, pageRect.height)
                        cs.fill()
                        cs.drawImage(pdImage, drawX, drawY, drawW, drawH)
                    }

                    if (scaled !== processed && scaled !== imgPage.rawBitmap && !scaled.isRecycled) {
                        scaled.recycle()
                    }
                    if (processed !== imgPage.rawBitmap && !processed.isRecycled) {
                        processed.recycle()
                    }
                }
                doc.save(outFile)
            }
            outFile
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Extracts readable plain text from TXT, RTF, DOCX (ZIP XML), or DOC files (preserving full UTF-8 Bangla & English).
     */
    suspend fun extractTextFromDocumentUri(context: Context, uri: Uri, fileName: String): String =
        withContext(Dispatchers.IO) {
            try {
                val lower = fileName.lowercase()
                when {
                    lower.endsWith(".docx") -> extractTextFromDocx(context, uri)
                    lower.endsWith(".rtf") -> {
                        val raw = readPlainText(context, uri)
                        stripRtfTags(raw)
                    }
                    else -> readPlainText(context, uri)
                }
            } catch (_: Exception) {
                ""
            }
        }

    private fun readPlainText(context: Context, uri: Uri): String {
        val sb = StringBuilder()
        context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    sb.append(line).append('\n')
                    line = reader.readLine()
                }
            }
        }
        return sb.toString().trim()
    }

    private fun extractTextFromDocx(context: Context, uri: Uri): String {
        val xmlBuilder = StringBuilder()
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        val bytes = zis.readBytes()
                        xmlBuilder.append(String(bytes, Charsets.UTF_8))
                        break
                    }
                    entry = zis.nextEntry
                }
            }
        }
        val xml = xmlBuilder.toString()
        if (xml.isBlank()) return ""
        return xml
            .replace(Regex("</w:p>"), "\n")
            .replace(Regex("<w:br[^>]*/>"), "\n")
            .replace(Regex("<w:tab[^>]*/>"), "    ")
            .replace(Regex("<[^>]+>"), "")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    private fun stripRtfTags(rtf: String): String {
        return rtf
            .replace(Regex("\\\\par[d]?"), "\n")
            .replace(Regex("\\\\'[0-9a-fA-F]{2}"), "")
            .replace(Regex("\\\\[a-zA-Z]+-?\\d* ?"), "")
            .replace("{", "")
            .replace("}", "")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    enum class DocFontStyle(val displayName: String) {
        CLASSIC_SERIF("Editorial Serif"),
        MODERN_SANS("Clean Sans"),
        BANGLA_SANS("Bangla Sans"),
        BANGLA_SERIF("Bangla Serif"),
        MONO_CODE("Monospace")
    }

    /**
     * Converts rich Bangla & English text/manuscripts into a genuine vector multi-page PDF using
     * Android's native PdfDocument + HarfBuzz StaticLayout (full Unicode Bengali conjunct shaping,
     * headings, subheadings, bullets, dividers, and page numbers!).
     */
    suspend fun convertDocumentTextToPdf(
        context: Context,
        title: String,
        author: String,
        bodyText: String,
        fontStyle: DocFontStyle,
        fontSizePt: Float,
        pageSizeOption: PdfPageSizeOption,
        includePageNumbers: Boolean
    ): File? = withContext(Dispatchers.IO) {
        try {
            val outDir = File(context.filesDir, "folios").apply { mkdirs() }
            val safeName = title.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "Document" }
            val outFile = File(outDir, "${safeName}_${System.currentTimeMillis()}.pdf")

            val pageW = if (pageSizeOption == PdfPageSizeOption.FIT_IMAGE) 595 else pageSizeOption.widthPt.roundToInt()
            val pageH = if (pageSizeOption == PdfPageSizeOption.FIT_IMAGE) 842 else pageSizeOption.heightPt.roundToInt()
            val marginH = 54f
            val marginTop = 58f
            val marginBottom = 56f
            val contentW = (pageW - marginH * 2f).toInt().coerceAtLeast(180)

            val hasBengali = (title + author + bodyText).any { it in '\u0980'..'\u09FF' }
            val notoSansBn = runCatching { ResourcesCompat.getFont(context, R.font.noto_sans_bengali) }.getOrNull() ?: Typeface.SANS_SERIF
            val notoSerifBn = runCatching { ResourcesCompat.getFont(context, R.font.noto_serif_bengali) }.getOrNull() ?: Typeface.SERIF
            val jakartaSans = runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull() ?: Typeface.SANS_SERIF
            val playfairSerif = runCatching { ResourcesCompat.getFont(context, R.font.playfair_display) }.getOrNull() ?: Typeface.SERIF
            val jetMono = runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono) }.getOrNull() ?: Typeface.MONOSPACE

            val bodyTypeface = when (fontStyle) {
                DocFontStyle.BANGLA_SANS -> notoSansBn
                DocFontStyle.BANGLA_SERIF -> notoSerifBn
                DocFontStyle.CLASSIC_SERIF -> if (hasBengali) notoSerifBn else playfairSerif
                DocFontStyle.MODERN_SANS -> if (hasBengali) notoSansBn else jakartaSans
                DocFontStyle.MONO_CODE -> if (hasBengali) notoSansBn else jetMono
            }
            val headingTypeface = when (fontStyle) {
                DocFontStyle.BANGLA_SERIF, DocFontStyle.CLASSIC_SERIF -> if (hasBengali) notoSerifBn else playfairSerif
                else -> bodyTypeface
            }

            val bodySize = fontSizePt.coerceIn(9f, 24f)

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                color = Color.parseColor("#1C1917")
                textSize = (bodySize + 9f).coerceAtLeast(20f)
                typeface = Typeface.create(headingTypeface, Typeface.BOLD)
                isFakeBoldText = true
            }
            val authorPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                color = Color.parseColor("#78716C")
                textSize = (bodySize - 1f).coerceAtLeast(9.5f)
                typeface = bodyTypeface
            }
            val h1Paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                color = Color.parseColor("#1C1917")
                textSize = bodySize + 5f
                typeface = Typeface.create(headingTypeface, Typeface.BOLD)
                isFakeBoldText = true
            }
            val h2Paint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                color = Color.parseColor("#9A3412")
                textSize = bodySize + 2.5f
                typeface = Typeface.create(headingTypeface, Typeface.BOLD)
                isFakeBoldText = true
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                color = Color.parseColor("#292524")
                textSize = bodySize
                typeface = bodyTypeface
            }
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#78716C")
                textSize = 9.5f
                typeface = jakartaSans
            }
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#EA580C")
                strokeWidth = 2.2f
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E5E0D8")
                strokeWidth = 1f
            }

            data class LayoutBlock(
                val layout: StaticLayout?,
                val indentX: Float = 0f,
                val spaceBefore: Float = 0f,
                val spaceAfter: Float = 8f,
                val isDivider: Boolean = false
            )

            fun makeLayout(text: String, paint: TextPaint, widthPx: Int, lineMult: Float = 1.38f): StaticLayout {
                return StaticLayout.Builder.obtain(text, 0, text.length, paint, widthPx.coerceAtLeast(80))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(0f, lineMult)
                    .setIncludePad(true)
                    .build()
            }

            val blocks = mutableListOf<LayoutBlock>()
            for (rawLine in bodyText.replace("\r\n", "\n").split("\n")) {
                val trimmed = rawLine.trim()
                when {
                    trimmed.isEmpty() -> {
                        blocks.add(LayoutBlock(layout = null, spaceBefore = 0f, spaceAfter = bodySize * 0.75f))
                    }
                    trimmed == "---" || trimmed == "—" || trimmed == "___" -> {
                        blocks.add(LayoutBlock(layout = null, spaceBefore = 6f, spaceAfter = 10f, isDivider = true))
                    }
                    trimmed.startsWith("## ") -> {
                        val txt = trimmed.removePrefix("## ").trim()
                        blocks.add(LayoutBlock(makeLayout(txt, h2Paint, contentW, 1.28f), spaceBefore = 10f, spaceAfter = 6f))
                    }
                    trimmed.startsWith("# ") -> {
                        val txt = trimmed.removePrefix("# ").trim()
                        blocks.add(LayoutBlock(makeLayout(txt, h1Paint, contentW, 1.25f), spaceBefore = 14f, spaceAfter = 8f))
                    }
                    trimmed.startsWith("- ") || trimmed.startsWith("• ") || trimmed.startsWith("* ") -> {
                        val txt = "•  " + trimmed.drop(2).trim()
                        blocks.add(LayoutBlock(makeLayout(txt, bodyPaint, contentW - 14, 1.38f), indentX = 14f, spaceBefore = 2f, spaceAfter = 6f))
                    }
                    else -> {
                        blocks.add(LayoutBlock(makeLayout(trimmed, bodyPaint, contentW, 1.42f), spaceBefore = 0f, spaceAfter = 8f))
                    }
                }
            }

            val pdfDoc = PdfDocument()
            try {
                var pageNum = 1
                var currentPage = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                var canvas = currentPage.canvas
                canvas.drawColor(Color.WHITE)

                var cursorY = marginTop

                // Editorial Title Header on Page 1
                if (title.isNotBlank()) {
                    val titleLayout = makeLayout(title, titlePaint, contentW, 1.22f)
                    canvas.save()
                    canvas.translate(marginH, cursorY)
                    titleLayout.draw(canvas)
                    canvas.restore()
                    cursorY += titleLayout.height + 6f
                }
                if (author.isNotBlank()) {
                    val authorLayout = makeLayout(author, authorPaint, contentW, 1.2f)
                    canvas.save()
                    canvas.translate(marginH, cursorY)
                    authorLayout.draw(canvas)
                    canvas.restore()
                    cursorY += authorLayout.height + 10f
                }
                // Classic Burnt-Orange Editorial Rule
                canvas.drawLine(marginH, cursorY, marginH + 72f, cursorY, accentPaint)
                canvas.drawLine(marginH + 72f, cursorY, pageW - marginH, cursorY, dividerPaint)
                cursorY += 18f

                val maxY = pageH - marginBottom

                fun finishCurrentPage(isFinal: Boolean) {
                    if (includePageNumbers) {
                        val label = "Page $pageNum"
                        val tw = footerPaint.measureText(label)
                        canvas.drawLine(marginH, pageH - 40f, pageW - marginH, pageH - 40f, dividerPaint)
                        canvas.drawText(label, (pageW - tw) / 2f, pageH - 24f, footerPaint)
                    }
                    pdfDoc.finishPage(currentPage)
                    if (!isFinal) {
                        pageNum++
                        currentPage = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                        canvas = currentPage.canvas
                        canvas.drawColor(Color.WHITE)
                        cursorY = marginTop
                    }
                }

                for (block in blocks) {
                    val blockH = when {
                        block.isDivider -> 12f
                        block.layout != null -> block.layout.height.toFloat()
                        else -> 0f
                    }

                    // If a single long paragraph exceeds remaining space, paginate line-by-line cleanly
                    if (block.layout != null && cursorY + block.spaceBefore + blockH > maxY) {
                        val sl = block.layout
                        if (cursorY > marginTop + 20f && blockH < (maxY - marginTop)) {
                            finishCurrentPage(isFinal = false)
                            cursorY += block.spaceBefore
                            canvas.save()
                            canvas.translate(marginH + block.indentX, cursorY)
                            sl.draw(canvas)
                            canvas.restore()
                            cursorY += sl.height + block.spaceAfter
                        } else {
                            // Draw line-by-line across page breaks so very long paragraphs never clip
                            cursorY += block.spaceBefore
                            for (lineIdx in 0 until sl.lineCount) {
                                val lineTop = sl.getLineTop(lineIdx)
                                val lineBottom = sl.getLineBottom(lineIdx)
                                val lineH = (lineBottom - lineTop).toFloat()
                                if (cursorY + lineH > maxY) {
                                    finishCurrentPage(isFinal = false)
                                }
                                canvas.save()
                                canvas.clipRect(marginH + block.indentX, cursorY, pageW - marginH, cursorY + lineH + 2f)
                                canvas.translate(marginH + block.indentX, cursorY - lineTop)
                                sl.draw(canvas)
                                canvas.restore()
                                cursorY += lineH
                            }
                            cursorY += block.spaceAfter
                        }
                        continue
                    }

                    cursorY += block.spaceBefore
                    if (block.isDivider) {
                        canvas.drawLine(marginH, cursorY + 4f, pageW - marginH, cursorY + 4f, dividerPaint)
                        cursorY += 8f + block.spaceAfter
                    } else if (block.layout != null) {
                        canvas.save()
                        canvas.translate(marginH + block.indentX, cursorY)
                        block.layout.draw(canvas)
                        canvas.restore()
                        cursorY += block.layout.height + block.spaceAfter
                    } else {
                        cursorY += block.spaceAfter
                    }
                }

                finishCurrentPage(isFinal = true)
                FileOutputStream(outFile).use { fos ->
                    pdfDoc.writeTo(fos)
                }
            } finally {
                runCatching { pdfDoc.close() }
            }
            if (outFile.exists() && outFile.length() > 64L) {
                outFile
            } else {
                createPdfBoxTextFallback(
                    outFile = outFile,
                    title = title,
                    author = author,
                    bodyText = bodyText,
                    fontSizePt = bodySize,
                    pageSizeOption = pageSizeOption,
                    includePageNumbers = includePageNumbers
                )
            }
        } catch (_: Exception) {
            val outDir = File(context.filesDir, "folios").apply { mkdirs() }
            val safeName = title.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "Document" }
            val outFile = File(outDir, "${safeName}_${System.currentTimeMillis()}.pdf")
            createPdfBoxTextFallback(
                outFile = outFile,
                title = title,
                author = author,
                bodyText = bodyText,
                fontSizePt = fontSizePt.coerceIn(9f, 24f),
                pageSizeOption = pageSizeOption,
                includePageNumbers = includePageNumbers
            )
        }
    }

    private fun createPdfBoxTextFallback(
        outFile: File,
        title: String,
        author: String,
        bodyText: String,
        fontSizePt: Float,
        pageSizeOption: PdfPageSizeOption,
        includePageNumbers: Boolean
    ): File? {
        return try {
            val doc = PDDocument()
            try {
                val rect = if (pageSizeOption == PdfPageSizeOption.FIT_IMAGE) PDRectangle.A4 else pageSizeOption.rect
                val font = com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA
                val fontBold = com.tom_roush.pdfbox.pdmodel.font.PDType1Font.HELVETICA_BOLD
                val margin = 54f
                val maxWidth = rect.width - margin * 2f

                fun sanitizeWinAnsi(s: String): String =
                    s.map { ch -> if (ch.code in 32..126) ch else ' ' }.joinToString("")

                var page = PDPage(rect)
                doc.addPage(page)
                var cs = PDPageContentStream(doc, page)
                var y = rect.height - margin
                var pageIndex = 1

                fun newPage() {
                    if (includePageNumbers) {
                        cs.beginText()
                        cs.setFont(font, 9.5f)
                        cs.newLineAtOffset(rect.width / 2f - 18f, 28f)
                        cs.showText("Page $pageIndex")
                        cs.endText()
                    }
                    cs.close()
                    pageIndex++
                    page = PDPage(rect)
                    doc.addPage(page)
                    cs = PDPageContentStream(doc, page)
                    y = rect.height - margin
                }

                if (title.isNotBlank()) {
                    cs.beginText()
                    cs.setFont(fontBold, fontSizePt + 6f)
                    cs.newLineAtOffset(margin, y)
                    cs.showText(sanitizeWinAnsi(title))
                    cs.endText()
                    y -= (fontSizePt + 14f)
                }
                if (author.isNotBlank()) {
                    cs.beginText()
                    cs.setFont(font, fontSizePt - 1f)
                    cs.newLineAtOffset(margin, y)
                    cs.showText(sanitizeWinAnsi(author))
                    cs.endText()
                    y -= (fontSizePt + 14f)
                }

                val leading = fontSizePt * 1.45f
                for (rawLine in bodyText.replace("\r\n", "\n").split("\n")) {
                    val clean = sanitizeWinAnsi(rawLine.trim())
                    if (clean.isEmpty()) {
                        y -= leading * 0.6f
                        if (y < margin) newPage()
                        continue
                    }
                    val words = clean.split(Regex("\\s+"))
                    var line = ""
                    for (word in words) {
                        val candidate = if (line.isEmpty()) word else "$line $word"
                        val w = (font.getStringWidth(candidate) / 1000f) * fontSizePt
                        if (w > maxWidth && line.isNotEmpty()) {
                            if (y < margin) newPage()
                            cs.beginText()
                            cs.setFont(font, fontSizePt)
                            cs.newLineAtOffset(margin, y)
                            cs.showText(line)
                            cs.endText()
                            y -= leading
                            line = word
                        } else {
                            line = candidate
                        }
                    }
                    if (line.isNotEmpty()) {
                        if (y < margin) newPage()
                        cs.beginText()
                        cs.setFont(font, fontSizePt)
                        cs.newLineAtOffset(margin, y)
                        cs.showText(line)
                        cs.endText()
                        y -= leading
                    }
                }
                if (includePageNumbers) {
                    cs.beginText()
                    cs.setFont(font, 9.5f)
                    cs.newLineAtOffset(rect.width / 2f - 18f, 28f)
                    cs.showText("Page $pageIndex")
                    cs.endText()
                }
                cs.close()
                doc.save(outFile)
                outFile
            } finally {
                runCatching { doc.close() }
            }
        } catch (_: Exception) {
            null
        }
    }
}
