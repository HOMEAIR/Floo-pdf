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
    HIGH("High (Sharp)", 0.94f, 2400),
    BALANCED("Balanced", 0.84f, 1800),
    COMPACT("Compact", 0.68f, 1280)
}

enum class ScannerFilterMode(val displayName: String) {
    ORIGINAL("Original"),
    MAGIC_COLOR("Magic Color"),
    BLACK_AND_WHITE("B&W Pro"),
    CRISP_INK("Crisp Ink"),
    ANTI_SHADOW("Anti-Shadow"),
    GRAYSCALE("Grayscale"),
    LIGHTEN("Lighten")
}

data class EditableImagePage(
    val id: Long = System.nanoTime(),
    val sourceUri: Uri? = null,
    val rawBitmap: Bitmap,
    val rotationDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val brightness: Float = 0f,       // -80f .. +80f
    val contrast: Float = 1.0f,       // 0.6f .. 1.8f
    val sharpen: Float = 0.15f,       // 0.0f .. 1.0f
    val autoEdgeCrop: Boolean = false,
    val cropLeft: Float = 0f,         // 0.0f .. 0.42f
    val cropTop: Float = 0f,          // 0.0f .. 0.42f
    val cropRight: Float = 0f,        // 0.0f .. 0.42f
    val cropBottom: Float = 0f,       // 0.0f .. 0.42f
    val filterMode: ScannerFilterMode = ScannerFilterMode.ORIGINAL
)

object DocumentConverters {

