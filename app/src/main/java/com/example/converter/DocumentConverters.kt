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
import android.graphics.RectF
import android.net.Uri
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.Calendar
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.min

enum class PdfPageSizeOption(val displayName: String, val rect: PDRectangle) {
    A4("A4", PDRectangle.A4),
    LETTER("US Letter", PDRectangle.LETTER),
    LEGAL("US Legal", PDRectangle.LEGAL),
    FIT_IMAGE("Fit Image", PDRectangle.A4)
}

enum class PdfMarginOption(val displayName: String, val points: Float) {
    NONE("No Margin", 0f),
    SMALL("Compact", 20f),
    NORMAL("Editorial", 44f),
    WIDE("Wide", 68f)
}

enum class PdfQualityOption(val displayName: String, val jpegQuality: Float, val maxDimPx: Int, val lossless: Boolean = false) {
    ORIGINAL_LOSSLESS("Archival Lossless (300 DPI)", 0.98f, 2600, true),
    HIGH("High HD (95%)", 0.95f, 2200, false),
    BALANCED("Balanced (82%)", 0.82f, 1650, false),
    COMPACT("Compact (62%)", 0.62f, 1180, false)
}

enum class ScannerFilterMode(val displayName: String) {
    ORIGINAL("Original"),
    MAGIC_COLOR("Magic Color"),
    BLACK_AND_WHITE("B&W Scan"),
    GRAYSCALE("Grayscale"),
    SOFT_LIGHTEN("Lighten")
}

data class EditableImagePage(
    val id: Long = System.nanoTime(),
    val sourceUri: Uri? = null,
    val rawBitmap: Bitmap,
    val rotationDegrees: Int = 0,
    val brightness: Float = 0f,      // -100f..100f
    val contrast: Float = 1.0f,      // 0.5f..2.2f
    val filterMode: ScannerFilterMode = ScannerFilterMode.ORIGINAL,
    val removeBackground: Boolean = false,
    val autoEdgeCrop: Boolean = false,
    val cropInsetFraction: Float = 0f // 0f..0.25f
)

object DocumentConverters {

