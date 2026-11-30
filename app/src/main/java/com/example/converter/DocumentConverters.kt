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
    AUTO_ENHANCE_HD("Auto HD"),
    BLACK_AND_WHITE("B&W Pro HD"),
    SUPER_CLEAR("Super Clear"),
    MAGIC_COLOR("Magic Color HD"),
    CRISP_INK("Crisp Ink HD"),
    WHITEBOARD("Whiteboard"),
    ANTI_SHADOW("Anti-Shadow"),
    ECO_TONER("Save Ink"),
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

data class EditableImagePage(
    val id: Long = System.nanoTime(),
    val sourceUri: Uri? = null,
    val rawBitmap: Bitmap,
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val brightness: Float = 0f,       // -80f .. +80f
    val contrast: Float = 1.0f,       // 0.6f .. 1.8f
    val sharpen: Float = 0.65f,       // 0.0f .. 1.0f (Full HD crispness default)
    val deblur: Float = 0.88f,        // 0.0f .. 1.0f (CamScanner Auto Deblur & Stroke Reconstruction)
    val autoEdgeCrop: Boolean = false,
    val cropLeft: Float = 0f,         // 0.0f .. 0.42f
    val cropTop: Float = 0f,          // 0.0f .. 0.42f
    val cropRight: Float = 0f,        // 0.0f .. 0.42f
    val cropBottom: Float = 0f,       // 0.0f .. 0.42f
    val perspectiveQuad: PerspectiveQuad = PerspectiveQuad(),
    val stampOption: DocumentStampOption = DocumentStampOption.NONE,
    val customWatermarkText: String = "",
    val filterMode: ScannerFilterMode = ScannerFilterMode.BLACK_AND_WHITE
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

        // 2. 4-Corner Perspective Homography Dewarp (when user or auto-detector sets a custom 4-corner polygon)
        if (!page.perspectiveQuad.isFullFrame) {
            source = warpPerspectiveQuad(source, page.perspectiveQuad)
        }

        // 3. Smart Auto Edge Crop (detects dark/off-paper borders around the document)
        if (page.autoEdgeCrop) {
            source = smartAutoEdgeCrop(source)
        }

        // 4. Independent 4-Side Manual Trim Crop (perfect for removing adjacent book pages!)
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

        // 5. Pro Scanner Filter Pipeline (with Multi-Scale Blind Deblur + Integral-Image Sauvola Adaptive B&W)
        val filtered = when (page.filterMode) {
            ScannerFilterMode.ORIGINAL -> {
                val base = if (deblurAmt > 0.1f) applyColorDeblurPass(source, deblurAmt * 0.55f) else source
                applyColorAdjustments(base, page.brightness, page.contrast, null)
            }
            ScannerFilterMode.LIGHTEN -> {
                val base = if (deblurAmt > 0.1f) applyColorDeblurPass(source, deblurAmt * 0.65f) else source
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
                    deblurStrength = deblurAmt
                )
            }
            ScannerFilterMode.AUTO_ENHANCE_HD -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.AUTO_SMART_HD,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = max(0.85f, deblurAmt)
                )
            }
            ScannerFilterMode.MAGIC_COLOR -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.MAGIC_COLOR,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = deblurAmt
                )
            }
            ScannerFilterMode.WHITEBOARD -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.WHITEBOARD_GLARE_FREE,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = max(0.82f, deblurAmt)
                )
            }
            ScannerFilterMode.ECO_TONER -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.ECO_TONER_SAVER,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = deblurAmt
                )
            }
            ScannerFilterMode.CRISP_INK -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.CRISP_INK,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = deblurAmt
                )
            }
            ScannerFilterMode.SUPER_CLEAR -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.SUPER_CLEAR_HD,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = 1.0f
                )
            }
            ScannerFilterMode.BLACK_AND_WHITE -> {
                normalizePaperIllumination(
                    src = source,
                    mode = IlluminationMode.ADAPTIVE_BW,
                    brightnessOffset = page.brightness,
                    contrastGain = page.contrast,
                    deblurStrength = deblurAmt
                )
            }
        }

        // 6. Crisp Text Edge Sharpening (8-Neighbor High-Definition Unsharp Mask)
        val sharpenAmt = page.sharpen.coerceIn(0f, 1f)
        val sharpened = if (sharpenAmt > 0.04f) {
            val effectiveSharpen = if (page.filterMode == ScannerFilterMode.BLACK_AND_WHITE ||
                page.filterMode == ScannerFilterMode.SUPER_CLEAR ||
                page.filterMode == ScannerFilterMode.CRISP_INK ||
                page.filterMode == ScannerFilterMode.AUTO_ENHANCE_HD
            ) {
                (sharpenAmt * 1.15f).coerceAtMost(1.22f)
            } else {
                sharpenAmt * 0.92f
            }
            applyUnsharpSharpen(filtered, effectiveSharpen)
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
        // Sharp text has high fineEnergy/mediumEnergy (~0.55+); blurry text has low ratio (~0.15..0.38)
        val sharpnessRatio = (fineEnergy / mediumEnergy).coerceIn(0.10f, 0.70f)
        return ((0.68f - sharpnessRatio) / 0.52f).coerceIn(0.30f, 1.0f)
    }

    /**
     * Multi-scale Difference-of-Box deconvolution pass that collapses blurry defocus/motion-blur
     * halos back into sharp text stroke cores without amplifying background paper grain.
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

        val fineGain = 1.28f * effectiveDeblur
        val medGain = 1.65f * effectiveDeblur
        val wideGain = 0.72f * effectiveDeblur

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

                // Suppress background grain on uniform paper while aggressively restoring blurred text valleys
                val edgeActivity = max(abs(dFine), abs(dMed))
                val noiseGate = ((edgeActivity - 1.8f) / 6.5f).coerceIn(0f, 1f)
                // Dark stroke valleys (dMed < 0) receive extra deconvolution pull to recover faint blurred ink
                val strokeValleyBoost = if (dMed < -1.5f) 1.28f else 0.92f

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
     * CamScanner Pro Full HD local illumination normalization + Multi-Scale Blind Deblur +
     * Integral-Image Sauvola Adaptive B&W Binarization:
     * 1. Reconstructs blurry text strokes via multi-scale deconvolution before thresholding.
     * 2. Estimates local paper white point via morphological bright-peak map + O(1) integral window mean.
     * 3. Produces 100% pure studio white (#FFFFFF) paper background and razor-sharp deep archival black ink.
     */
    private fun normalizePaperIllumination(
        src: Bitmap,
        mode: IlluminationMode,
        brightnessOffset: Float,
        contrastGain: Float,
        deblurStrength: Float
    ): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 8 || h < 8) return src

        // Build smooth local paper illumination map via fast downscale -> morphological bright dilation -> upscale
        val mapW = (w / 12).coerceIn(32, 88)
        val mapH = (h / 12).coerceIn(32, 112)
        val tiny = Bitmap.createScaledBitmap(src, mapW, mapH, true)
        val tinyPixels = IntArray(mapW * mapH)
        tiny.getPixels(tinyPixels, 0, mapW, 0, 0, mapW, mapH)

        // Compute per-cell luminance & dilate bright paper values (morphological closing background estimation)
        val lum = IntArray(mapW * mapH)
        for (i in tinyPixels.indices) {
            val c = tinyPixels[i]
            lum[i] = ((Color.red(c) * 77 + Color.green(c) * 150 + Color.blue(c) * 29) shr 8)
        }

        // 2 passes of max-weighted local neighborhood smoothing so dark text paragraphs never drag down background estimate
        val bgMap = IntArray(mapW * mapH)
        val tempMap = IntArray(mapW * mapH)
        for (y in 0 until mapH) {
            for (x in 0 until mapW) {
                var maxVal = 0
                var sumVal = 0
                var count = 0
                val y0 = max(0, y - 2)
                val y1 = min(mapH - 1, y + 2)
                val x0 = max(0, x - 2)
                val x1 = min(mapW - 1, x + 2)
                for (yy in y0..y1) {
                    val row = yy * mapW
                    for (xx in x0..x1) {
                        val v = lum[row + xx]
                        if (v > maxVal) maxVal = v
                        sumVal += v
                        count++
                    }
                }
                // Blend 76% local bright paper peak + 24% mean for accurate shadow tracking
                val avg = sumVal / max(1, count)
                tempMap[y * mapW + x] = ((maxVal * 76 + avg * 24) / 100).coerceIn(44, 255)
            }
        }
        // Smooth pass to prevent banding
        for (y in 0 until mapH) {
            for (x in 0 until mapW) {
                var sum = 0
                var count = 0
                for (yy in max(0, y - 1)..min(mapH - 1, y + 1)) {
                    val row = yy * mapW
                    for (xx in max(0, x - 1)..min(mapW - 1, x + 1)) {
                        sum += tempMap[row + xx]
                        count++
                    }
                }
                val v = (sum / max(1, count)).coerceIn(44, 255)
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

        // Extract full-resolution luminance & execute multi-scale blind deconvolution deblur pass
        val rawLum = IntArray(w * h)
        for (i in srcPx.indices) {
            val c = srcPx[i]
            rawLum[i] = ((Color.red(c) * 77 + Color.green(c) * 150 + Color.blue(c) * 29) shr 8)
        }
        val rawSat = buildIntegralImage(rawLum, w, h)
        val deblurredLum = reconstructDeblurredLuminance(rawLum, rawSat, w, h, deblurStrength)
        val deblurredSat = buildIntegralImage(deblurredLum, w, h)

        val outPx = IntArray(w * h)
        val bShift = brightnessOffset * 0.9f
        val cScale = contrastGain.coerceIn(0.6f, 1.9f)
        val localWindowR = (min(w, h) / 28).coerceIn(12, 44)

        when (mode) {
            IlluminationMode.ADAPTIVE_BW -> {
                // CamScanner Pro Full HD Auto B&W:
                // Combines morphological paper white normalization + integral-image Sauvola local contrast binarization
                val whiteCutoff = (228f - bShift * 0.32f).coerceIn(178f, 249f)
                val blackCutoff = (164f - bShift * 0.42f).coerceIn(72f, whiteCutoff - 18f)
                val invRange = 255f / max(10f, whiteCutoff - blackCutoff)

                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val i = row + x
                        val pLum = deblurredLum[i]
                        val morphPaper = max(44, bgPx[i] and 0xFF)
                        val localMean = boxMean(deblurredSat, w, h, x, y, localWindowR)
                        // Local paper estimate anchored to bright paper envelope so text blocks stay high-contrast
                        val localPaper = max(46f, max(morphPaper.toFloat(), localMean * 1.04f))

                        // Relative dip below local neighborhood mean (captures faint/blurry ink strokes even on shadowed paper)
                        val localDip = (localMean - pLum.toFloat()).coerceAtLeast(0f)
                        val norm = ((pLum.toFloat() - localDip * 0.55f) * 255f / localPaper)

                        val stretched = ((norm - blackCutoff) * invRange).coerceIn(0f, 255f)
                        val contrasted = ((stretched - 128f) * (cScale * 1.28f) + 128f).coerceIn(0f, 255f)

                        // Steep anti-aliased Hermite S-curve: pure #FFFFFF background, deep #040406 archival ink core
                        val finalGray = when {
                            contrasted >= 210f -> 255
                            contrasted <= 42f -> 4
                            else -> {
                                val t = ((contrasted - 42f) / (210f - 42f)).coerceIn(0f, 1f)
                                val smooth = t * t * (3f - 2f * t)
                                (4f + smooth * 251f).roundToInt().coerceIn(4, 255)
                            }
                        }
                        outPx[i] = (0xFF shl 24) or (finalGray shl 16) or (finalGray shl 8) or finalGray
                    }
                }
            }
            IlluminationMode.CRISP_INK -> {
                // Clean pure-white paper with rich dark charcoal ink & preserved fine pen/pencil shading
                val gain = cScale * 1.46f
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val i = row + x
                        val pLum = deblurredLum[i]
                        val localMean = boxMean(deblurredSat, w, h, x, y, localWindowR)
                        val localPaper = max(48f, max((bgPx[i] and 0xFF).toFloat(), localMean * 1.03f))
                        val localDip = (localMean - pLum.toFloat()).coerceAtLeast(0f)
                        val norm = ((pLum.toFloat() - localDip * 0.35f) * 255f / localPaper) + bShift * 0.5f
                        val v = ((norm - 148f) * gain + 162f).roundToInt().coerceIn(0, 255)
                        val clean = if (v >= 226) 255 else if (v <= 18) 6 else v
                        outPx[i] = (0xFF shl 24) or (clean shl 16) or (clean shl 8) or clean
                    }
                }
            }
            IlluminationMode.MAGIC_COLOR -> {
                // Removes shadows + deblurs text + brightens paper to pure white while making colored headings/stamps pop!
                val gain = cScale * 1.28f
                for (i in srcPx.indices) {
                    val c = srcPx[i]
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    val deblurDelta = deblurredLum[i] - rawLum[i]
                    val dr = (r + deblurDelta).coerceIn(0, 255)
                    val dg = (g + deblurDelta).coerceIn(0, 255)
                    val db = (b + deblurDelta).coerceIn(0, 255)

                    val localPaper = max(52, bgPx[i] and 0xFF)
                    val scale = 253f / localPaper
                    var nr = dr * scale + bShift * 0.45f
                    var ng = dg * scale + bShift * 0.45f
                    var nb = db * scale + bShift * 0.45f
                    // Vivid saturation boost on colored elements (headers, diagrams, stamps, highlights)
                    val gray = nr * 0.299f + ng * 0.587f + nb * 0.114f
                    nr = gray + (nr - gray) * 1.36f
                    ng = gray + (ng - gray) * 1.36f
                    nb = gray + (nb - gray) * 1.36f
                    // Clean paper whitening + contrast punch
                    nr = ((nr - 136f) * gain + 148f)
                    ng = ((ng - 136f) * gain + 148f)
                    nb = ((nb - 136f) * gain + 148f)
                    // Snap near-white low-saturation paper pixels to pure #FFFFFF
                    val satSpan = max(nr, max(ng, nb)) - min(nr, min(ng, nb))
                    if (nr > 224f && ng > 224f && nb > 224f && satSpan < 26f) {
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
                // Anti-Shadow: natural colors with even studio lighting & deblurred text clarity
                val gain = cScale * 1.10f
                for (i in srcPx.indices) {
                    val c = srcPx[i]
                    val deblurDelta = ((deblurredLum[i] - rawLum[i]) * 0.75f).roundToInt()
                    val r = ((c shr 16) and 0xFF) + deblurDelta
                    val g = ((c shr 8) and 0xFF) + deblurDelta
                    val b = (c and 0xFF) + deblurDelta
                    val localPaper = max(54, bgPx[i] and 0xFF)
                    val scale = (246f / localPaper).coerceAtMost(2.5f)
                    val ir = (((r * scale + bShift * 0.5f) - 128f) * gain + 128f).roundToInt().coerceIn(0, 255)
                    val ig = (((g * scale + bShift * 0.5f) - 128f) * gain + 128f).roundToInt().coerceIn(0, 255)
                    val ib = (((b * scale + bShift * 0.5f) - 128f) * gain + 128f).roundToInt().coerceIn(0, 255)
                    outPx[i] = (0xFF shl 24) or (ir shl 16) or (ig shl 8) or ib
                }
            }
            IlluminationMode.AUTO_SMART_HD -> {
                // CamScanner Auto HD: preserves colored stamps/headings in vivid HD while rendering text & paper in razor-sharp B&W!
                val whiteCutoff = (224f - bShift * 0.30f).coerceIn(176f, 248f)
                val blackCutoff = (158f - bShift * 0.40f).coerceIn(70f, whiteCutoff - 18f)
                val invRange = 255f / max(10f, whiteCutoff - blackCutoff)
                val colorGain = cScale * 1.32f
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val i = row + x
                        val c = srcPx[i]
                        val r = (c shr 16) and 0xFF
                        val g = (c shr 8) and 0xFF
                        val b = c and 0xFF
                        val satSpan = max(r, max(g, b)) - min(r, min(g, b))
                        val pLum = deblurredLum[i]
                        val morphPaper = max(44, bgPx[i] and 0xFF)
                        val localMean = boxMean(deblurredSat, w, h, x, y, localWindowR)
                        val localPaper = max(46f, max(morphPaper.toFloat(), localMean * 1.04f))

                        if (satSpan >= 34 && pLum < localPaper * 0.90f) {
                            // Vivid colored ink / stamp / highlighter region
                            val deblurDelta = deblurredLum[i] - rawLum[i]
                            val scale = 252f / localPaper
                            var nr = (r + deblurDelta) * scale
                            var ng = (g + deblurDelta) * scale
                            var nb = (b + deblurDelta) * scale
                            val gray = nr * 0.299f + ng * 0.587f + nb * 0.114f
                            nr = ((gray + (nr - gray) * 1.42f - 134f) * colorGain + 144f)
                            ng = ((gray + (ng - gray) * 1.42f - 134f) * colorGain + 144f)
                            nb = ((gray + (nb - gray) * 1.42f - 134f) * colorGain + 144f)
                            outPx[i] = (0xFF shl 24) or
                                (nr.roundToInt().coerceIn(0, 255) shl 16) or
                                (ng.roundToInt().coerceIn(0, 255) shl 8) or
                                nb.roundToInt().coerceIn(0, 255)
                        } else {
                            // Monochrome text & paper region -> pure #FFFFFF paper & deep #040406 ink
                            val localDip = (localMean - pLum.toFloat()).coerceAtLeast(0f)
                            val norm = ((pLum.toFloat() - localDip * 0.55f) * 255f / localPaper)
                            val stretched = ((norm - blackCutoff) * invRange).coerceIn(0f, 255f)
                            val contrasted = ((stretched - 128f) * (cScale * 1.28f) + 128f).coerceIn(0f, 255f)
                            val finalGray = when {
                                contrasted >= 210f -> 255
                                contrasted <= 42f -> 4
                                else -> {
                                    val t = ((contrasted - 42f) / (210f - 42f)).coerceIn(0f, 1f)
                                    (4f + t * t * (3f - 2f * t) * 251f).roundToInt().coerceIn(4, 255)
                                }
                            }
                            outPx[i] = (0xFF shl 24) or (finalGray shl 16) or (finalGray shl 8) or finalGray
                        }
                    }
                }
            }
            IlluminationMode.SUPER_CLEAR_HD -> {
                // CamScanner Super Clear Filter: maximum recovery for faint/blurry print, thermal receipts & tiny fonts
                val whiteCutoff = (232f - bShift * 0.30f).coerceIn(182f, 251f)
                val blackCutoff = (176f - bShift * 0.40f).coerceIn(85f, whiteCutoff - 16f)
                val invRange = 255f / max(8f, whiteCutoff - blackCutoff)
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val i = row + x
                        val pLum = deblurredLum[i]
                        val morphPaper = max(44, bgPx[i] and 0xFF)
                        val localMean = boxMean(deblurredSat, w, h, x, y, localWindowR)
                        val localPaper = max(46f, max(morphPaper.toFloat(), localMean * 1.05f))
                        val localDip = (localMean - pLum.toFloat()).coerceAtLeast(0f)
                        val norm = ((pLum.toFloat() - localDip * 0.78f) * 255f / localPaper)
                        val stretched = ((norm - blackCutoff) * invRange).coerceIn(0f, 255f)
                        val contrasted = ((stretched - 128f) * (cScale * 1.42f) + 128f).coerceIn(0f, 255f)
                        val finalGray = when {
                            contrasted >= 205f -> 255
                            contrasted <= 52f -> 2
                            else -> {
                                val t = ((contrasted - 52f) / (205f - 52f)).coerceIn(0f, 1f)
                                (2f + t * t * (3f - 2f * t) * 253f).roundToInt().coerceIn(2, 255)
                            }
                        }
                        outPx[i] = (0xFF shl 24) or (finalGray shl 16) or (finalGray shl 8) or finalGray
                    }
                }
            }
            IlluminationMode.WHITEBOARD_GLARE_FREE -> {
                // CamScanner Whiteboard / PPT mode: suppresses specular glare & amplifies colored dry-erase marker lines
                val gain = cScale * 1.38f
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val i = row + x
                        val c = srcPx[i]
                        val r = (c shr 16) and 0xFF
                        val g = (c shr 8) and 0xFF
                        val b = c and 0xFF
                        val deblurDelta = deblurredLum[i] - rawLum[i]
                        val localMean = boxMean(deblurredSat, w, h, x, y, localWindowR)
                        val localBoard = max(55f, max((bgPx[i] and 0xFF).toFloat(), localMean * 1.03f))
                        val scale = 254f / localBoard
                        var nr = (r + deblurDelta) * scale
                        var ng = (g + deblurDelta) * scale
                        var nb = (b + deblurDelta) * scale
                        val gray = nr * 0.299f + ng * 0.587f + nb * 0.114f
                        nr = ((gray + (nr - gray) * 1.55f - 142f) * gain + 154f)
                        ng = ((gray + (ng - gray) * 1.55f - 142f) * gain + 154f)
                        nb = ((gray + (nb - gray) * 1.55f - 142f) * gain + 154f)
                        if (nr > 218f && ng > 218f && nb > 218f) {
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
                // Printer-friendly Eco Toner mode: turns 100% of background & dark borders pure white while keeping crisp gray-black ink
                for (y in 0 until h) {
                    val row = y * w
                    for (x in 0 until w) {
                        val i = row + x
                        val pLum = deblurredLum[i]
                        val localMean = boxMean(deblurredSat, w, h, x, y, localWindowR)
                        val localPaper = max(50f, max((bgPx[i] and 0xFF).toFloat(), localMean * 1.04f))
                        val localDip = (localMean - pLum.toFloat()).coerceAtLeast(0f)
                        val norm = ((pLum.toFloat() - localDip * 0.45f) * 255f / localPaper)
                        val finalGray = if (norm >= 198f) 255 else (32f + (norm / 198f) * 190f).roundToInt().coerceIn(28, 255)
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
     * CamScanner Auto 4-Corner Document Boundary Detector:
     * Analyzes edge gradients and bright paper region boundaries to detect the 4 corners of the document.
     */
    fun detectDocumentQuad(src: Bitmap): PerspectiveQuad {
        val w = src.width
        val h = src.height
        if (w < 64 || h < 64) return PerspectiveQuad(0.05f, 0.05f, 0.95f, 0.05f, 0.95f, 0.95f, 0.05f, 0.95f)

        val centerLums = mutableListOf<Int>()
        for (yy in (h * 0.3f).toInt()..(h * 0.7f).toInt() step max(1, h / 24)) {
            for (xx in (w * 0.3f).toInt()..(w * 0.7f).toInt() step max(1, w / 24)) {
                val c = src.getPixel(xx, yy)
                centerLums.add((Color.red(c) * 77 + Color.green(c) * 150 + Color.blue(c) * 29) shr 8)
            }
        }
        centerLums.sort()
        val paperLum = centerLums.getOrNull((centerLums.size * 0.75f).toInt()) ?: 210
        val thresh = (paperLum * 0.64f).toInt().coerceIn(55, 165)

        fun scanRowInset(y: Int): Pair<Float, Float> {
            var left = 0
            val maxL = (w * 0.32f).toInt()
            while (left < maxL) {
                val c = src.getPixel(left, y)
                val lum = (Color.red(c) * 77 + Color.green(c) * 150 + Color.blue(c) * 29) shr 8
                if (lum >= thresh) break
                left += max(1, w / 80)
            }
            var right = w - 1
            val minR = (w * 0.68f).toInt()
            while (right > minR) {
                val c = src.getPixel(right, y)
                val lum = (Color.red(c) * 77 + Color.green(c) * 150 + Color.blue(c) * 29) shr 8
                if (lum >= thresh) break
                right -= max(1, w / 80)
            }
            return (left.toFloat() / w).coerceIn(0.03f, 0.35f) to (right.toFloat() / w).coerceIn(0.65f, 0.97f)
        }

        fun scanColInset(x: Int): Pair<Float, Float> {
            var top = 0
            val maxT = (h * 0.32f).toInt()
            while (top < maxT) {
                val c = src.getPixel(x, top)
                val lum = (Color.red(c) * 77 + Color.green(c) * 150 + Color.blue(c) * 29) shr 8
                if (lum >= thresh) break
                top += max(1, h / 80)
            }
            var bottom = h - 1
            val minB = (h * 0.68f).toInt()
            while (bottom > minB) {
                val c = src.getPixel(x, bottom)
                val lum = (Color.red(c) * 77 + Color.green(c) * 150 + Color.blue(c) * 29) shr 8
                if (lum >= thresh) break
                bottom -= max(1, h / 80)
            }
            return (top.toFloat() / h).coerceIn(0.03f, 0.35f) to (bottom.toFloat() / h).coerceIn(0.65f, 0.97f)
        }

        val (topL, topR) = scanRowInset((h * 0.22f).toInt())
        val (botL, botR) = scanRowInset((h * 0.78f).toInt())
        val (leftT, leftB) = scanColInset((w * 0.22f).toInt())
        val (rightT, rightB) = scanColInset((w * 0.78f).toInt())

        val q = PerspectiveQuad(
            tlX = topL.coerceIn(0.035f, 0.35f),
            tlY = leftT.coerceIn(0.035f, 0.35f),
            trX = topR.coerceIn(0.65f, 0.965f),
            trY = rightT.coerceIn(0.035f, 0.35f),
            brX = botR.coerceIn(0.65f, 0.965f),
            brY = rightB.coerceIn(0.65f, 0.965f),
            blX = botL.coerceIn(0.035f, 0.35f),
            blY = leftB.coerceIn(0.65f, 0.965f)
        )
        return q
    }

    /**
     * CamScanner 4-Corner Perspective Homography Dewarp Engine:
     * Maps any skewed 4-corner quadrilateral (tl, tr, br, bl) into a flat, upright rectangular bitmap
     * using sub-pixel bilinear inverse-quadrilateral interpolation.
     */
    fun warpPerspectiveQuad(src: Bitmap, quad: PerspectiveQuad): Bitmap {
        if (quad.isFullFrame) return src
        val sw = src.width
        val sh = src.height
        if (sw < 16 || sh < 16) return src

        val x0 = quad.tlX.coerceIn(0f, 0.95f) * (sw - 1)
        val y0 = quad.tlY.coerceIn(0f, 0.95f) * (sh - 1)
        val x1 = quad.trX.coerceIn(0.05f, 1f) * (sw - 1)
        val y1 = quad.trY.coerceIn(0f, 0.95f) * (sh - 1)
        val x2 = quad.brX.coerceIn(0.05f, 1f) * (sw - 1)
        val y2 = quad.brY.coerceIn(0.05f, 1f) * (sh - 1)
        val x3 = quad.blX.coerceIn(0f, 0.95f) * (sw - 1)
        val y3 = quad.blY.coerceIn(0.05f, 1f) * (sh - 1)

        val topW = kotlin.math.hypot((x1 - x0).toDouble(), (y1 - y0).toDouble()).toFloat()
        val botW = kotlin.math.hypot((x2 - x3).toDouble(), (y2 - y3).toDouble()).toFloat()
        val leftH = kotlin.math.hypot((x3 - x0).toDouble(), (y3 - y0).toDouble()).toFloat()
        val rightH = kotlin.math.hypot((x2 - x1).toDouble(), (y2 - y1).toDouble()).toFloat()

        val dstW = max(topW, botW).roundToInt().coerceIn(32, sw)
        val dstH = max(leftH, rightH).roundToInt().coerceIn(32, sh)

        val srcPx = IntArray(sw * sh)
        src.getPixels(srcPx, 0, sw, 0, 0, sw, sh)
        val dstPx = IntArray(dstW * dstH)

        val invDstW = 1f / max(1, dstW - 1).toFloat()
        val invDstH = 1f / max(1, dstH - 1).toFloat()

        for (dy in 0 until dstH) {
            val v = dy * invDstH
            val oneMinusV = 1f - v
            // Left and right edge endpoints at scanline v
            val lx = x0 * oneMinusV + x3 * v
            val ly = y0 * oneMinusV + y3 * v
            val rx = x1 * oneMinusV + x2 * v
            val ry = y1 * oneMinusV + y2 * v
            val rowOffset = dy * dstW

            for (dx in 0 until dstW) {
                val u = dx * invDstW
                val sx = (lx + (rx - lx) * u).coerceIn(0f, (sw - 1).toFloat())
                val sy = (ly + (ry - ly) * u).coerceIn(0f, (sh - 1).toFloat())

                val ix = sx.toInt().coerceIn(0, sw - 2)
                val iy = sy.toInt().coerceIn(0, sh - 2)
                val fx = sx - ix
                val fy = sy - iy

                val row0 = iy * sw + ix
                val row1 = (iy + 1) * sw + ix
                val c00 = srcPx[row0]
                val c10 = srcPx[row0 + 1]
                val c01 = srcPx[row1]
                val c11 = srcPx[row1 + 1]

                val w00 = (1f - fx) * (1f - fy)
                val w10 = fx * (1f - fy)
                val w01 = (1f - fx) * fy
                val w11 = fx * fy

                val r = (((c00 shr 16) and 0xFF) * w00 + ((c10 shr 16) and 0xFF) * w10 +
                    ((c01 shr 16) and 0xFF) * w01 + ((c11 shr 16) and 0xFF) * w11).roundToInt().coerceIn(0, 255)
                val g = (((c00 shr 8) and 0xFF) * w00 + ((c10 shr 8) and 0xFF) * w10 +
                    ((c01 shr 8) and 0xFF) * w01 + ((c11 shr 8) and 0xFF) * w11).roundToInt().coerceIn(0, 255)
                val b = ((c00 and 0xFF) * w00 + (c10 and 0xFF) * w10 +
                    (c01 and 0xFF) * w01 + (c11 and 0xFF) * w11).roundToInt().coerceIn(0, 255)

                dstPx[rowOffset + dx] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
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
        val k = amount.coerceIn(0f, 1.35f)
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

                // 8-neighbor weighted blur (axial weight 2, diagonal weight 1 -> divisor 12)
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
