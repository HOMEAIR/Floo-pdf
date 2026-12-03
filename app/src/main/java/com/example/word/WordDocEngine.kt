package com.example.word

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.AbsoluteSizeSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.MetricAffectingSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.UnderlineSpan
import androidx.core.content.FileProvider
import com.example.converter.DocumentConverters
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType0Font
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Full-featured Word Studio document engine:
 * - Lossless JSON (.foliodoc) persistence
 * - Real OOXML (.docx) ZIP + XML importer & exporter (runs, bold/italic/underline/strike, colors, highlights, fonts, sizes, headings, alignments, lists, tables, embedded images)
 * - Fallback TXT / RTF / DOC extraction
 * - Multi-page high-resolution Vector PDF exporter with English & Bengali typography support
 */
object WordDocEngine {

    private class LoadedTypefaceSpan(private val customTypeface: Typeface) : MetricAffectingSpan() {
        override fun updateDrawState(tp: TextPaint) {
            applyTypeface(tp, customTypeface)
        }

        override fun updateMeasureState(tp: TextPaint) {
            applyTypeface(tp, customTypeface)
        }

        private fun applyTypeface(paint: TextPaint, tf: Typeface) {
            val oldStyle = paint.typeface?.style ?: 0
            val styled = Typeface.create(tf, oldStyle)
            paint.typeface = styled
        }
    }

    // ==================== JSON (.foliodoc) SERIALIZATION ====================