    /**
     * Generates a clean crisp sample scanned page bitmap so users can test the scanner studio immediately.
     */
    fun createSampleScannedPageBitmap(pageIndex: Int): Bitmap {
        val w = 900
        val h = 1260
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
            textSize = 54f
            isFakeBoldText = true
        }
        canvas.drawText("Scanned Document #$pageIndex", 82f, 185f, titlePaint)

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#44403C")
            textSize = 30f
        }
        val lines = listOf(
            "Captured via Folio Pro Document Scanner.",
            "Test Magic Color, B&W Pro, Crisp Ink, or",
            "Anti-Shadow filters for razor-sharp scans.",
            "",
            "• Adaptive book-spine shadow removal",
            "• Independent 4-edge manual & auto crop",
            "• Sharpen, rotate, flip & batch export"
        )
        var y = 280f
        for (line in lines) {
            canvas.drawText(line, 82f, y, bodyPaint)
            y += 58f
        }
        return bmp
    }

    suspend fun loadBitmapFromUri(context: Context, uri: Uri, maxDim: Int = 2400): Bitmap? =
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
                val optsDecode = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, optsDecode)
                }
            } catch (_: Exception) {
                null
            }
        }

    /**
     * Applies rotation, flip, manual 4-edge crop, smart auto-crop, adaptive illumination shadow removal,
     * pro scanner filters, brightness/contrast, and unsharp text sharpening.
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

        // 2. Smart Auto Edge Crop (detects dark/off-paper borders around the document)
        if (page.autoEdgeCrop) {
            source = smartAutoEdgeCrop(source)
        }

        // 3. Independent 4-Side Manual Trim Crop (perfect for removing adjacent book pages!)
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

        // 4. Pro Scanner Filter Pipeline (with Local Shadow Removal for B&W Pro / Magic Color / Crisp Ink / Anti-Shadow)
        val filtered = when (page.filterMode) {
            ScannerFilterMode.ORIGINAL -> applyColorAdjustments(source, page.brightness, page.contrast, null)
            ScannerFilterMode.LIGHTEN -> applyColorAdjustments(source, page.brightness + 26f, page.contrast * 1.12f, null)
            ScannerFilterMode.GRAYSCALE -> {
                val gray = ColorMatrix().apply { setSaturation(0f) }
                applyColorAdjustments(source, page.brightness + 8f, page.contrast * 1.18f, gray)
            }
            ScannerFilterMode.ANTI_SHADOW -> {
                val deshadowed = normalizePaperIllumination(source, mode = IlluminationMode.COLOR_CLEAN, brightnessOffset = page.brightness, contrastGain = page.contrast)
                deshadowed
            }
            ScannerFilterMode.MAGIC_COLOR -> {
                normalizePaperIllumination(source, mode = IlluminationMode.MAGIC_COLOR, brightnessOffset = page.brightness, contrastGain = page.contrast)
            }
            ScannerFilterMode.CRISP_INK -> {
                normalizePaperIllumination(source, mode = IlluminationMode.CRISP_INK, brightnessOffset = page.brightness, contrastGain = page.contrast)
            }
            ScannerFilterMode.BLACK_AND_WHITE -> {
                normalizePaperIllumination(source, mode = IlluminationMode.ADAPTIVE_BW, brightnessOffset = page.brightness, contrastGain = page.contrast)
            }
        }

        // 5. Crisp Text Edge Sharpening (Unsharp Mask)
        val sharpenAmt = page.sharpen.coerceIn(0f, 1f)
        return if (sharpenAmt > 0.04f) {
            applyUnsharpSharpen(filtered, sharpenAmt * 0.85f)
        } else {
            filtered
        }
    }

    private enum class IlluminationMode {
        COLOR_CLEAN,
        MAGIC_COLOR,
        CRISP_INK,
        ADAPTIVE_BW
    }

    /**
     * CamScanner / WPS-grade local illumination normalization:
     * Estimates smooth paper background luminance via downscaled blur map, then divides out
     * dark book-spine & hand shadows so paper turns clean pure white while preserving Bangla & English text!
     */
    private fun normalizePaperIllumination(
        src: Bitmap,
        mode: IlluminationMode,
        brightnessOffset: Float,
        contrastGain: Float
    ): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 8 || h < 8) return src

        // Build smooth local paper illumination map via fast downscale -> morphological-like bright blur -> upscale
        val mapW = (w / 14).coerceIn(28, 72)
        val mapH = (h / 14).coerceIn(28, 96)
        val tiny = Bitmap.createScaledBitmap(src, mapW, mapH, true)
        val tinyPixels = IntArray(mapW * mapH)
        tiny.getPixels(tinyPixels, 0, mapW, 0, 0, mapW, mapH)

        // Compute per-cell luminance & dilate bright paper values (approximates closing/morphological background estimation)
        val lum = IntArray(mapW * mapH)
        for (i in tinyPixels.indices) {
            val c = tinyPixels[i]
            lum[i] = ((Color.red(c) * 77 + Color.green(c) * 150 + Color.blue(c) * 29) shr 8)
        }

        // 2 passes of max-weighted local neighborhood smoothing so dark text strokes don't drag down background estimate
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
                // Blend 70% local bright paper peak + 30% mean for smooth shadow tracking
                val avg = sumVal / max(1, count)
                tempMap[y * mapW + x] = ((maxVal * 7 + avg * 3) / 10).coerceIn(48, 255)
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
                val v = (sum / max(1, count)).coerceIn(48, 255)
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

        val outPx = IntArray(w * h)
        val bShift = brightnessOffset * 0.9f
        val cScale = contrastGain.coerceIn(0.6f, 1.9f)

        when (mode) {
            IlluminationMode.ADAPTIVE_BW -> {
                // Crisp pure-white background & deep black Bangla/English ink with smooth anti-aliased transition
                val whiteCutoff = (224f - bShift * 0.35f).coerceIn(170f, 248f)
                val blackCutoff = (138f - bShift * 0.45f).coerceIn(55f, whiteCutoff - 20f)
                val invRange = 255f / max(12f, whiteCutoff - blackCutoff)
                for (i in srcPx.indices) {
                    val c = srcPx[i]
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    val pLum = (r * 77 + g * 150 + b * 29) shr 8
                    val localPaper = max(46, bgPx[i] and 0xFF)
                    val norm = (pLum * 252f / localPaper)
                    // Apply adaptive contrast stretch around paper threshold
                    val stretched = ((norm - blackCutoff) * invRange)
                    val contrasted = ((stretched - 128f) * (cScale * 1.15f) + 128f).roundToInt().coerceIn(0, 255)
                    val finalGray = if (contrasted >= 218) 255 else if (contrasted <= 28) 12 else contrasted
                    outPx[i] = (0xFF shl 24) or (finalGray shl 16) or (finalGray shl 8) or finalGray
                }
            }
            IlluminationMode.CRISP_INK -> {
                // Clean warm-white paper with rich dark charcoal ink & preserved subtle shading
                val gain = cScale * 1.38f
                for (i in srcPx.indices) {
                    val c = srcPx[i]
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    val pLum = (r * 77 + g * 150 + b * 29) shr 8
                    val localPaper = max(48, bgPx[i] and 0xFF)
                    val norm = (pLum * 255f / localPaper) + bShift * 0.5f
                    val v = ((norm - 142f) * gain + 158f).roundToInt().coerceIn(0, 255)
                    val clean = if (v > 234) 255 else v
                    outPx[i] = (0xFF shl 24) or (clean shl 16) or (clean shl 8) or clean
                }
            }
            IlluminationMode.MAGIC_COLOR -> {
                // Removes shadows + brightens paper to clean white while making colored headings/ink pop!
                val gain = cScale * 1.24f
                for (i in srcPx.indices) {
                    val c = srcPx[i]
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    val localPaper = max(54, bgPx[i] and 0xFF)
                    val scale = 252f / localPaper
                    var nr = r * scale + bShift * 0.45f
                    var ng = g * scale + bShift * 0.45f
                    var nb = b * scale + bShift * 0.45f
                    // Gentle saturation boost on colored elements (headers, diagrams, highlights)
                    val gray = nr * 0.299f + ng * 0.587f + nb * 0.114f
                    nr = gray + (nr - gray) * 1.32f
                    ng = gray + (ng - gray) * 1.32f
                    nb = gray + (nb - gray) * 1.32f
                    // Clean paper whitening + contrast punch
                    nr = ((nr - 134f) * gain + 144f)
                    ng = ((ng - 134f) * gain + 144f)
                    nb = ((nb - 134f) * gain + 144f)
                    val ir = nr.roundToInt().coerceIn(0, 255)
                    val ig = ng.roundToInt().coerceIn(0, 255)
                    val ib = nb.roundToInt().coerceIn(0, 255)
                    outPx[i] = (0xFF shl 24) or (ir shl 16) or (ig shl 8) or ib
                }
            }
            IlluminationMode.COLOR_CLEAN -> {
                // Anti-Shadow: natural colors with even studio lighting
                val gain = cScale * 1.06f
                for (i in srcPx.indices) {
                    val c = srcPx[i]
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    val localPaper = max(56, bgPx[i] and 0xFF)
                    val scale = (244f / localPaper).coerceAtMost(2.4f)
                    val ir = (((r * scale + bShift * 0.5f) - 128f) * gain + 128f).roundToInt().coerceIn(0, 255)
                    val ig = (((g * scale + bShift * 0.5f) - 128f) * gain + 128f).roundToInt().coerceIn(0, 255)
                    val ib = (((b * scale + bShift * 0.5f) - 128f) * gain + 128f).roundToInt().coerceIn(0, 255)
                    outPx[i] = (0xFF shl 24) or (ir shl 16) or (ig shl 8) or ib
                }
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(outPx, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Fast 3x3 unsharp-mask text sharpener for razor-sharp Bangla & English document strokes.
     */
    private fun applyUnsharpSharpen(src: Bitmap, amount: Float): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 6 || h < 6) return src
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        val out = px.copyOf()
        val k = amount.coerceIn(0f, 1.1f)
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

                val cr = (c shr 16) and 0xFF
                val cg = (c shr 8) and 0xFF
                val cb = c and 0xFF

                val br = (((u shr 16) and 0xFF) + ((d shr 16) and 0xFF) + ((l shr 16) and 0xFF) + ((r shr 16) and 0xFF)) shr 2
                val bg = (((u shr 8) and 0xFF) + ((d shr 8) and 0xFF) + ((l shr 8) and 0xFF) + ((r shr 8) and 0xFF)) shr 2
                val bb = ((u and 0xFF) + (d and 0xFF) + (l and 0xFF) + (r and 0xFF)) shr 2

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
     * Converts a list of edited/scanned images into a crisp multi-page PDF file.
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