    suspend fun loadBitmapFromUri(context: Context, uri: Uri, maxDim: Int = 2400): Bitmap? =
        withContext(Dispatchers.IO) {
            try {
                val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, boundsOptions)
                }
                var sampleSize = 1
                while (boundsOptions.outWidth / sampleSize > maxDim || boundsOptions.outHeight / sampleSize > maxDim) {
                    sampleSize *= 2
                }
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOptions)
                }
            } catch (_: Exception) {
                null
            }
        }

    fun createSampleScannedPageBitmap(pageNumber: Int): Bitmap {
        val w = 1080
        val h = 1480
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#574C43"))

        val sheetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F3EFE6")
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(RectF(72f, 84f, w - 72f, h - 84f), 8f, 8f, sheetPaint)

        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#EA580C")
            style = Paint.Style.FILL
        }
        canvas.drawRect(136f, 165f, 250f, 174f, accentPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1C1917")
            textSize = 40f
            isFakeBoldText = true
        }
        canvas.drawText("Folio Optical Scan #0$pageNumber", 136f, 238f, titlePaint)

        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#292524")
            textSize = 25f
        }
        val lines = listOf(
            "Single & Batch Document Scanner Pipeline:",
            "• Tap B&W Scan for pure crisp black ink on white paper.",
            "• Tap Magic Color to keep colored ink bright & shadows clean.",
            "• Auto Edge Crop trims desk borders cleanly.",
            "• Reorganize PDF output quality up to 300 DPI Archival."
        )
        var y = 320f
        for (line in lines) {
            canvas.drawText(line, 136f, y, bodyPaint)
            y += 52f
        }

        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1C1917")
            style = Paint.Style.STROKE
            strokeWidth = 3.5f
        }
        canvas.drawRect(148f, 640f, w - 148f, 1140f, linePaint)
        canvas.drawLine(148f, 640f, w - 148f, 1140f, linePaint)
        canvas.drawCircle(w / 2f, 890f, 130f, linePaint)

        return bmp
    }

    /**
     * Applies rotation, auto edge crop, manual crop, scanner preset filter
     * (Original, Magic Color, Crisp Black & White Document Scan, Grayscale, Soft Lighten),
     * brightness, contrast, and background removal.
     */
    fun processImagePage(item: EditableImagePage): Bitmap {
        var current = item.rawBitmap

        // 1. Auto Document Edge Crop + Custom Crop Inset
        val totalInset = (if (item.autoEdgeCrop) 0.072f else 0f) + item.cropInsetFraction.coerceIn(0f, 0.25f)
        if (totalInset > 0.005f) {
            val cropX = (current.width * totalInset).toInt().coerceAtLeast(0)
            val cropY = (current.height * totalInset).toInt().coerceAtLeast(0)
            val cropW = (current.width - cropX * 2).coerceAtLeast(64)
            val cropH = (current.height - cropY * 2).coerceAtLeast(64)
            if (cropX + cropW <= current.width && cropY + cropH <= current.height) {
                current = Bitmap.createBitmap(current, cropX, cropY, cropW, cropH)
            }
        }

        // 2. Rotation
        val rot = ((item.rotationDegrees % 360) + 360) % 360
        if (rot != 0) {
            val matrix = Matrix().apply { postRotate(rot.toFloat()) }
            current = Bitmap.createBitmap(current, 0, 0, current.width, current.height, matrix, true)
        }

        // 3. Scanner Filter Presets + Brightness / Contrast / Background Cleanup
        val effectiveFilter = if (item.removeBackground && item.filterMode == ScannerFilterMode.ORIGINAL) {
            ScannerFilterMode.MAGIC_COLOR
        } else {
            item.filterMode
        }

        val needsColorTransform = item.brightness != 0f ||
            item.contrast != 1.0f ||
            effectiveFilter != ScannerFilterMode.ORIGINAL

        if (needsColorTransform) {
            val out = Bitmap.createBitmap(current.width, current.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)

            val cm = ColorMatrix()
            var c = item.contrast
            var b = item.brightness

            when (effectiveFilter) {
                ScannerFilterMode.ORIGINAL -> {}
                ScannerFilterMode.MAGIC_COLOR -> {
                    // Bright paper white + punchy colored ink (WPS / CamScanner Magic Color)
                    c *= 1.48f
                    b += 34f
                    val sat = ColorMatrix().apply { setSaturation(1.32f) }
                    cm.postConcat(sat)
                }
                ScannerFilterMode.BLACK_AND_WHITE -> {
                    // Crisp scanner Black & White document look: desaturate + strong contrast threshold curve
                    val desat = ColorMatrix().apply { setSaturation(0f) }
                    cm.postConcat(desat)
                    c *= 2.85f
                    b += 52f
                }
                ScannerFilterMode.GRAYSCALE -> {
                    val desat = ColorMatrix().apply { setSaturation(0f) }
                    cm.postConcat(desat)
                    c *= 1.32f
                    b += 16f
                }
                ScannerFilterMode.SOFT_LIGHTEN -> {
                    c *= 1.15f
                    b += 32f
                }
            }

            val translate = (-0.5f * c + 0.5f) * 255f + b
            val contrastBrightMatrix = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, translate,
                    0f, c, 0f, 0f, translate,
                    0f, 0f, c, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            cm.postConcat(contrastBrightMatrix)

            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(cm)
            }
            canvas.drawBitmap(current, 0f, 0f, paint)
            current = out
        }

        return current
    }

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
            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val cleanName = outputTitle.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim().ifBlank { "Scanned_Images" }
            val outFile = File(docsDir, "${cleanName}_${System.currentTimeMillis() % 10000}.pdf")

            PDDocument().use { doc ->
                doc.documentInformation = PDDocumentInformation().apply {
                    this.title = outputTitle
                    this.creator = "Folio Document Scanner & Image-to-PDF"
                    this.creationDate = Calendar.getInstance()
                }

                for (pageItem in pages) {
                    var processed = processImagePage(pageItem)
                    // Scale down only if larger than qualityOption.maxDimPx
                    val maxSide = max(processed.width, processed.height)
                    if (maxSide > qualityOption.maxDimPx) {
                        val ratio = qualityOption.maxDimPx.toFloat() / maxSide.toFloat()
                        processed = Bitmap.createScaledBitmap(
                            processed,
                            (processed.width * ratio).toInt().coerceAtLeast(100),
                            (processed.height * ratio).toInt().coerceAtLeast(100),
                            true
                        )
                    }

                    val pageRect = if (pageSizeOption == PdfPageSizeOption.FIT_IMAGE) {
                        val ptsW = 595f
                        val ptsH = ptsW * (processed.height.toFloat() / processed.width.toFloat().coerceAtLeast(1f))
                        PDRectangle(ptsW, ptsH)
                    } else {
                        val base = pageSizeOption.rect
                        if (isLandscape) PDRectangle(base.height, base.width) else base
                    }

                    val pdPage = PDPage(pageRect)
                    doc.addPage(pdPage)

                    val pdImage = if (qualityOption.lossless) {
                        LosslessFactory.createFromImage(doc, processed)
                    } else {
                        JPEGFactory.createFromImage(doc, processed, qualityOption.jpegQuality)
                    }

                    val margin = if (pageSizeOption == PdfPageSizeOption.FIT_IMAGE) 0f else marginOption.points
                    val availW = (pageRect.width - margin * 2).coerceAtLeast(50f)
                    val availH = (pageRect.height - margin * 2).coerceAtLeast(50f)

                    val scale = min(availW / processed.width.toFloat(), availH / processed.height.toFloat())
                    val drawW = processed.width * scale
                    val drawH = processed.height * scale
                    val drawX = margin + (availW - drawW) / 2f
                    val drawY = margin + (availH - drawH) / 2f

                    PDPageContentStream(doc, pdPage).use { cs ->
                        cs.setNonStrokingColor(1f, 1f, 1f)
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

    // ==================== DOCUMENT TO PDF CONVERTER (DOCX, DOC, RTF, TXT) ====================

    suspend fun extractTextFromDocumentUri(context: Context, uri: Uri, fileName: String): String =
        withContext(Dispatchers.IO) {
            val lower = fileName.lowercase()
            try {
                when {
                    lower.endsWith(".docx") -> extractTextFromDocx(context, uri)
                    lower.endsWith(".rtf") -> extractTextFromRtf(context, uri)
                    lower.endsWith(".doc") -> extractTextFromLegacyDoc(context, uri)
                    else -> extractPlainText(context, uri)
                }
            } catch (_: Exception) {
                extractPlainText(context, uri)
            }
        }

    private fun extractPlainText(context: Context, uri: Uri): String {
        val sb = StringBuilder()
        context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedReader(InputStreamReader(input)).use { reader ->
                var line = reader.readLine()
                while (line != null) {
                    sb.append(line).append("\n")
                    line = reader.readLine()
                }
            }
        }
        return sb.toString().trim()
    }

    private fun extractTextFromDocx(context: Context, uri: Uri): String {
        val paragraphs = mutableListOf<String>()
        context.contentResolver.openInputStream(uri)?.use { input ->
            ZipInputStream(input).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        val factory = XmlPullParserFactory.newInstance()
                        factory.isNamespaceAware = true
                        val parser = factory.newPullParser()
                        parser.setInput(zis, "UTF-8")

                        var currentPara = StringBuilder()
                        var eventType = parser.eventType
                        while (eventType != XmlPullParser.END_DOCUMENT) {
                            when (eventType) {
                                XmlPullParser.START_TAG -> {
                                    if (parser.name == "t") {
                                        currentPara.append(parser.nextText())
                                    } else if (parser.name == "tab") {
                                        currentPara.append("    ")
                                    } else if (parser.name == "br") {
                                        currentPara.append("\n")
                                    }
                                }
                                XmlPullParser.END_TAG -> {
                                    if (parser.name == "p") {
                                        paragraphs.add(currentPara.toString())
                                        currentPara = StringBuilder()
                                    }
                                }
                            }
                            eventType = parser.next()
                        }
                        break
                    }
                    entry = zis.nextEntry
                }
            }
        }
        return paragraphs.joinToString("\n\n").trim()
    }

    private fun extractTextFromRtf(context: Context, uri: Uri): String {
        val raw = extractPlainText(context, uri)
        return raw
            .replace("\\par", "\n")
            .replace("\\line", "\n")
            .replace(Regex("\\\\'[0-9a-fA-F]{2}"), "")
            .replace(Regex("\\\\[a-zA-Z]+-?\\d* ?"), "")
            .replace(Regex("[{}]"), "")
            .trim()
    }

    private fun extractTextFromLegacyDoc(context: Context, uri: Uri): String {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return ""
        val sb = StringBuilder()
        var currentRun = StringBuilder()
        for (b in bytes) {
            val c = b.toInt() and 0xFF
            if (c in 32..126 || c == 10 || c == 13) {
                currentRun.append(c.toChar())
            } else {
                if (currentRun.length >= 6) sb.append(currentRun).append(" ")
                currentRun = StringBuilder()
            }
        }
        if (currentRun.length >= 6) sb.append(currentRun)
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    enum class DocFontStyle(val displayName: String) {
        SERIF("Editorial Serif"),
        SANS("Modern Sans"),
        MONO("Technical Mono")
    }

    suspend fun convertDocumentTextToPdf(
        context: Context,
        title: String,
        author: String,
        bodyText: String,
        fontStyle: DocFontStyle = DocFontStyle.SERIF,
        fontSizePt: Float = 12f,
        pageSizeOption: PdfPageSizeOption = PdfPageSizeOption.A4,
        includePageNumbers: Boolean = true
    ): File? = withContext(Dispatchers.IO) {
        if (bodyText.isBlank()) return@withContext null
        try {
            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val cleanName = title.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim().ifBlank { "Converted_Document" }
            val outFile = File(docsDir, "${cleanName}_${System.currentTimeMillis() % 10000}.pdf")

            val bodyFont = when (fontStyle) {
                DocFontStyle.SERIF -> PDType1Font.TIMES_ROMAN
                DocFontStyle.SANS -> PDType1Font.HELVETICA
                DocFontStyle.MONO -> PDType1Font.COURIER
            }
            val boldFont = when (fontStyle) {
                DocFontStyle.SERIF -> PDType1Font.TIMES_BOLD
                DocFontStyle.SANS -> PDType1Font.HELVETICA_BOLD
                DocFontStyle.MONO -> PDType1Font.COURIER_BOLD
            }

            val pageRect = pageSizeOption.rect
            val margin = 56f
            val usableWidth = pageRect.width - margin * 2
            val lineHeight = fontSizePt * 1.5f
            val approxCharsPerLine = max(35, (usableWidth / (fontSizePt * 0.52f)).toInt())

            data class TypesetLine(val text: String, val isHeading: Boolean, val extraSpaceAfter: Float)

            val allLines = mutableListOf<TypesetLine>()
            for (rawPara in bodyText.split("\n")) {
                val trimmed = rawPara.trim()
                if (trimmed.isEmpty()) {
                    allLines.add(TypesetLine("", false, lineHeight * 0.45f))
                    continue
                }
                val isHeading = trimmed.startsWith("#") ||
                    (trimmed.length in 3..55 && trimmed == trimmed.uppercase() && trimmed.any { it.isLetter() })
                val cleanPara = trimmed.removePrefix("###").removePrefix("##").removePrefix("#").trim()

                val words = cleanPara.split(Regex("\\s+"))
                var currentLine = StringBuilder()
                val limit = if (isHeading) (approxCharsPerLine * 0.8f).toInt() else approxCharsPerLine
                for (w in words) {
                    if (currentLine.length + w.length + 1 > limit && currentLine.isNotEmpty()) {
                        allLines.add(TypesetLine(currentLine.toString(), isHeading, 0f))
                        currentLine = StringBuilder(w)
                    } else {
                        if (currentLine.isNotEmpty()) currentLine.append(" ")
                        currentLine.append(w)
                    }
                }
                if (currentLine.isNotEmpty()) {
                    allLines.add(TypesetLine(currentLine.toString(), isHeading, if (isHeading) 8f else 4f))
                }
            }

            PDDocument().use { doc ->
                doc.documentInformation = PDDocumentInformation().apply {
                    this.title = title
                    this.author = author
                    this.creator = "Folio Document-to-PDF Converter"
                    this.creationDate = Calendar.getInstance()
                }

                var lineIdx = 0
                var pageNum = 1

                while (lineIdx < allLines.size) {
                    val page = PDPage(pageRect)
                    doc.addPage(page)

                    PDPageContentStream(doc, page).use { cs ->
                        cs.setNonStrokingColor(0.996f, 0.992f, 0.984f)
                        cs.addRect(0f, 0f, pageRect.width, pageRect.height)
                        cs.fill()

                        var cursorY = pageRect.height - margin

                        if (pageNum == 1) {
                            cs.setNonStrokingColor(0.917f, 0.345f, 0.047f)
                            cs.addRect(margin, cursorY - 4f, 40f, 3f)
                            cs.fill()
                            cursorY -= 32f

                            cs.beginText()
                            cs.setFont(boldFont, fontSizePt + 8f)
                            cs.setNonStrokingColor(0.11f, 0.10f, 0.09f)
                            cs.newLineAtOffset(margin, cursorY)
                            cs.showText(title.take(55))
                            cs.endText()
                            cursorY -= 22f

                            if (author.isNotBlank()) {
                                cs.beginText()
                                cs.setFont(PDType1Font.HELVETICA, 9.5f)
                                cs.setNonStrokingColor(0.45f, 0.42f, 0.39f)
                                cs.newLineAtOffset(margin, cursorY)
                                cs.showText("Author: $author")
                                cs.endText()
                                cursorY -= 18f
                            }

                            cs.setStrokingColor(0.86f, 0.83f, 0.78f)
                            cs.setLineWidth(0.8f)
                            cs.moveTo(margin, cursorY)
                            cs.lineTo(pageRect.width - margin, cursorY)
                            cs.stroke()
                            cursorY -= 24f
                        }

                        while (lineIdx < allLines.size && cursorY > margin + 28f) {
                            val item = allLines[lineIdx]
                            if (item.text.isNotEmpty()) {
                                val safeText = item.text.map { ch ->
                                    if (ch.code in 32..255) ch else ' '
                                }.joinToString("")

                                cs.beginText()
                                if (item.isHeading) {
                                    cs.setFont(boldFont, fontSizePt + 2.5f)
                                    cs.setNonStrokingColor(0.11f, 0.10f, 0.09f)
                                } else {
                                    cs.setFont(bodyFont, fontSizePt)
                                    cs.setNonStrokingColor(0.18f, 0.17f, 0.16f)
                                }
                                cs.newLineAtOffset(margin, cursorY)
                                cs.showText(safeText)
                                cs.endText()
                                cursorY -= (if (item.isHeading) lineHeight * 1.2f else lineHeight) + item.extraSpaceAfter
                            } else {
                                cursorY -= item.extraSpaceAfter
                            }
                            lineIdx++
                        }

                        if (includePageNumbers) {
                            cs.beginText()
                            cs.setFont(PDType1Font.COURIER, 9.5f)
                            cs.setNonStrokingColor(0.48f, 0.45f, 0.42f)
                            cs.newLineAtOffset(pageRect.width / 2f - 14f, 28f)
                            cs.showText("— $pageNum —")
                            cs.endText()
                        }
                    }
                    pageNum++
                }

                doc.save(outFile)
            }
            outFile
        } catch (_: Exception) {
            null
        }
    }
}