    fun saveWordDocJson(file: File, data: WordDocumentData): Boolean {
        return try {
            file.parentFile?.mkdirs()
            val root = JSONObject().apply {
                put("version", 1)
                put("title", data.title)
                put("author", data.author)
                put("pageSize", data.pageSize.name)
                put("paperTheme", data.paperTheme.name)
                put("marginPreset", data.marginPreset.name)
                put("defaultFont", data.defaultFont.name)
                put("showPageNumbers", data.showPageNumbers)
                put("zoomScale", data.zoomScale.toDouble())

                val parasArray = JSONArray()
                for (p in data.paragraphs) {
                    val pObj = JSONObject().apply {
                        put("id", p.id)
                        put("text", p.text)
                        put("style", p.style.name)
                        put("alignment", p.alignment.name)
                        put("listType", p.listType.name)
                        put("checked", p.checked)
                        put("indentLevel", p.indentLevel)
                        put("lineSpacingMult", p.lineSpacingMult.toDouble())
                        put("pageBreakBefore", p.pageBreakBefore)
                        put("isHorizontalRule", p.isHorizontalRule)
                        p.imagePath?.let { put("imagePath", it) }
                        put("imageAspectRatio", p.imageAspectRatio.toDouble())
                        put("imageWidthFraction", p.imageWidthFraction.toDouble())

                        val spansArr = JSONArray()
                        for (sp in p.spans) {
                            spansArr.put(
                                JSONObject().apply {
                                    put("s", sp.start)
                                    put("e", sp.end)
                                    if (sp.isBold) put("b", true)
                                    if (sp.isItalic) put("i", true)
                                    if (sp.isUnderline) put("u", true)
                                    if (sp.isStrikethrough) put("st", true)
                                    sp.colorArgb?.let { put("c", it) }
                                    sp.highlightArgb?.let { put("hi", it) }
                                    sp.fontSizeSp?.let { put("sz", it.toDouble()) }
                                    sp.fontFamily?.let { put("ff", it.name) }
                                }
                            )
                        }
                        put("spans", spansArr)

                        p.tableRows?.let { rows ->
                            val rowsArr = JSONArray()
                            for (row in rows) {
                                val cellArr = JSONArray()
                                row.forEach { cellArr.put(it) }
                                rowsArr.put(cellArr)
                            }
                            put("tableRows", rowsArr)
                        }
                    }
                    parasArray.put(pObj)
                }
                put("paragraphs", parasArray)
            }
            file.writeText(root.toString(), StandardCharsets.UTF_8)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun loadWordDocJson(file: File): WordDocumentData? {
        if (!file.exists()) return null
        return try {
            val root = JSONObject(file.readText(StandardCharsets.UTF_8))
            val title = root.optString("title", "Untitled Document")
            val author = root.optString("author", "Folio Studio")
            val pageSize = runCatching { WordPageSize.valueOf(root.optString("pageSize")) }.getOrDefault(WordPageSize.A4)
            val paperTheme = runCatching { WordPaperTheme.valueOf(root.optString("paperTheme")) }.getOrDefault(WordPaperTheme.WHITE)
            val marginPreset = runCatching { WordMarginPreset.valueOf(root.optString("marginPreset")) }.getOrDefault(WordMarginPreset.NORMAL)
            val defaultFont = runCatching { WordFontOption.valueOf(root.optString("defaultFont")) }.getOrDefault(WordFontOption.PLUS_JAKARTA_SANS)
            val showPageNumbers = root.optBoolean("showPageNumbers", true)
            val zoomScale = root.optDouble("zoomScale", 1.0).toFloat().coerceIn(0.6f, 2.0f)

            val parasArr = root.optJSONArray("paragraphs") ?: JSONArray()
            val paragraphs = mutableListOf<WordParagraph>()
            for (i in 0 until parasArr.length()) {
                val obj = parasArr.optJSONObject(i) ?: continue
                val text = obj.optString("text", "")
                val spansArr = obj.optJSONArray("spans") ?: JSONArray()
                val spans = mutableListOf<WordTextSpan>()
                for (j in 0 until spansArr.length()) {
                    val sObj = spansArr.optJSONObject(j) ?: continue
                    val ffName = if (sObj.has("ff")) sObj.optString("ff") else null
                    val ff = ffName?.let { runCatching { WordFontOption.valueOf(it) }.getOrNull() }
                    spans.add(
                        WordTextSpan(
                            start = sObj.optInt("s", 0),
                            end = sObj.optInt("e", 0),
                            isBold = sObj.optBoolean("b", false),
                            isItalic = sObj.optBoolean("i", false),
                            isUnderline = sObj.optBoolean("u", false),
                            isStrikethrough = sObj.optBoolean("st", false),
                            colorArgb = if (sObj.has("c")) sObj.optInt("c") else null,
                            highlightArgb = if (sObj.has("hi")) sObj.optInt("hi") else null,
                            fontSizeSp = if (sObj.has("sz")) sObj.optDouble("sz").toFloat() else null,
                            fontFamily = ff
                        )
                    )
                }

                val tableRows = if (obj.has("tableRows")) {
                    val rArr = obj.optJSONArray("tableRows")
                    if (rArr != null) {
                        val rows = mutableListOf<List<String>>()
                        for (r in 0 until rArr.length()) {
                            val cArr = rArr.optJSONArray(r) ?: continue
                            val row = mutableListOf<String>()
                            for (c in 0 until cArr.length()) {
                                row.add(cArr.optString(c, ""))
                            }
                            rows.add(row)
                        }
                        rows
                    } else null
                } else null

                paragraphs.add(
                    WordParagraph(
                        id = obj.optLong("id", nextWordParagraphId()),
                        text = text,
                        spans = WordSpanTransform.normalizeSpans(spans, text.length),
                        style = runCatching { WordParagraphStyle.valueOf(obj.optString("style")) }.getOrDefault(WordParagraphStyle.NORMAL),
                        alignment = runCatching { WordTextAlign.valueOf(obj.optString("alignment")) }.getOrDefault(WordTextAlign.LEFT),
                        listType = runCatching { WordListType.valueOf(obj.optString("listType")) }.getOrDefault(WordListType.NONE),
                        checked = obj.optBoolean("checked", false),
                        indentLevel = obj.optInt("indentLevel", 0).coerceIn(0, 6),
                        lineSpacingMult = obj.optDouble("lineSpacingMult", 1.25).toFloat().coerceIn(1.0f, 2.2f),
                        pageBreakBefore = obj.optBoolean("pageBreakBefore", false),
                        isHorizontalRule = obj.optBoolean("isHorizontalRule", false),
                        imagePath = if (obj.has("imagePath")) obj.optString("imagePath") else null,
                        imageAspectRatio = obj.optDouble("imageAspectRatio", 1.33).toFloat().coerceIn(0.25f, 4.0f),
                        imageWidthFraction = obj.optDouble("imageWidthFraction", 0.85).toFloat().coerceIn(0.3f, 1.0f),
                        tableRows = tableRows
                    )
                )
            }

            WordDocumentData(
                title = title,
                author = author,
                pageSize = pageSize,
                paperTheme = paperTheme,
                marginPreset = marginPreset,
                defaultFont = defaultFont,
                showPageNumbers = showPageNumbers,
                zoomScale = zoomScale,
                paragraphs = paragraphs.ifEmpty { listOf(WordParagraph()) }
            )
        } catch (_: Exception) {
            null
        }
    }

    // ==================== WORD MEDIA HELPERS ====================

    fun copyImageUriToInternalWordMedia(context: Context, uri: Uri): Pair<String, Float>? {
        return try {
            val mediaDir = File(context.filesDir, "word_media").apply { mkdirs() }
            val outFile = File(mediaDir, "img_${System.currentTimeMillis()}.png")
            context.contentResolver.openInputStream(uri)?.use { input ->
                val bmp = BitmapFactory.decodeStream(input) ?: return null
                val aspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.3f, 3.5f)
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 95, fos)
                }
                bmp.recycle()
                outFile.absolutePath to aspect
            }
        } catch (_: Exception) {
            null
        }
    }

    fun copyInternalBitmapPathToWordMedia(context: Context, sourcePath: String): Pair<String, Float>? {
        return try {
            val src = File(sourcePath)
            if (!src.exists()) return null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(src.absolutePath, opts)
            val aspect = if (opts.outWidth > 0 && opts.outHeight > 0) {
                (opts.outWidth.toFloat() / opts.outHeight.toFloat()).coerceIn(0.3f, 3.5f)
            } else {
                1.4f
            }
            val mediaDir = File(context.filesDir, "word_media").apply { mkdirs() }
            val dest = File(mediaDir, "clip_${System.currentTimeMillis()}.png")
            src.copyTo(dest, overwrite = true)
            dest.absolutePath to aspect
        } catch (_: Exception) {
            null
        }
    }

    // ==================== EXTERNAL FILE IMPORTER (.docx, .txt, .rtf, .doc) ====================

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
        displayName: String
    ): WordDocumentData? = withContext(Dispatchers.IO) {
        val cleanTitle = displayName.substringBeforeLast(".").ifBlank { "Imported Document" }
        val lowerName = displayName.lowercase(Locale.US)
        try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@withContext null
            when {
                lowerName.endsWith(".docx") || isZipDocxBytes(bytes) -> {
                    parseDocxBytes(context, bytes, cleanTitle)
                }
                lowerName.endsWith(".foliodoc") -> {
                    val tmp = File(context.cacheDir, "tmp_import.foliodoc")
                    tmp.writeBytes(bytes)
                    val parsed = loadWordDocJson(tmp)
                    tmp.delete()
                    parsed
                }
                else -> {
                    val extracted = DocumentConverters.extractTextFromDocumentUri(context, uri, displayName)
                    if (extracted.isBlank()) {
                        null
                    } else {
                        fromPlainText(cleanTitle, extracted)
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun isZipDocxBytes(bytes: ByteArray): Boolean {
        return bytes.size >= 4 && bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()
    }

    fun fromPlainText(title: String, body: String): WordDocumentData {
        val lines = body.replace("\r\n", "\n").split("\n")
        val paragraphs = lines.map { raw ->
            val trimmed = raw.trimEnd()
            when {
                trimmed == "---" || trimmed == "___" -> WordParagraph(isHorizontalRule = true)
                trimmed.startsWith("### ") -> WordParagraph(
                    text = trimmed.removePrefix("### ").trim(),
                    style = WordParagraphStyle.H3
                )
                trimmed.startsWith("## ") -> WordParagraph(
                    text = trimmed.removePrefix("## ").trim(),
                    style = WordParagraphStyle.H2
                )
                trimmed.startsWith("# ") -> WordParagraph(
                    text = trimmed.removePrefix("# ").trim(),
                    style = WordParagraphStyle.H1
                )
                trimmed.startsWith("> ") -> WordParagraph(
                    text = trimmed.removePrefix("> ").trim(),
                    style = WordParagraphStyle.QUOTE
                )
                trimmed.startsWith("- [x] ") || trimmed.startsWith("- [X] ") -> WordParagraph(
                    text = trimmed.drop(6).trim(),
                    listType = WordListType.CHECKBOX,
                    checked = true
                )
                trimmed.startsWith("- [ ] ") -> WordParagraph(
                    text = trimmed.drop(6).trim(),
                    listType = WordListType.CHECKBOX,
                    checked = false
                )
                trimmed.startsWith("• ") || trimmed.startsWith("- ") || trimmed.startsWith("* ") -> WordParagraph(
                    text = trimmed.drop(2).trim(),
                    listType = WordListType.BULLET
                )
                else -> WordParagraph(text = trimmed)
            }
        }.ifEmpty { listOf(WordParagraph()) }

        return WordDocumentData(title = title.ifBlank { "Document" }, paragraphs = paragraphs)
    }

    fun parseDocxBytes(
        context: Context?,
        docxBytes: ByteArray,
        title: String
    ): WordDocumentData? {
        var documentXml: ByteArray? = null
        var relsXml: ByteArray? = null
        val mediaEntries = mutableMapOf<String, ByteArray>()

        try {
            ZipInputStream(ByteArrayInputStream(docxBytes)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
                    val entryBytes = zis.readBytes()
                    when {
                        name == "word/document.xml" -> documentXml = entryBytes
                        name == "word/_rels/document.xml.rels" -> relsXml = entryBytes
                        name.startsWith("word/media/") && !entry.isDirectory -> {
                            mediaEntries[name] = entryBytes
                        }
                    }
                    entry = zis.nextEntry
                }
            }
        } catch (_: Exception) {
            return null
        }

        val docBytes = documentXml ?: return null
        val relMap = relsXml?.let { parseDocxRelationships(it) } ?: emptyMap()

        // Persist embedded media into app filesDir/word_media so Word Studio & PDF export can render them
        val relIdToLocalImage = mutableMapOf<String, Pair<String, Float>>()
        if (context != null && relMap.isNotEmpty() && mediaEntries.isNotEmpty()) {
            val mediaDir = File(context.filesDir, "word_media").apply { mkdirs() }
            for ((rId, target) in relMap) {
                val normalizedKey = if (target.startsWith("word/")) target else "word/${target.trimStart('/')}"
                val imgBytes = mediaEntries[normalizedKey] ?: continue
                val ext = normalizedKey.substringAfterLast('.', "png")
                val outFile = File(mediaDir, "docx_${System.currentTimeMillis()}_${rId}.$ext")
                runCatching {
                    outFile.writeBytes(imgBytes)
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(imgBytes, 0, imgBytes.size, opts)
                    val aspect = if (opts.outWidth > 0 && opts.outHeight > 0) {
                        (opts.outWidth.toFloat() / opts.outHeight.toFloat()).coerceIn(0.3f, 3.5f)
                    } else 1.33f
                    relIdToLocalImage[rId] = outFile.absolutePath to aspect
                }
            }
        }

        return parseDocumentXml(docBytes, title, relIdToLocalImage)
    }

    private fun parseDocxRelationships(relsBytes: ByteArray): Map<String, String> {
        val result = mutableMapOf<String, String>()
        try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            parser.setInput(ByteArrayInputStream(relsBytes), "UTF-8")
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG) {
                    val tag = parser.name.substringAfter(':')
                    if (tag == "Relationship") {
                        val id = parser.getAttributeValue(null, "Id")
                        val target = parser.getAttributeValue(null, "Target")
                        if (!id.isNullOrBlank() && !target.isNullOrBlank()) {
                            result[id] = target
                        }
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
        }
        return result
    }

    private fun parseDocumentXml(
        xmlBytes: ByteArray,
        title: String,
        relIdToLocalImage: Map<String, Pair<String, Float>>
    ): WordDocumentData? {
        return try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

            val paragraphs = mutableListOf<WordParagraph>()
            var dominantFont: WordFontOption? = null

            // Table parsing state
            var inTable = false
            val tableRows = mutableListOf<MutableList<String>>()
            var currentTableRow: MutableList<String>? = null
            var inTableCell = false
            val currentCellText = StringBuilder()

            // Paragraph parsing state
            var inParagraph = false
            var inParagraphProps = false
            var inRun = false
            var inRunProps = false
            var inText = false

            var pStyle = WordParagraphStyle.NORMAL
            var pAlign = WordTextAlign.LEFT
            var pListType = WordListType.NONE
            var pIndent = 0
            var pLineSpacing = 1.25f
            var pPageBreakBefore = false
            var pImageEmbedId: String? = null

            val pText = StringBuilder()
            val pSpans = mutableListOf<WordTextSpan>()

            // Run style state
            var rBold = false
            var rItalic = false
            var rUnderline = false
            var rStrike = false
            var rColor: Int? = null
            var rHighlight: Int? = null
            var rSizeSp: Float? = null
            var rFont: WordFontOption? = null
            val rText = StringBuilder()

            fun resetParagraphState() {
                pStyle = WordParagraphStyle.NORMAL
                pAlign = WordTextAlign.LEFT
                pListType = WordListType.NONE
                pIndent = 0
                pLineSpacing = 1.25f
                pPageBreakBefore = false
                pImageEmbedId = null
                pText.clear()
                pSpans.clear()
            }

            fun resetRunState() {
                rBold = false
                rItalic = false
                rUnderline = false
                rStrike = false
                rColor = null
                rHighlight = null
                rSizeSp = null
                rFont = null
                rText.clear()
            }

            fun attr(name: String): String? {
                for (i in 0 until parser.attributeCount) {
                    val aName = parser.getAttributeName(i)
                    if (aName == name || aName.substringAfter(':') == name.substringAfter(':')) {
                        return parser.getAttributeValue(i)
                    }
                }
                return null
            }

            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name.substringAfter(':')
                        when (tag) {
                            "tbl" -> {
                                inTable = true
                                tableRows.clear()
                            }
                            "tr" -> if (inTable) {
                                currentTableRow = mutableListOf()
                            }
                            "tc" -> if (inTable) {
                                inTableCell = true
                                currentCellText.clear()
                            }
                            "p" -> if (!inTable) {
                                inParagraph = true
                                resetParagraphState()
                            }
                            "pPr" -> if (inParagraph) inParagraphProps = true
                            "pStyle" -> if (inParagraphProps) {
                                pStyle = WordParagraphStyle.fromOoxmlStyle(attr("val"))
                            }
                            "jc" -> if (inParagraphProps) {
                                pAlign = WordTextAlign.fromOoxml(attr("val"))
                            }
                            "numPr" -> if (inParagraphProps) {
                                pListType = WordListType.BULLET
                            }
                            "ind" -> if (inParagraphProps) {
                                val leftTwips = attr("left")?.toIntOrNull() ?: 0
                                pIndent = (leftTwips / 720).coerceIn(0, 4)
                            }
                            "spacing" -> if (inParagraphProps) {
                                val line = attr("line")?.toIntOrNull()
                                if (line != null && line in 200..600) {
                                    pLineSpacing = (line / 240f).coerceIn(1.0f, 2.0f)
                                }
                            }
                            "pageBreakBefore" -> if (inParagraphProps) {
                                val v = attr("val")?.lowercase()
                                if (v != "false" && v != "0") pPageBreakBefore = true
                            }
                            "pBdr" -> if (inParagraphProps && pText.isEmpty()) {
                                // Paragraph border line — ignored or handled cleanly
                            }
                            "r" -> if (inParagraph) {
                                inRun = true
                                resetRunState()
                            }
                            "rPr" -> if (inRun) inRunProps = true
                            "b" -> if (inRunProps) {
                                val v = attr("val")?.lowercase()
                                rBold = v != "false" && v != "0"
                            }
                            "i" -> if (inRunProps) {
                                val v = attr("val")?.lowercase()
                                rItalic = v != "false" && v != "0"
                            }
                            "u" -> if (inRunProps) {
                                val v = attr("val")?.lowercase()
                                rUnderline = v != "none" && v != "false" && v != "0"
                            }
                            "strike", "dstrike" -> if (inRunProps) {
                                val v = attr("val")?.lowercase()
                                rStrike = v != "false" && v != "0"
                            }
                            "color" -> if (inRunProps) {
                                val hex = attr("val")
                                if (!hex.isNullOrBlank() && !hex.equals("auto", ignoreCase = true)) {
                                    parseHexRgb(hex)?.let { rColor = it }
                                }
                            }
                            "highlight" -> if (inRunProps) {
                                parseOoxmlHighlightName(attr("val"))?.let { rHighlight = it }
                            }
                            "sz" -> if (inRunProps) {
                                val halfPts = attr("val")?.toFloatOrNull()
                                if (halfPts != null && halfPts in 10f..144f) {
                                    rSizeSp = halfPts / 2f
                                }
                            }
                            "rFonts" -> if (inRunProps) {
                                val fontName = attr("ascii") ?: attr("hAnsi") ?: attr("cs")
                                if (!fontName.isNullOrBlank()) {
                                    val opt = WordFontOption.fromOoxmlName(fontName)
                                    rFont = opt
                                    if (dominantFont == null) dominantFont = opt
                                }
                            }
                            "t" -> if (inRun || inTableCell) inText = true
                            "tab" -> if (inRun) rText.append("    ")
                            "br" -> {
                                val brType = attr("type")
                                if (brType.equals("page", ignoreCase = true)) {
                                    pPageBreakBefore = true
                                } else if (inRun) {
                                    rText.append("\n")
                                }
                            }
                            "blip" -> if (inParagraph) {
                                val embedId = attr("embed")
                                if (!embedId.isNullOrBlank()) {
                                    pImageEmbedId = embedId
                                }
                            }
                        }
                    }

                    XmlPullParser.TEXT -> {
                        if (inText) {
                            if (inTableCell && !inParagraph) {
                                currentCellText.append(parser.text)
                            } else if (inRun) {
                                rText.append(parser.text)
                            } else if (inTableCell) {
                                currentCellText.append(parser.text)
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        val tag = parser.name.substringAfter(':')
                        when (tag) {
                            "t" -> inText = false
                            "rPr" -> inRunProps = false
                            "r" -> if (inRun) {
                                inRun = false
                                val chunk = rText.toString()
                                if (inTableCell) {
                                    currentCellText.append(chunk)
                                } else if (chunk.isNotEmpty()) {
                                    val start = pText.length
                                    pText.append(chunk)
                                    val end = pText.length
                                    val span = WordTextSpan(
                                        start = start,
                                        end = end,
                                        isBold = rBold,
                                        isItalic = rItalic,
                                        isUnderline = rUnderline,
                                        isStrikethrough = rStrike,
                                        colorArgb = rColor,
                                        highlightArgb = rHighlight,
                                        fontSizeSp = rSizeSp,
                                        fontFamily = rFont
                                    )
                                    if (span.hasAnyFormatting()) {
                                        pSpans.add(span)
                                    }
                                }
                            }
                            "pPr" -> inParagraphProps = false
                            "p" -> if (inParagraph) {
                                inParagraph = false
                                val imgPair = pImageEmbedId?.let { relIdToLocalImage[it] }
                                if (imgPair != null && pText.isEmpty()) {
                                    paragraphs.add(
                                        WordParagraph(
                                            imagePath = imgPair.first,
                                            imageAspectRatio = imgPair.second,
                                            pageBreakBefore = pPageBreakBefore
                                        )
                                    )
                                } else {
                                    val txt = pText.toString()
                                    paragraphs.add(
                                        WordParagraph(
                                            text = txt,
                                            spans = WordSpanTransform.normalizeSpans(pSpans, txt.length),
                                            style = pStyle,
                                            alignment = pAlign,
                                            listType = pListType,
                                            indentLevel = pIndent,
                                            lineSpacingMult = pLineSpacing,
                                            pageBreakBefore = pPageBreakBefore
                                        )
                                    )
                                    if (imgPair != null) {
                                        paragraphs.add(
                                            WordParagraph(
                                                imagePath = imgPair.first,
                                                imageAspectRatio = imgPair.second
                                            )
                                        )
                                    }
                                }
                            }
                            "tc" -> if (inTable && inTableCell) {
                                inTableCell = false
                                currentTableRow?.add(currentCellText.toString().trim())
                            }
                            "tr" -> if (inTable) {
                                val row = currentTableRow
                                if (row != null && row.isNotEmpty()) {
                                    tableRows.add(row)
                                }
                                currentTableRow = null
                            }
                            "tbl" -> if (inTable) {
                                inTable = false
                                if (tableRows.isNotEmpty()) {
                                    val maxCols = tableRows.maxOf { it.size }.coerceAtLeast(1)
                                    val normalizedRows = tableRows.map { r ->
                                        if (r.size < maxCols) r + List(maxCols - r.size) { "" } else r
                                    }
                                    paragraphs.add(WordParagraph(tableRows = normalizedRows))
                                }
                                tableRows.clear()
                            }
                        }
                    }
                }
                event = parser.next()
            }

            WordDocumentData(
                title = title.ifBlank { "Imported Word Doc" },
                defaultFont = dominantFont ?: WordFontOption.PLUS_JAKARTA_SANS,
                paragraphs = paragraphs.ifEmpty { listOf(WordParagraph()) }
            )
        } catch (_: Exception) {
            null
        }
    }

    // ==================== REAL OOXML (.docx) EXPORTER ====================

    fun exportToDocxFile(data: WordDocumentData, outFile: File): Boolean {
        return try {
            outFile.parentFile?.mkdirs()
            FileOutputStream(outFile).use { fos ->
                exportToDocxStream(data, fos)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun exportToDocxStream(data: WordDocumentData, out: OutputStream) {
        data class EmbeddedImg(val relId: String, val zipPath: String, val file: File, val cxEmu: Long, val cyEmu: Long)
        val embeddedImages = mutableListOf<EmbeddedImg>()
        val paraToImage = mutableMapOf<Long, EmbeddedImg>()

        var imgIndex = 1
        for (p in data.paragraphs) {
            val path = p.imagePath ?: continue
            val f = File(path)
            if (f.exists()) {
                val relId = "rIdImg$imgIndex"
                val zipPath = "word/media/image$imgIndex.png"
                val maxWidthEmu = ((data.pageSize.widthPt - data.marginPreset.horizontalPt * 2f) * 12700f * p.imageWidthFraction)
                    .toLong().coerceAtLeast(1_500_000L)
                val heightEmu = (maxWidthEmu / p.imageAspectRatio.coerceIn(0.3f, 3.5f)).toLong().coerceAtLeast(800_000L)
                val info = EmbeddedImg(relId, zipPath, f, maxWidthEmu, heightEmu)
                embeddedImages.add(info)
                paraToImage[p.id] = info
                imgIndex++
            }
        }

        ZipOutputStream(out).use { zos ->
            fun writeTextEntry(entryName: String, content: String) {
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(content.toByteArray(StandardCharsets.UTF_8))
                zos.closeEntry()
            }

            // 1. [Content_Types].xml
            writeTextEntry(
                "[Content_Types].xml",
                buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
                    append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
                    append("""<Default Extension="xml" ContentType="application/xml"/>""")
                    append("""<Default Extension="png" ContentType="image/png"/>""")
                    append("""<Default Extension="jpg" ContentType="image/jpeg"/>""")
                    append("""<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>""")
                    append("""<Override PartName="/word/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml"/>""")
                    append("""</Types>""")
                }
            )

            // 2. _rels/.rels
            writeTextEntry(
                "_rels/.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
                    """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""" +
                    """<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>""" +
                    """</Relationships>"""
            )

            // 3. word/_rels/document.xml.rels
            writeTextEntry(
                "word/_rels/document.xml.rels",
                buildString {
                    append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                    append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
                    append("""<Relationship Id="rIdStyles" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
                    for (img in embeddedImages) {
                        val relTarget = img.zipPath.removePrefix("word/")
                        append("""<Relationship Id="${img.relId}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="$relTarget"/>""")
                    }
                    append("""</Relationships>""")
                }
            )

            // 4. word/styles.xml
            writeTextEntry(
                "word/styles.xml",
                buildStylesXml(data.defaultFont.ooxmlName)
            )

            // 5. word/document.xml
            val documentXml = buildString {
                append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
                append("""<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" """)
                append("""xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" """)
                append("""xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" """)
                append("""xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" """)
                append("""xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">""")
                append("""<w:body>""")

                var numberedCounter = 0
                for ((idx, p) in data.paragraphs.withIndex()) {
                    if (p.listType == WordListType.NUMBERED) numberedCounter++ else numberedCounter = 0

                    // Table block
                    val table = p.tableRows
                    if (table != null && table.isNotEmpty()) {
                        append("""<w:tbl><w:tblPr><w:tblW w:w="9000" w:type="dxa"/>""")
                        append("""<w:tblBorders>""")
                        append("""<w:top w:val="single" w:sz="6" w:space="0" w:color="CBD5E1"/>""")
                        append("""<w:left w:val="single" w:sz="6" w:space="0" w:color="CBD5E1"/>""")
                        append("""<w:bottom w:val="single" w:sz="6" w:space="0" w:color="CBD5E1"/>""")
                        append("""<w:right w:val="single" w:sz="6" w:space="0" w:color="CBD5E1"/>""")
                        append("""<w:insideH w:val="single" w:sz="4" w:space="0" w:color="CBD5E1"/>""")
                        append("""<w:insideV w:val="single" w:sz="4" w:space="0" w:color="CBD5E1"/>""")
                        append("""</w:tblBorders></w:tblPr>""")
                        for ((rIdx, row) in table.withIndex()) {
                            append("<w:tr>")
                            for (cell in row) {
                                append("<w:tc><w:p>")
                                if (rIdx == 0) {
                                    append("<w:r><w:rPr><w:b/></w:rPr><w:t xml:space=\"preserve\">${xmlEscape(cell)}</w:t></w:r>")
                                } else {
                                    append("<w:r><w:t xml:space=\"preserve\">${xmlEscape(cell)}</w:t></w:r>")
                                }
                                append("</w:p></w:tc>")
                            }
                            append("</w:tr>")
                        }
                        append("</w:tbl>")
                        continue
                    }

                    // Embedded Image block
                    val imgInfo = paraToImage[p.id]
                    if (imgInfo != null) {
                        append("<w:p>")
                        if (p.pageBreakBefore) {
                            append("<w:pPr><w:pageBreakBefore/><w:jc w:val=\"center\"/></w:pPr>")
                        } else {
                            append("<w:pPr><w:jc w:val=\"center\"/></w:pPr>")
                        }
                        append("<w:r><w:drawing><wp:inline>")
                        append("<wp:extent cx=\"${imgInfo.cxEmu}\" cy=\"${imgInfo.cyEmu}\"/>")
                        append("<wp:docPr id=\"${idx + 1}\" name=\"Image${idx + 1}\"/>")
                        append("<a:graphic><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">")
                        append("<pic:pic><pic:nvPicPr><pic:cNvPr id=\"${idx + 1}\" name=\"Image${idx + 1}\"/><pic:cNvPicPr/></pic:nvPicPr>")
                        append("<pic:blipFill><a:blip r:embed=\"${imgInfo.relId}\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>")
                        append("<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"${imgInfo.cxEmu}\" cy=\"${imgInfo.cyEmu}\"/></a:xfrm>")
                        append("<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr>")
                        append("</pic:pic></a:graphicData></a:graphic>")
                        append("</wp:inline></w:drawing></w:r></w:p>")
                        continue
                    }

                    // Horizontal Divider block
                    if (p.isHorizontalRule) {
                        append("<w:p><w:pPr><w:pBdr><w:bottom w:val=\"single\" w:sz=\"8\" w:space=\"4\" w:color=\"94A3B8\"/></w:pBdr></w:pPr></w:p>")
                        continue
                    }

                    // Standard rich-text paragraph
                    append("<w:p><w:pPr>")
                    append("<w:pStyle w:val=\"${p.style.ooxmlStyleId}\"/>")
                    if (p.pageBreakBefore) append("<w:pageBreakBefore/>")
                    append("<w:jc w:val=\"${p.alignment.ooxmlValue}\"/>")
                    if (p.indentLevel > 0 || p.style == WordParagraphStyle.QUOTE) {
                        val leftTwips = (p.indentLevel * 720) + if (p.style == WordParagraphStyle.QUOTE) 540 else 0
                        append("<w:ind w:left=\"$leftTwips\"/>")
                    }
                    val lineVal = (p.lineSpacingMult * 240f).roundToInt().coerceIn(220, 520)
                    append("<w:spacing w:line=\"$lineVal\" w:lineRule=\"auto\" w:after=\"120\"/>")
                    if (p.style == WordParagraphStyle.QUOTE) {
                        append("<w:pBdr><w:left w:val=\"single\" w:sz=\"18\" w:space=\"10\" w:color=\"2563EB\"/></w:pBdr>")
                    }
                    append("</w:pPr>")

                    val listPrefix = when (p.listType) {
                        WordListType.NONE -> ""
                        WordListType.BULLET -> "•  "
                        WordListType.NUMBERED -> "$numberedCounter.  "
                        WordListType.CHECKBOX -> if (p.checked) "☑  " else "☐  "
                    }
                    if (listPrefix.isNotEmpty()) {
                        append("<w:r><w:rPr><w:b/></w:rPr><w:t xml:space=\"preserve\">${xmlEscape(listPrefix)}</w:t></w:r>")
                    }

                    val text = p.text
                    val normSpans = WordSpanTransform.normalizeSpans(p.spans, text.length)
                    val segments = buildRunSegments(text, normSpans)
                    for ((segText, span) in segments) {
                        if (segText.isEmpty()) continue
                        append("<w:r>")
                        val effectiveBold = span?.isBold ?: p.style.defaultBold
                        val effectiveItalic = span?.isItalic ?: p.style.defaultItalic
                        val effectiveFont = span?.fontFamily ?: if (p.style == WordParagraphStyle.CODE) WordFontOption.JETBRAINS_MONO else data.defaultFont
                        val effectiveSize = span?.fontSizeSp ?: p.style.defaultSizeSp
                        append("<w:rPr>")
                        append("<w:rFonts w:ascii=\"${xmlEscape(effectiveFont.ooxmlName)}\" w:hAnsi=\"${xmlEscape(effectiveFont.ooxmlName)}\"/>")
                        if (effectiveBold) append("<w:b/>")
                        if (effectiveItalic) append("<w:i/>")
                        if (span?.isUnderline == true) append("<w:u w:val=\"single\"/>")
                        if (span?.isStrikethrough == true) append("<w:strike/>")
                        span?.colorArgb?.let { argb ->
                            append("<w:color w:val=\"${argbToHexRgb(argb)}\"/>")
                        }
                        span?.highlightArgb?.let { hi ->
                            val hiName = argbToOoxmlHighlight(hi)
                            append("<w:highlight w:val=\"$hiName\"/>")
                        }
                        val szHalfPt = (effectiveSize * 2f).roundToInt().coerceIn(14, 144)
                        append("<w:sz w:val=\"$szHalfPt\"/><w:szCs w:val=\"$szHalfPt\"/>")
                        append("</w:rPr>")
                        append("<w:t xml:space=\"preserve\">${xmlEscape(segText)}</w:t>")
                        append("</w:r>")
                    }
                    append("</w:p>")
                }

                // Section page size & margins
                val wTwips = (data.pageSize.widthPt * 20f).roundToInt()
                val hTwips = (data.pageSize.heightPt * 20f).roundToInt()
                val mhTwips = (data.marginPreset.horizontalPt * 20f).roundToInt()
                val mvTwips = (data.marginPreset.verticalPt * 20f).roundToInt()
                append("<w:sectPr>")
                append("<w:pgSz w:w=\"$wTwips\" w:h=\"$hTwips\"/>")
                append("<w:pgMar w:top=\"$mvTwips\" w:bottom=\"$mvTwips\" w:left=\"$mhTwips\" w:right=\"$mhTwips\"/>")
                append("</w:sectPr>")
                append("</w:body></w:document>")
            }
            writeTextEntry("word/document.xml", documentXml)

            // 6. Write embedded binary PNG assets into word/media/
            for (img in embeddedImages) {
                zos.putNextEntry(ZipEntry(img.zipPath))
                img.file.inputStream().use { it.copyTo(zos) }
                zos.closeEntry()
            }
        }
    }

    private fun buildRunSegments(
        text: String,
        normSpans: List<WordTextSpan>
    ): List<Pair<String, WordTextSpan?>> {
        if (text.isEmpty()) return emptyList()
        if (normSpans.isEmpty()) return listOf(text to null)
        val out = mutableListOf<Pair<String, WordTextSpan?>>()
        var cursor = 0
        for (sp in normSpans) {
            if (sp.start > cursor) {
                out.add(text.substring(cursor, sp.start) to null)
            }
            if (sp.end > sp.start) {
                out.add(text.substring(sp.start, sp.end) to sp)
            }
            cursor = sp.end
        }
        if (cursor < text.length) {
            out.add(text.substring(cursor) to null)
        }
        return out
    }

    private fun buildStylesXml(defaultFontName: String): String {
        val escFont = xmlEscape(defaultFontName)
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""" +
            """<w:styles xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">""" +
            """<w:style w:type="paragraph" w:default="1" w:styleId="Normal"><w:name w:val="Normal"/><w:rPr><w:rFonts w:ascii="$escFont" w:hAnsi="$escFont"/><w:sz w:val="25"/></w:rPr></w:style>""" +
            """<w:style w:type="paragraph" w:styleId="Title"><w:name w:val="Title"/><w:rPr><w:b/><w:sz w:val="48"/></w:rPr></w:style>""" +
            """<w:style w:type="paragraph" w:styleId="Subtitle"><w:name w:val="Subtitle"/><w:rPr><w:i/><w:sz w:val="30"/><w:color w:val="64748B"/></w:rPr></w:style>""" +
            """<w:style w:type="paragraph" w:styleId="Heading1"><w:name w:val="heading 1"/><w:rPr><w:b/><w:sz w:val="38"/></w:rPr></w:style>""" +
            """<w:style w:type="paragraph" w:styleId="Heading2"><w:name w:val="heading 2"/><w:rPr><w:b/><w:sz w:val="32"/></w:rPr></w:style>""" +
            """<w:style w:type="paragraph" w:styleId="Heading3"><w:name w:val="heading 3"/><w:rPr><w:b/><w:sz w:val="28"/></w:rPr></w:style>""" +
            """<w:style w:type="paragraph" w:styleId="Quote"><w:name w:val="Quote"/><w:rPr><w:i/><w:sz w:val="25"/><w:color w:val="475569"/></w:rPr></w:style>""" +
            """<w:style w:type="paragraph" w:styleId="Code"><w:name w:val="Code"/><w:rPr><w:rFonts w:ascii="JetBrains Mono" w:hAnsi="JetBrains Mono"/><w:sz w:val="22"/></w:rPr></w:style>""" +
            """</w:styles>"""
    }

    // ==================== MULTI-PAGE VECTOR PDF EXPORTER ====================

    suspend fun exportToPdfFile(
        context: Context,
        data: WordDocumentData,
        outFile: File
    ): File? = withContext(Dispatchers.IO) {
        try {
            outFile.parentFile?.mkdirs()
            val pageW = data.pageSize.widthPt.roundToInt()
            val pageH = data.pageSize.heightPt.roundToInt()
            val marginH = data.marginPreset.horizontalPt
            val marginTop = data.marginPreset.verticalPt
            val marginBottom = data.marginPreset.verticalPt + if (data.showPageNumbers) 18f else 0f
            val baseContentW = (pageW - marginH * 2f).toInt().coerceAtLeast(160)

            val typefaceCache = WordFontOption.entries.associateWith { it.loadTypeface(context) }

            val pdfDoc = PdfDocument()
            try {
                var pageNum = 1
                var currentPage = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                var canvas: Canvas = currentPage.canvas
                canvas.drawColor(data.paperTheme.pageColorArgb)

                var cursorY = marginTop
                val maxY = pageH - marginBottom

                val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = data.paperTheme.defaultTextColorArgb
                    alpha = 155
                    textSize = 9.5f
                    typeface = typefaceCache[data.defaultFont] ?: Typeface.SANS_SERIF
                }
                val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = data.paperTheme.subtleLineColorArgb
                    strokeWidth = 1.2f
                }
                val quoteBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF2563EB.toInt()
                    strokeWidth = 3f
                }
                val codeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (data.paperTheme == WordPaperTheme.NIGHT_INK) 0xFF1F2430.toInt() else 0xFFF1F5F9.toInt()
                }
                val tableBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = data.paperTheme.subtleLineColorArgb
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                }
                val tableHeaderBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (data.paperTheme == WordPaperTheme.NIGHT_INK) 0xFF252B3B.toInt() else 0xFFEFF6FF.toInt()
                    style = Paint.Style.FILL
                }

                fun finishCurrentPage(isFinal: Boolean) {
                    if (data.showPageNumbers) {
                        val label = "${data.title.take(28)}  •  Page $pageNum"
                        val tw = footerPaint.measureText(label)
                        canvas.drawLine(marginH, pageH - marginBottom + 6f, pageW - marginH, pageH - marginBottom + 6f, rulePaint)
                        canvas.drawText(label, (pageW - tw) / 2f, pageH - marginBottom + 22f, footerPaint)
                    }
                    pdfDoc.finishPage(currentPage)
                    if (!isFinal) {
                        pageNum++
                        currentPage = pdfDoc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                        canvas = currentPage.canvas
                        canvas.drawColor(data.paperTheme.pageColorArgb)
                        cursorY = marginTop
                    }
                }

                var numberedCounter = 0
                for ((idx, p) in data.paragraphs.withIndex()) {
                    if (p.pageBreakBefore && idx > 0 && cursorY > marginTop + 8f) {
                        finishCurrentPage(isFinal = false)
                    }

                    if (p.listType == WordListType.NUMBERED) numberedCounter++ else numberedCounter = 0

                    // 1. Horizontal Rule
                    if (p.isHorizontalRule) {
                        if (cursorY + 18f > maxY) finishCurrentPage(isFinal = false)
                        cursorY += 6f
                        canvas.drawLine(marginH, cursorY, pageW - marginH, cursorY, rulePaint)
                        cursorY += 10f
                        continue
                    }

                    // 2. Embedded Image
                    val imgPath = p.imagePath
                    if (!imgPath.isNullOrBlank()) {
                        val bmp = BitmapFactory.decodeFile(imgPath)
                        if (bmp != null) {
                            val targetW = (baseContentW * p.imageWidthFraction.coerceIn(0.3f, 1.0f))
                            val aspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.25f, 4.0f)
                            val targetH = (targetW / aspect).coerceAtMost((maxY - marginTop - 16f))
                            if (cursorY + targetH > maxY && cursorY > marginTop + 12f) {
                                finishCurrentPage(isFinal = false)
                            }
                            val left = marginH + (baseContentW - targetW) / 2f
                            canvas.drawBitmap(
                                bmp,
                                null,
                                RectF(left, cursorY, left + targetW, cursorY + targetH),
                                Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
                            )
                            bmp.recycle()
                            cursorY += targetH + 10f
                        }
                        continue
                    }

                    // 3. Table Block
                    val table = p.tableRows
                    if (table != null && table.isNotEmpty()) {
                        val cols = table.maxOf { it.size }.coerceAtLeast(1)
                        val colW = baseContentW.toFloat() / cols
                        val cellPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                            color = data.paperTheme.defaultTextColorArgb
                            textSize = 10.5f
                            typeface = typefaceCache[data.defaultFont] ?: Typeface.SANS_SERIF
                        }
                        val headerPaint = TextPaint(cellPaint).apply {
                            isFakeBoldText = true
                            typeface = Typeface.create(cellPaint.typeface, Typeface.BOLD)
                        }

                        for ((rIdx, row) in table.withIndex()) {
                            val cellLayouts = (0 until cols).map { cIdx ->
                                val cellTxt = row.getOrNull(cIdx) ?: ""
                                StaticLayout.Builder.obtain(
                                    cellTxt,
                                    0,
                                    cellTxt.length,
                                    if (rIdx == 0) headerPaint else cellPaint,
                                    (colW - 12f).toInt().coerceAtLeast(30)
                                ).setLineSpacing(0f, 1.15f).build()
                            }
                            val rowH = (cellLayouts.maxOfOrNull { it.height } ?: 14) + 12f
                            if (cursorY + rowH > maxY && cursorY > marginTop + 8f) {
                                finishCurrentPage(isFinal = false)
                            }
                            if (rIdx == 0) {
                                canvas.drawRect(marginH, cursorY, marginH + baseContentW, cursorY + rowH, tableHeaderBgPaint)
                            }
                            for (cIdx in 0 until cols) {
                                val cellLeft = marginH + cIdx * colW
                                canvas.drawRect(cellLeft, cursorY, cellLeft + colW, cursorY + rowH, tableBorderPaint)
                                canvas.save()
                                canvas.translate(cellLeft + 6f, cursorY + 6f)
                                cellLayouts[cIdx].draw(canvas)
                                canvas.restore()
                            }
                            cursorY += rowH
                        }
                        cursorY += 10f
                        continue
                    }

                    // 4. Rich Text Paragraph (handles empty lines cleanly too)
                    cursorY += p.style.spaceBeforeDp * 0.75f
                    val indentPx = (p.indentLevel * 18f) +
                        (if (p.style == WordParagraphStyle.QUOTE) 14f else 0f) +
                        (if (p.listType != WordListType.NONE) 18f else 0f)
                    val availW = (baseContentW - indentPx).toInt().coerceAtLeast(80)

                    val listPrefix = when (p.listType) {
                        WordListType.NONE -> ""
                        WordListType.BULLET -> "• "
                        WordListType.NUMBERED -> "$numberedCounter. "
                        WordListType.CHECKBOX -> if (p.checked) "[✓] " else "[ ] "
                    }

                    val ssb = SpannableStringBuilder()
                    if (listPrefix.isNotEmpty()) {
                        ssb.append(listPrefix)
                        ssb.setSpan(StyleSpan(Typeface.BOLD), 0, listPrefix.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                    val textOffset = ssb.length
                    ssb.append(p.text.ifEmpty { " " })

                    val hasBn = p.text.any { it in '\u0980'..'\u09FF' }
                    val fallbackParaFont = when {
                        p.style == WordParagraphStyle.CODE -> WordFontOption.JETBRAINS_MONO
                        hasBn && data.defaultFont != WordFontOption.NOTO_SERIF_BENGALI -> WordFontOption.NOTO_SANS_BENGALI
                        else -> data.defaultFont
                    }

                    val basePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                        color = data.paperTheme.defaultTextColorArgb
                        textSize = p.style.defaultSizeSp
                        val baseTf = typefaceCache[fallbackParaFont] ?: Typeface.SANS_SERIF
                        val styleInt = (if (p.style.defaultBold) Typeface.BOLD else 0) or
                            (if (p.style.defaultItalic) Typeface.ITALIC else 0)
                        typeface = Typeface.create(baseTf, styleInt)
                    }

                    val normSpans = WordSpanTransform.normalizeSpans(p.spans, p.text.length)
                    for (sp in normSpans) {
                        val s = textOffset + sp.start
                        val e = textOffset + sp.end
                        if (e <= s) continue
                        if (sp.isBold && sp.isItalic) {
                            ssb.setSpan(StyleSpan(Typeface.BOLD_ITALIC), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        } else if (sp.isBold) {
                            ssb.setSpan(StyleSpan(Typeface.BOLD), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        } else if (sp.isItalic) {
                            ssb.setSpan(StyleSpan(Typeface.ITALIC), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                        if (sp.isUnderline) {
                            ssb.setSpan(UnderlineSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                        if (sp.isStrikethrough) {
                            ssb.setSpan(StrikethroughSpan(), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                        sp.colorArgb?.let { argb ->
                            ssb.setSpan(ForegroundColorSpan(argb), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                        sp.highlightArgb?.let { hi ->
                            ssb.setSpan(BackgroundColorSpan(hi), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                        sp.fontSizeSp?.let { sz ->
                            ssb.setSpan(AbsoluteSizeSpan(sz.roundToInt(), false), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        }
                        sp.fontFamily?.let { opt ->
                            typefaceCache[opt]?.let { tf ->
                                ssb.setSpan(LoadedTypefaceSpan(tf), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                            }
                        }
                    }

                    val layoutAlign = when (p.alignment) {
                        WordTextAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
                        WordTextAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                        else -> Layout.Alignment.ALIGN_NORMAL
                    }

                    val slBuilder = StaticLayout.Builder.obtain(ssb, 0, ssb.length, basePaint, availW)
                        .setAlignment(layoutAlign)
                        .setLineSpacing(0f, p.lineSpacingMult)
                        .setIncludePad(true)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && p.alignment == WordTextAlign.JUSTIFY) {
                        slBuilder.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
                    }
                    val sl = slBuilder.build()

                    val drawStartX = marginH + indentPx
                    if (cursorY + sl.height > maxY && cursorY > marginTop + 12f && sl.height < (maxY - marginTop)) {
                        finishCurrentPage(isFinal = false)
                    }

                    val startPageCursorY = cursorY
                    for (lineIdx in 0 until sl.lineCount) {
                        val top = sl.getLineTop(lineIdx)
                        val bottom = sl.getLineBottom(lineIdx)
                        val lineH = (bottom - top).toFloat()
                        if (cursorY + lineH > maxY) {
                            finishCurrentPage(isFinal = false)
                        }
                        if (p.style == WordParagraphStyle.CODE) {
                            canvas.drawRect(marginH, cursorY, pageW - marginH, cursorY + lineH, codeBgPaint)
                        }
                        if (p.style == WordParagraphStyle.QUOTE) {
                            canvas.drawLine(marginH + 4f, cursorY, marginH + 4f, cursorY + lineH, quoteBarPaint)
                        }
                        canvas.save()
                        canvas.clipRect(drawStartX - 2f, cursorY, pageW - marginH + 2f, cursorY + lineH + 2f)
                        canvas.translate(drawStartX, cursorY - top)
                        sl.draw(canvas)
                        canvas.restore()
                        cursorY += lineH
                    }
                    if (cursorY == startPageCursorY) {
                        cursorY += p.style.defaultSizeSp
                    }
                    cursorY += p.style.spaceAfterDp * 0.75f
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
                exportWordToPdfBoxFallback(context, data, outFile)
            }
        } catch (_: Exception) {
            exportWordToPdfBoxFallback(context, data, outFile)
        }
    }

    private fun exportWordToPdfBoxFallback(
        context: Context,
        data: WordDocumentData,
        outFile: File
    ): File? {
        return try {
            PDFBoxResourceLoader.init(context.applicationContext)
            outFile.parentFile?.mkdirs()
            val doc = PDDocument()
            try {
                val rect = when (data.pageSize) {
                    WordPageSize.A4 -> PDRectangle.A4
                    WordPageSize.LETTER -> PDRectangle.LETTER
                    WordPageSize.LEGAL -> PDRectangle.LEGAL
                }
                val marginH = data.marginPreset.horizontalPt
                val marginV = data.marginPreset.verticalPt
                val maxWidth = (rect.width - marginH * 2f).coerceAtLeast(120f)
                val minBottomY = marginV + if (data.showPageNumbers) 22f else 8f

                val embeddedUnicodeFont: PDFont? = runCatching {
                    context.resources.openRawResource(data.defaultFont.fontResId).use { stream ->
                        PDType0Font.load(doc, stream)
                    }
                }.getOrNull()
                val regularFont: PDFont = embeddedUnicodeFont ?: PDType1Font.HELVETICA
                val boldFont: PDFont = if (embeddedUnicodeFont != null) embeddedUnicodeFont else PDType1Font.HELVETICA_BOLD
                val isWinAnsiOnly = embeddedUnicodeFont == null

                fun safeText(font: PDFont, raw: String): String {
                    val cleaned = raw.replace('\t', ' ').replace("\r", "").replace('\n', ' ')
                    if (!isWinAnsiOnly) {
                        val sb = StringBuilder(cleaned.length)
                        for (ch in cleaned) {
                            if (ch.code >= 32) sb.append(ch)
                        }
                        return sb.toString()
                    }
                    return cleaned.map { ch -> if (ch.code in 32..126) ch else ' ' }.joinToString("")
                }

                fun safeStringWidth(font: PDFont, text: String, sizePt: Float): Float {
                    return runCatching { (font.getStringWidth(text) / 1000f) * sizePt }
                        .getOrElse { text.length * sizePt * 0.52f }
                }

                fun drawPageBackdrop(cs: PDPageContentStream) {
                    val bg = data.paperTheme.pageColorArgb
                    val r = ((bg ushr 16) and 0xFF) / 255f
                    val g = ((bg ushr 8) and 0xFF) / 255f
                    val b = (bg and 0xFF) / 255f
                    cs.setNonStrokingColor(r, g, b)
                    cs.addRect(0f, 0f, rect.width, rect.height)
                    cs.fill()
                    val fg = data.paperTheme.defaultTextColorArgb
                    cs.setNonStrokingColor(
                        ((fg ushr 16) and 0xFF) / 255f,
                        ((fg ushr 8) and 0xFF) / 255f,
                        (fg and 0xFF) / 255f
                    )
                }

                var pageNum = 1
                var page = PDPage(rect)
                doc.addPage(page)
                var cs = PDPageContentStream(doc, page)
                drawPageBackdrop(cs)
                var cursorY = rect.height - marginV

                fun drawFooter(targetCs: PDPageContentStream, pNum: Int) {
                    if (!data.showPageNumbers) return
                    val footerTxt = safeText(regularFont, "${data.title.take(28)}  -  Page $pNum")
                    val tw = safeStringWidth(regularFont, footerTxt, 9.5f)
                    runCatching {
                        targetCs.beginText()
                        targetCs.setFont(regularFont, 9.5f)
                        targetCs.newLineAtOffset(((rect.width - tw) / 2f).coerceAtLeast(marginH), 24f)
                        targetCs.showText(footerTxt)
                        targetCs.endText()
                    }
                }

                fun nextPage() {
                    drawFooter(cs, pageNum)
                    cs.close()
                    pageNum++
                    page = PDPage(rect)
                    doc.addPage(page)
                    cs = PDPageContentStream(doc, page)
                    drawPageBackdrop(cs)
                    cursorY = rect.height - marginV
                }

                var numberedCounter = 0
                for ((idx, p) in data.paragraphs.withIndex()) {
                    if (p.pageBreakBefore && idx > 0 && cursorY < rect.height - marginV - 10f) {
                        nextPage()
                    }
                    if (p.listType == WordListType.NUMBERED) numberedCounter++ else numberedCounter = 0

                    if (p.isHorizontalRule) {
                        if (cursorY - 18f < minBottomY) nextPage()
                        cursorY -= 8f
                        val lineRgb = data.paperTheme.subtleLineColorArgb
                        cs.setStrokingColor(
                            ((lineRgb ushr 16) and 0xFF) / 255f,
                            ((lineRgb ushr 8) and 0xFF) / 255f,
                            (lineRgb and 0xFF) / 255f
                        )
                        cs.setLineWidth(1f)
                        cs.moveTo(marginH, cursorY)
                        cs.lineTo(rect.width - marginH, cursorY)
                        cs.stroke()
                        cursorY -= 10f
                        continue
                    }

                    val imgPath = p.imagePath
                    if (!imgPath.isNullOrBlank()) {
                        val bmp = BitmapFactory.decodeFile(imgPath)
                        if (bmp != null) {
                            val targetW = maxWidth * p.imageWidthFraction.coerceIn(0.3f, 1.0f)
                            val aspect = (bmp.width.toFloat() / bmp.height.coerceAtLeast(1).toFloat()).coerceIn(0.25f, 4.0f)
                            val targetH = (targetW / aspect).coerceAtMost(rect.height - marginV - minBottomY - 12f)
                            if (cursorY - targetH < minBottomY) nextPage()
                            val xImg = LosslessFactory.createFromImage(doc, bmp)
                            val left = marginH + (maxWidth - targetW) / 2f
                            cs.drawImage(xImg, left, cursorY - targetH, targetW, targetH)
                            bmp.recycle()
                            cursorY -= (targetH + 10f)
                        }
                        continue
                    }

                    val table = p.tableRows
                    if (table != null && table.isNotEmpty()) {
                        val cols = table.maxOf { it.size }.coerceAtLeast(1)
                        val colW = maxWidth / cols
                        for ((rIdx, row) in table.withIndex()) {
                            val rowH = 22f
                            if (cursorY - rowH < minBottomY) nextPage()
                            val cellFont = if (rIdx == 0) boldFont else regularFont
                            val lineRgb = data.paperTheme.subtleLineColorArgb
                            cs.setStrokingColor(
                                ((lineRgb ushr 16) and 0xFF) / 255f,
                                ((lineRgb ushr 8) and 0xFF) / 255f,
                                (lineRgb and 0xFF) / 255f
                            )
                            for (cIdx in 0 until cols) {
                                val cellX = marginH + cIdx * colW
                                cs.addRect(cellX, cursorY - rowH, colW, rowH)
                                cs.stroke()
                                val cellTxt = safeText(cellFont, row.getOrNull(cIdx) ?: "")
                                if (cellTxt.isNotEmpty()) {
                                    runCatching {
                                        cs.beginText()
                                        cs.setFont(cellFont, 10f)
                                        cs.newLineAtOffset(cellX + 5f, cursorY - 15f)
                                        cs.showText(cellTxt)
                                        cs.endText()
                                    }
                                }
                            }
                            cursorY -= rowH
                        }
                        cursorY -= 10f
                        continue
                    }

                    val sizePt = p.style.defaultSizeSp
                    val leading = sizePt * p.lineSpacingMult.coerceIn(1.1f, 2.0f)
                    val pFont = if (p.style.defaultBold) boldFont else regularFont
                    val indent = (p.indentLevel * 16f) + if (p.listType != WordListType.NONE) 14f else 0f
                    val availW = (maxWidth - indent).coerceAtLeast(60f)
                    val prefix = when (p.listType) {
                        WordListType.NONE -> ""
                        WordListType.BULLET -> "* "
                        WordListType.NUMBERED -> "$numberedCounter. "
                        WordListType.CHECKBOX -> if (p.checked) "[x] " else "[ ] "
                    }
                    val fullText = safeText(pFont, prefix + p.text)
                    cursorY -= p.style.spaceBeforeDp * 0.65f
                    if (fullText.isBlank()) {
                        cursorY -= leading * 0.65f
                        if (cursorY < minBottomY) nextPage()
                        continue
                    }

                    val words = fullText.split(Regex("\\s+"))
                    var line = ""
                    for (word in words) {
                        val candidate = if (line.isEmpty()) word else "$line $word"
                        if (safeStringWidth(pFont, candidate, sizePt) > availW && line.isNotEmpty()) {
                            if (cursorY - leading < minBottomY) nextPage()
                            runCatching {
                                cs.beginText()
                                cs.setFont(pFont, sizePt)
                                cs.newLineAtOffset(marginH + indent, cursorY)
                                cs.showText(line)
                                cs.endText()
                            }
                            cursorY -= leading
                            line = word
                        } else {
                            line = candidate
                        }
                    }
                    if (line.isNotEmpty()) {
                        if (cursorY - leading < minBottomY) nextPage()
                        runCatching {
                            cs.beginText()
                            cs.setFont(pFont, sizePt)
                            cs.newLineAtOffset(marginH + indent, cursorY)
                            cs.showText(line)
                            cs.endText()
                        }
                        cursorY -= leading
                    }
                    cursorY -= p.style.spaceAfterDp * 0.65f
                }

                drawFooter(cs, pageNum)
                cs.close()
                doc.save(outFile)
                if (outFile.exists() && outFile.length() > 64L) outFile else null
            } finally {
                runCatching { doc.close() }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun shareDocxFile(context: Context, file: File, title: String) {
        if (!file.exists()) return
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share $title.docx").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
        }
    }

    // ==================== XML & COLOR HELPERS ====================

    private fun xmlEscape(text: String): String {
        val sb = StringBuilder(text.length + 16)
        for (ch in text) {
            when (ch) {
                '&' -> sb.append("&amp;")
                '<' -> sb.append("&lt;")
                '>' -> sb.append("&gt;")
                '"' -> sb.append("&quot;")
                '\'' -> sb.append("&apos;")
                '\u0000' -> {}
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun parseHexRgb(hex: String): Int? {
        val clean = hex.trim().removePrefix("#")
        if (clean.length != 6) return null
        return runCatching {
            val rgb = clean.toInt(16)
            0xFF000000.toInt() or rgb
        }.getOrNull()
    }

    private fun argbToHexRgb(argb: Int): String {
        val rgb = argb and 0x00FFFFFF
        return String.format(Locale.US, "%06X", rgb)
    }

    private fun parseOoxmlHighlightName(name: String?): Int? {
        return when (name?.lowercase(Locale.US)) {
            "yellow" -> 0xFFFEF08A.toInt()
            "green", "brightgreen" -> 0xFFBBF7D0.toInt()
            "cyan", "turquoise" -> 0xFFBAE6FD.toInt()
            "magenta", "pink", "red" -> 0xFFFECDD3.toInt()
            "blue", "darkblue" -> 0xFFE9D5FF.toInt()
            "darkyellow" -> 0xFFFED7AA.toInt()
            "lightgray", "darkgray" -> 0xFFE2E8F0.toInt()
            else -> null
        }
    }

    private fun argbToOoxmlHighlight(argb: Int): String {
        val r = (argb ushr 16) and 0xFF
        val g = (argb ushr 8) and 0xFF
        val b = argb and 0xFF
        return when {
            r > 230 && g > 215 && b < 170 -> "yellow"
            g > 220 && r < 205 -> "green"
            b > 220 && r < 205 -> "cyan"
            r > 220 && b > 195 && g < 220 -> "magenta"
            r > 210 && b > 230 -> "blue"
            r > 235 && g > 190 && g < 225 -> "darkYellow"
            else -> {
                val distYellow = abs(r - 254) + abs(g - 240) + abs(b - 138)
                if (distYellow < 120) "yellow" else "cyan"
            }
        }
    }
}
