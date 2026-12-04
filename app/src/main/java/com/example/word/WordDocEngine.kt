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

                        p.bgColorArgb?.let { put("bg", it) }
                        p.borderColorArgb?.let { put("bdr", it) }
                        p.borderLeftColorArgb?.let { put("bdrL", it) }
                        p.spaceBeforeDp?.let { put("sb", it.toDouble()) }
                        p.spaceAfterDp?.let { put("sa", it.toDouble()) }
                        p.tableBorderColorArgb?.let { put("tblBdr", it) }
                        p.tableColumnWeights?.let { weights ->
                            val wArr = JSONArray()
                            weights.forEach { wArr.put(it.toDouble()) }
                            put("tblW", wArr)
                        }
                        p.richTableRows?.let { rRows ->
                            val rrArr = JSONArray()
                            for (row in rRows) {
                                val rCellArr = JSONArray()
                                for (cell in row) {
                                    rCellArr.put(
                                        JSONObject().apply {
                                            put("t", cell.text)
                                            put("al", cell.alignment.name)
                                            if (cell.colSpan > 1) put("cs", cell.colSpan)
                                            if (cell.isHeader) put("hdr", true)
                                            cell.bgColorArgb?.let { put("bg", it) }
                                            cell.borderColorArgb?.let { put("bdr", it) }
                                            if (cell.spans.isNotEmpty()) {
                                                val csArr = JSONArray()
                                                for (sp in cell.spans) {
                                                    csArr.put(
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
                                                put("spans", csArr)
                                            }
                                        }
                                    )
                                }
                                rrArr.put(rCellArr)
                            }
                            put("richTableRows", rrArr)
                        }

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

            fun decodeSpansArray(arr: JSONArray?): List<WordTextSpan> {
                if (arr == null) return emptyList()
                val list = mutableListOf<WordTextSpan>()
                for (j in 0 until arr.length()) {
                    val sObj = arr.optJSONObject(j) ?: continue
                    val ffName = if (sObj.has("ff")) sObj.optString("ff") else null
                    val ff = ffName?.let { runCatching { WordFontOption.valueOf(it) }.getOrNull() }
                    list.add(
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
                return list
            }

            val parasArr = root.optJSONArray("paragraphs") ?: JSONArray()
            val paragraphs = mutableListOf<WordParagraph>()
            for (i in 0 until parasArr.length()) {
                val obj = parasArr.optJSONObject(i) ?: continue
                val text = obj.optString("text", "")
                val spans = decodeSpansArray(obj.optJSONArray("spans"))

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

                val richTableRows = if (obj.has("richTableRows")) {
                    val rrArr = obj.optJSONArray("richTableRows")
                    if (rrArr != null) {
                        val rows = mutableListOf<List<WordTableCell>>()
                        for (r in 0 until rrArr.length()) {
                            val rcArr = rrArr.optJSONArray(r) ?: continue
                            val row = mutableListOf<WordTableCell>()
                            for (c in 0 until rcArr.length()) {
                                val cObj = rcArr.optJSONObject(c) ?: continue
                                val cellText = cObj.optString("t", "")
                                val cellSpans = WordSpanTransform.normalizeSpans(
                                    decodeSpansArray(cObj.optJSONArray("spans")),
                                    cellText.length
                                )
                                row.add(
                                    WordTableCell(
                                        text = cellText,
                                        spans = cellSpans,
                                        bgColorArgb = if (cObj.has("bg")) cObj.optInt("bg") else null,
                                        borderColorArgb = if (cObj.has("bdr")) cObj.optInt("bdr") else null,
                                        alignment = runCatching { WordTextAlign.valueOf(cObj.optString("al")) }
                                            .getOrDefault(WordTextAlign.LEFT),
                                        colSpan = cObj.optInt("cs", 1).coerceAtLeast(1),
                                        isHeader = cObj.optBoolean("hdr", false)
                                    )
                                )
                            }
                            rows.add(row)
                        }
                        rows
                    } else null
                } else null

                val tblWeights = if (obj.has("tblW")) {
                    val wArr = obj.optJSONArray("tblW")
                    if (wArr != null) {
                        (0 until wArr.length()).map { idx -> wArr.optDouble(idx, 1.0).toFloat().coerceAtLeast(0.1f) }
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
                        tableRows = tableRows,
                        bgColorArgb = if (obj.has("bg")) obj.optInt("bg") else null,
                        borderColorArgb = if (obj.has("bdr")) obj.optInt("bdr") else null,
                        borderLeftColorArgb = if (obj.has("bdrL")) obj.optInt("bdrL") else null,
                        spaceBeforeDp = if (obj.has("sb")) obj.optDouble("sb").toFloat() else null,
                        spaceAfterDp = if (obj.has("sa")) obj.optDouble("sa").toFloat() else null,
                        richTableRows = richTableRows,
                        tableColumnWeights = tblWeights,
                        tableBorderColorArgb = if (obj.has("tblBdr")) obj.optInt("tblBdr") else null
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

    private data class OoxmlStyleDef(
        val styleId: String,
        val basedOn: String? = null,
        val mappedStyle: WordParagraphStyle? = null,
        val bold: Boolean? = null,
        val italic: Boolean? = null,
        val underline: Boolean? = null,
        val colorArgb: Int? = null,
        val sizeSp: Float? = null,
        val fontOption: WordFontOption? = null,
        val bgColorArgb: Int? = null,
        val borderColorArgb: Int? = null,
        val borderLeftColorArgb: Int? = null,
        val alignment: WordTextAlign? = null,
        val spaceBeforeDp: Float? = null,
        val spaceAfterDp: Float? = null
    )

    fun parseDocxBytes(
        context: Context?,
        docxBytes: ByteArray,
        title: String
    ): WordDocumentData? {
        var documentXml: ByteArray? = null
        var relsXml: ByteArray? = null
        var stylesXml: ByteArray? = null
        var themeXml: ByteArray? = null
        var numberingXml: ByteArray? = null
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
                        name == "word/styles.xml" -> stylesXml = entryBytes
                        name == "word/theme/theme1.xml" -> themeXml = entryBytes
                        name == "word/numbering.xml" -> numberingXml = entryBytes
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
        val themeColors = themeXml?.let { parseDocxThemeColors(it) } ?: emptyMap()
        val styleDefs = stylesXml?.let { parseDocxStyles(it, themeColors) } ?: emptyMap()
        val numListTypes = numberingXml?.let { parseDocxNumbering(it) } ?: emptyMap()

        // Persist embedded media into app filesDir/word_media so Word Studio & PDF export can render them
        val relIdToLocalImage = mutableMapOf<String, Pair<String, Float>>()
        if (context != null && relMap.isNotEmpty() && mediaEntries.isNotEmpty()) {
            val mediaDir = File(context.filesDir, "word_media").apply { mkdirs() }
            for ((rId, target) in relMap) {
                val cleanTarget = target.trimStart('/').removePrefix("../")
                val normalizedKey = when {
                    mediaEntries.containsKey(cleanTarget) -> cleanTarget
                    mediaEntries.containsKey("word/$cleanTarget") -> "word/$cleanTarget"
                    else -> mediaEntries.keys.firstOrNull { it.endsWith("/${cleanTarget.substringAfterLast('/')}") } ?: continue
                }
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

        return parseDocumentXml(
            xmlBytes = docBytes,
            title = title,
            relIdToLocalImage = relIdToLocalImage,
            themeColors = themeColors,
            styleDefs = styleDefs,
            numListTypes = numListTypes
        )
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

    private fun parserAttr(parser: XmlPullParser, name: String): String? {
        for (i in 0 until parser.attributeCount) {
            val aName = parser.getAttributeName(i)
            if (aName == name || aName.substringAfter(':') == name.substringAfter(':')) {
                return parser.getAttributeValue(i)
            }
        }
        return null
    }

    private fun applyThemeTintShade(argb: Int, tintHex: String?, shadeHex: String?): Int {
        var r = (argb ushr 16) and 0xFF
        var g = (argb ushr 8) and 0xFF
        var b = argb and 0xFF
        tintHex?.toIntOrNull(16)?.let { tintInt ->
            val factor = tintInt.coerceIn(0, 255) / 255f
            r = (255f - (255f - r) * factor).roundToInt().coerceIn(0, 255)
            g = (255f - (255f - g) * factor).roundToInt().coerceIn(0, 255)
            b = (255f - (255f - b) * factor).roundToInt().coerceIn(0, 255)
        }
        shadeHex?.toIntOrNull(16)?.let { shadeInt ->
            val factor = shadeInt.coerceIn(0, 255) / 255f
            r = (r * factor).roundToInt().coerceIn(0, 255)
            g = (g * factor).roundToInt().coerceIn(0, 255)
            b = (b * factor).roundToInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun resolveOoxmlColorAttr(
        rawHex: String?,
        themeKey: String?,
        tintHex: String?,
        shadeHex: String?,
        themeColors: Map<String, Int>
    ): Int? {
        if (!rawHex.isNullOrBlank() &&
            !rawHex.equals("auto", ignoreCase = true) &&
            !rawHex.equals("none", ignoreCase = true) &&
            !rawHex.equals("transparent", ignoreCase = true)
        ) {
            parseHexRgb(rawHex)?.let { return it }
        }
        if (!themeKey.isNullOrBlank()) {
            val base = themeColors[themeKey.lowercase(Locale.US)] ?: return null
            return applyThemeTintShade(base, tintHex, shadeHex)
        }
        return null
    }

    private fun parseDocxThemeColors(themeBytes: ByteArray): Map<String, Int> {
        val map = mutableMapOf<String, Int>()
        try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            parser.setInput(ByteArrayInputStream(themeBytes), "UTF-8")
            var currentSlot: String? = null
            var inClrScheme = false
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name.substringAfter(':')
                        if (tag == "clrScheme") {
                            inClrScheme = true
                        } else if (inClrScheme && tag in setOf(
                                "dk1", "lt1", "dk2", "lt2",
                                "accent1", "accent2", "accent3", "accent4", "accent5", "accent6",
                                "hlink", "folHlink"
                            )
                        ) {
                            currentSlot = tag.lowercase(Locale.US)
                        } else if (inClrScheme && currentSlot != null && (tag == "srgbClr" || tag == "sysClr")) {
                            val hex = parserAttr(parser, "val")?.takeIf { it.length == 6 }
                                ?: parserAttr(parser, "lastClr")
                            if (!hex.isNullOrBlank()) {
                                parseHexRgb(hex)?.let { argb ->
                                    map[currentSlot!!] = argb
                                    when (currentSlot) {
                                        "dk1" -> map["tx1"] = argb
                                        "lt1" -> map["bg1"] = argb
                                        "dk2" -> map["tx2"] = argb
                                        "lt2" -> map["bg2"] = argb
                                    }
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val tag = parser.name.substringAfter(':')
                        if (tag == "clrScheme") inClrScheme = false
                        else if (tag.lowercase(Locale.US) == currentSlot) currentSlot = null
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
        }
        return map
    }

    private fun parseDocxNumbering(numBytes: ByteArray): Map<String, WordListType> {
        val abstractFmt = mutableMapOf<String, WordListType>()
        val numIdToType = mutableMapOf<String, WordListType>()
        try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            parser.setInput(ByteArrayInputStream(numBytes), "UTF-8")
            var curAbsId: String? = null
            var curNumId: String? = null
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name.substringAfter(':')
                        when (tag) {
                            "abstractNum" -> curAbsId = parserAttr(parser, "abstractNumId")
                            "numFmt" -> if (curAbsId != null && !abstractFmt.containsKey(curAbsId)) {
                                val fmt = parserAttr(parser, "val")?.lowercase(Locale.US).orEmpty()
                                abstractFmt[curAbsId!!] = if (fmt == "bullet" || fmt == "none") {
                                    WordListType.BULLET
                                } else {
                                    WordListType.NUMBERED
                                }
                            }
                            "num" -> curNumId = parserAttr(parser, "numId")
                            "abstractNumId" -> if (curNumId != null) {
                                val absRef = parserAttr(parser, "val")
                                if (absRef != null) {
                                    numIdToType[curNumId!!] = abstractFmt[absRef] ?: WordListType.BULLET
                                }
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        when (parser.name.substringAfter(':')) {
                            "abstractNum" -> curAbsId = null
                            "num" -> curNumId = null
                        }
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
        }
        return numIdToType
    }

    private fun parseDocxStyles(
        stylesBytes: ByteArray,
        themeColors: Map<String, Int>
    ): Map<String, OoxmlStyleDef> {
        val rawMap = mutableMapOf<String, OoxmlStyleDef>()
        try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            parser.setInput(ByteArrayInputStream(stylesBytes), "UTF-8")

            var curStyleId: String? = null
            var basedOn: String? = null
            var sName: String? = null
            var inPPr = false
            var inRPr = false
            var inPBdr = false
            var bold: Boolean? = null
            var italic: Boolean? = null
            var underline: Boolean? = null
            var colorArgb: Int? = null
            var sizeSp: Float? = null
            var fontOpt: WordFontOption? = null
            var bgArgb: Int? = null
            var borderArgb: Int? = null
            var borderLeftArgb: Int? = null
            var align: WordTextAlign? = null
            var sbDp: Float? = null
            var saDp: Float? = null

            fun resetCur() {
                curStyleId = null
                basedOn = null
                sName = null
                inPPr = false
                inRPr = false
                inPBdr = false
                bold = null
                italic = null
                underline = null
                colorArgb = null
                sizeSp = null
                fontOpt = null
                bgArgb = null
                borderArgb = null
                borderLeftArgb = null
                align = null
                sbDp = null
                saDp = null
            }

            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name.substringAfter(':')
                        when (tag) {
                            "docDefaults" -> {
                                resetCur()
                                curStyleId = "__docDefaults__"
                            }
                            "style" -> {
                                resetCur()
                                curStyleId = parserAttr(parser, "styleId")
                            }
                            "name" -> if (curStyleId != null) {
                                sName = parserAttr(parser, "val")
                            }
                            "basedOn" -> if (curStyleId != null) {
                                basedOn = parserAttr(parser, "val")
                            }
                            "pPr", "pPrDefault" -> if (curStyleId != null) inPPr = true
                            "rPr", "rPrDefault" -> if (curStyleId != null) inRPr = true
                            "pBdr" -> if (inPPr) inPBdr = true
                            "left" -> if (inPBdr) {
                                val v = parserAttr(parser, "val")
                                if (!v.equals("none", true) && !v.equals("nil", true)) {
                                    borderLeftArgb = resolveOoxmlColorAttr(
                                        parserAttr(parser, "color"),
                                        parserAttr(parser, "themeColor"),
                                        parserAttr(parser, "themeTint"),
                                        parserAttr(parser, "themeShade"),
                                        themeColors
                                    ) ?: 0xFFCBD5E1.toInt()
                                }
                            }
                            "top", "bottom", "right" -> if (inPBdr) {
                                val v = parserAttr(parser, "val")
                                if (!v.equals("none", true) && !v.equals("nil", true)) {
                                    borderArgb = resolveOoxmlColorAttr(
                                        parserAttr(parser, "color"),
                                        parserAttr(parser, "themeColor"),
                                        parserAttr(parser, "themeTint"),
                                        parserAttr(parser, "themeShade"),
                                        themeColors
                                    ) ?: 0xFFCBD5E1.toInt()
                                }
                            }
                            "shd" -> if (inPPr) {
                                bgArgb = resolveOoxmlColorAttr(
                                    parserAttr(parser, "fill"),
                                    parserAttr(parser, "themeFill"),
                                    parserAttr(parser, "themeFillTint"),
                                    parserAttr(parser, "themeFillShade"),
                                    themeColors
                                )
                            }
                            "jc" -> if (inPPr) align = WordTextAlign.fromOoxml(parserAttr(parser, "val"))
                            "spacing" -> if (inPPr) {
                                parserAttr(parser, "before")?.toIntOrNull()?.let { sbDp = (it / 20f).coerceIn(0f, 36f) }
                                parserAttr(parser, "after")?.toIntOrNull()?.let { saDp = (it / 20f).coerceIn(0f, 36f) }
                            }
                            "b" -> if (inRPr) {
                                val v = parserAttr(parser, "val")?.lowercase()
                                bold = v != "false" && v != "0"
                            }
                            "i" -> if (inRPr) {
                                val v = parserAttr(parser, "val")?.lowercase()
                                italic = v != "false" && v != "0"
                            }
                            "u" -> if (inRPr) {
                                val v = parserAttr(parser, "val")?.lowercase()
                                underline = v != "none" && v != "false" && v != "0"
                            }
                            "color" -> if (inRPr) {
                                colorArgb = resolveOoxmlColorAttr(
                                    parserAttr(parser, "val"),
                                    parserAttr(parser, "themeColor"),
                                    parserAttr(parser, "themeTint"),
                                    parserAttr(parser, "themeShade"),
                                    themeColors
                                )
                            }
                            "sz" -> if (inRPr) {
                                parserAttr(parser, "val")?.toFloatOrNull()?.let { halfPts ->
                                    if (halfPts in 10f..144f) sizeSp = halfPts / 2f
                                }
                            }
                            "rFonts" -> if (inRPr) {
                                val fn = parserAttr(parser, "ascii") ?: parserAttr(parser, "hAnsi") ?: parserAttr(parser, "cs")
                                if (!fn.isNullOrBlank()) fontOpt = WordFontOption.fromOoxmlName(fn)
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        when (parser.name.substringAfter(':')) {
                            "pBdr" -> inPBdr = false
                            "pPr", "pPrDefault" -> inPPr = false
                            "rPr", "rPrDefault" -> inRPr = false
                            "docDefaults", "style" -> {
                                curStyleId?.let { id ->
                                    val mapped = if (id == "__docDefaults__") WordParagraphStyle.NORMAL
                                    else WordParagraphStyle.fromOoxmlStyle(sName ?: id)
                                    rawMap[id] = OoxmlStyleDef(
                                        styleId = id,
                                        basedOn = basedOn,
                                        mappedStyle = mapped,
                                        bold = bold,
                                        italic = italic,
                                        underline = underline,
                                        colorArgb = colorArgb,
                                        sizeSp = sizeSp,
                                        fontOption = fontOpt,
                                        bgColorArgb = bgArgb,
                                        borderColorArgb = borderArgb,
                                        borderLeftColorArgb = borderLeftArgb,
                                        alignment = align,
                                        spaceBeforeDp = sbDp,
                                        spaceAfterDp = saDp
                                    )
                                }
                                resetCur()
                            }
                        }
                    }
                }
                event = parser.next()
            }
        } catch (_: Exception) {
        }

        // Flatten basedOn chain (up to depth 6) so child styles inherit font/color/size/bg cleanly
        val defaults = rawMap["__docDefaults__"]
        val resolved = mutableMapOf<String, OoxmlStyleDef>()
        fun resolveStyle(id: String, depth: Int = 0): OoxmlStyleDef? {
            resolved[id]?.let { return it }
            val raw = rawMap[id] ?: return null
            val parent = if (depth < 6 && raw.basedOn != null) resolveStyle(raw.basedOn, depth + 1) else defaults
            val merged = OoxmlStyleDef(
                styleId = raw.styleId,
                basedOn = raw.basedOn,
                mappedStyle = if (raw.mappedStyle != null && raw.mappedStyle != WordParagraphStyle.NORMAL) {
                    raw.mappedStyle
                } else {
                    parent?.mappedStyle ?: raw.mappedStyle
                },
                bold = raw.bold ?: parent?.bold,
                italic = raw.italic ?: parent?.italic,
                underline = raw.underline ?: parent?.underline,
                colorArgb = raw.colorArgb ?: parent?.colorArgb,
                sizeSp = raw.sizeSp ?: parent?.sizeSp,
                fontOption = raw.fontOption ?: parent?.fontOption,
                bgColorArgb = raw.bgColorArgb ?: parent?.bgColorArgb,
                borderColorArgb = raw.borderColorArgb ?: parent?.borderColorArgb,
                borderLeftColorArgb = raw.borderLeftColorArgb ?: parent?.borderLeftColorArgb,
                alignment = raw.alignment ?: parent?.alignment,
                spaceBeforeDp = raw.spaceBeforeDp ?: parent?.spaceBeforeDp,
                spaceAfterDp = raw.spaceAfterDp ?: parent?.spaceAfterDp
            )
            resolved[id] = merged
            return merged
        }
        for (id in rawMap.keys) {
            resolveStyle(id)
        }
        return resolved
    }

    private fun trimCellWithSpans(
        rawText: String,
        rawSpans: List<WordTextSpan>
    ): Pair<String, List<WordTextSpan>> {
        if (rawText.isEmpty()) return "" to emptyList()
        var startIdx = 0
        while (startIdx < rawText.length && (rawText[startIdx] == '\n' || rawText[startIdx] == '\r')) {
            startIdx++
        }
        var endIdx = rawText.length
        while (endIdx > startIdx && (rawText[endIdx - 1] == '\n' || rawText[endIdx - 1] == '\r' || rawText[endIdx - 1] == ' ')) {
            endIdx--
        }
        if (endIdx <= startIdx) return "" to emptyList()
        val trimmed = rawText.substring(startIdx, endIdx)
        val shifted = rawSpans.mapNotNull { sp ->
            val s = (sp.start - startIdx).coerceIn(0, trimmed.length)
            val e = (sp.end - startIdx).coerceIn(0, trimmed.length)
            if (e > s) sp.copy(start = s, end = e) else null
        }
        return trimmed to WordSpanTransform.normalizeSpans(shifted, trimmed.length)
    }

    private fun parseDocumentXml(
        xmlBytes: ByteArray,
        title: String,
        relIdToLocalImage: Map<String, Pair<String, Float>>,
        themeColors: Map<String, Int> = emptyMap(),
        styleDefs: Map<String, OoxmlStyleDef> = emptyMap(),
        numListTypes: Map<String, WordListType> = emptyMap()
    ): WordDocumentData? {
        return try {
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = false
            val parser = factory.newPullParser()
            parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")

            val docDefaults = styleDefs["__docDefaults__"]
            val paragraphs = mutableListOf<WordParagraph>()
            var dominantFont: WordFontOption? = docDefaults?.fontOption

            // Table parsing state
            var inTable = false
            var inTblPr = false
            var inTblBorders = false
            var inTblGrid = false
            val gridColWidthsTwips = mutableListOf<Float>()
            val firstRowCellWidthsTwips = mutableListOf<Float>()
            var tblBorderColor: Int? = null
            var tblVisibleBorders = 0
            var tblExplicitNoneBorders = 0
            var tblShdColor: Int? = null

            val richTableRows = mutableListOf<MutableList<WordTableCell>>()
            var currentRichRow: MutableList<WordTableCell>? = null
            var inTrPr = false
            var trIsHeader = false

            var inTableCell = false
            var inTcPr = false
            var inTcBorders = false
            var tcBgColor: Int? = null
            var tcBorderColor: Int? = null
            var tcColSpan = 1
            var tcWidthTwips: Float? = null
            val cellText = StringBuilder()
            val cellSpans = mutableListOf<WordTextSpan>()
            var cellAlignment: WordTextAlign? = null

            // Paragraph parsing state (both outside and inside table cells)
            var inParagraph = false
            var inParagraphProps = false
            var inParaPBdr = false
            var inParaRPr = false
            var inNumPr = false
            var inRun = false
            var inRunProps = false
            var inText = false

            var pStyleId: String? = null
            var pStyle = WordParagraphStyle.NORMAL
            var pAlign = WordTextAlign.LEFT
            var pAlignExplicit = false
            var pListType = WordListType.NONE
            var pIndent = 0
            var pLineSpacing = 1.25f
            var pPageBreakBefore = false
            var pImageEmbedId: String? = null
            var pBgColorArgb: Int? = null
            var pBorderColorArgb: Int? = null
            var pBorderLeftColorArgb: Int? = null
            var pBottomBorderColorArgb: Int? = null
            var pBottomBorderVisible = false
            var pBoxBorderCount = 0
            var pSpaceBeforeDp: Float? = null
            var pSpaceAfterDp: Float? = null
            var pDefaultBold: Boolean? = null
            var pDefaultItalic: Boolean? = null
            var pDefaultColor: Int? = docDefaults?.colorArgb
            var pDefaultSizeSp: Float? = docDefaults?.sizeSp
            var pDefaultFont: WordFontOption? = docDefaults?.fontOption

            val pText = StringBuilder()
            val pSpans = mutableListOf<WordTextSpan>()

            // Run style state
            var rBold = false
            var rBoldSet = false
            var rItalic = false
            var rItalicSet = false
            var rUnderline = false
            var rStrike = false
            var rColor: Int? = null
            var rHighlight: Int? = null
            var rSizeSp: Float? = null
            var rFont: WordFontOption? = null
            val rText = StringBuilder()

            fun resetParagraphState() {
                pStyleId = null
                pStyle = WordParagraphStyle.NORMAL
                pAlign = WordTextAlign.LEFT
                pAlignExplicit = false
                pListType = WordListType.NONE
                pIndent = 0
                pLineSpacing = 1.25f
                pPageBreakBefore = false
                pImageEmbedId = null
                pBgColorArgb = null
                pBorderColorArgb = null
                pBorderLeftColorArgb = null
                pBottomBorderColorArgb = null
                pBottomBorderVisible = false
                pBoxBorderCount = 0
                pSpaceBeforeDp = docDefaults?.spaceBeforeDp
                pSpaceAfterDp = docDefaults?.spaceAfterDp
                pDefaultBold = docDefaults?.bold
                pDefaultItalic = docDefaults?.italic
                pDefaultColor = docDefaults?.colorArgb
                pDefaultSizeSp = docDefaults?.sizeSp
                pDefaultFont = docDefaults?.fontOption
                pText.clear()
                pSpans.clear()
                inParagraphProps = false
                inParaPBdr = false
                inParaRPr = false
                inNumPr = false
            }

            fun resetRunState() {
                rBold = false
                rBoldSet = false
                rItalic = false
                rItalicSet = false
                rUnderline = false
                rStrike = false
                rColor = null
                rHighlight = null
                rSizeSp = null
                rFont = null
                rText.clear()
            }

            fun applyNamedStyleToParagraph(styleId: String) {
                pStyleId = styleId
                val def = styleDefs[styleId]
                pStyle = def?.mappedStyle ?: WordParagraphStyle.fromOoxmlStyle(styleId)
                if (def != null) {
                    if (def.bold != null) pDefaultBold = def.bold
                    if (def.italic != null) pDefaultItalic = def.italic
                    if (def.colorArgb != null) pDefaultColor = def.colorArgb
                    if (def.sizeSp != null) pDefaultSizeSp = def.sizeSp
                    if (def.fontOption != null) pDefaultFont = def.fontOption
                    if (def.bgColorArgb != null && pBgColorArgb == null) pBgColorArgb = def.bgColorArgb
                    if (def.borderColorArgb != null && pBorderColorArgb == null) pBorderColorArgb = def.borderColorArgb
                    if (def.borderLeftColorArgb != null && pBorderLeftColorArgb == null) pBorderLeftColorArgb = def.borderLeftColorArgb
                    if (def.alignment != null && !pAlignExplicit) pAlign = def.alignment
                    if (def.spaceBeforeDp != null && pSpaceBeforeDp == null) pSpaceBeforeDp = def.spaceBeforeDp
                    if (def.spaceAfterDp != null && pSpaceAfterDp == null) pSpaceAfterDp = def.spaceAfterDp
                }
            }

            fun attr(name: String): String? = parserAttr(parser, name)

            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name.substringAfter(':')
                        when (tag) {
                            "tbl" -> {
                                inTable = true
                                gridColWidthsTwips.clear()
                                firstRowCellWidthsTwips.clear()
                                tblBorderColor = null
                                tblVisibleBorders = 0
                                tblExplicitNoneBorders = 0
                                tblShdColor = null
                                richTableRows.clear()
                            }
                            "tblPr" -> if (inTable && !inTableCell) inTblPr = true
                            "tblBorders" -> if (inTblPr) inTblBorders = true
                            "tblGrid" -> if (inTable && !inTableCell) inTblGrid = true
                            "gridCol" -> if (inTblGrid) {
                                attr("w")?.toFloatOrNull()?.takeIf { it > 10f }?.let {
                                    gridColWidthsTwips.add(it)
                                }
                            }
                            "tr" -> if (inTable) {
                                currentRichRow = mutableListOf()
                                trIsHeader = false
                            }
                            "trPr" -> if (inTable && !inTableCell) inTrPr = true
                            "tblHeader" -> if (inTrPr) {
                                val v = attr("val")?.lowercase()
                                if (v != "false" && v != "0") trIsHeader = true
                            }
                            "tc" -> if (inTable) {
                                inTableCell = true
                                inTcPr = false
                                inTcBorders = false
                                tcBgColor = null
                                tcBorderColor = null
                                tcColSpan = 1
                                tcWidthTwips = null
                                cellText.clear()
                                cellSpans.clear()
                                cellAlignment = null
                            }
                            "tcPr" -> if (inTableCell && !inParagraph) inTcPr = true
                            "tcBorders" -> if (inTcPr) inTcBorders = true
                            "tcW" -> if (inTcPr) {
                                val wVal = attr("w")?.toFloatOrNull()
                                val wType = attr("type")?.lowercase()
                                if (wVal != null && wVal > 10f && (wType == null || wType == "dxa")) {
                                    tcWidthTwips = wVal
                                }
                            }
                            "gridSpan" -> if (inTcPr) {
                                attr("val")?.toIntOrNull()?.coerceIn(1, 16)?.let { tcColSpan = it }
                            }

                            "top", "bottom", "left", "right", "insideH", "insideV" -> {
                                val bVal = attr("val")?.lowercase()
                                val isHidden = bVal == "none" || bVal == "nil"
                                val bColor = if (!isHidden) {
                                    resolveOoxmlColorAttr(
                                        attr("color"),
                                        attr("themeColor"),
                                        attr("themeTint"),
                                        attr("themeShade"),
                                        themeColors
                                    ) ?: 0xFFCBD5E1.toInt()
                                } else null

                                when {
                                    inTblBorders -> {
                                        if (isHidden) tblExplicitNoneBorders++
                                        else {
                                            tblVisibleBorders++
                                            if (tblBorderColor == null) tblBorderColor = bColor
                                        }
                                    }
                                    inTcBorders -> {
                                        if (!isHidden && tcBorderColor == null) tcBorderColor = bColor
                                    }
                                    inParaPBdr -> {
                                        if (!isHidden && bColor != null) {
                                            pBoxBorderCount++
                                            if (tag == "left") {
                                                pBorderLeftColorArgb = bColor
                                            } else if (tag == "bottom") {
                                                pBottomBorderVisible = true
                                                pBottomBorderColorArgb = bColor
                                                pBorderColorArgb = pBorderColorArgb ?: bColor
                                            } else {
                                                pBorderColorArgb = pBorderColorArgb ?: bColor
                                            }
                                        }
                                    }
                                }
                            }

                            "shd" -> {
                                val shdColor = resolveOoxmlColorAttr(
                                    attr("fill"),
                                    attr("themeFill"),
                                    attr("themeFillTint"),
                                    attr("themeFillShade"),
                                    themeColors
                                )
                                if (shdColor != null) {
                                    when {
                                        inRunProps -> if (rHighlight == null) rHighlight = shdColor
                                        inTcPr -> tcBgColor = shdColor
                                        inTblPr -> tblShdColor = shdColor
                                        inParagraphProps -> pBgColorArgb = shdColor
                                    }
                                }
                            }

                            "p" -> {
                                inParagraph = true
                                resetParagraphState()
                                if (inTableCell && cellText.isNotEmpty()) {
                                    cellText.append("\n")
                                }
                            }
                            "pPr" -> if (inParagraph) inParagraphProps = true
                            "pBdr" -> if (inParagraphProps) inParaPBdr = true
                            "numPr" -> if (inParagraphProps) {
                                inNumPr = true
                                pListType = WordListType.BULLET
                            }
                            "numId" -> if (inNumPr) {
                                val numId = attr("val")
                                if (numId != null && numId != "0") {
                                    pListType = numListTypes[numId] ?: WordListType.BULLET
                                }
                            }
                            "ilvl" -> if (inNumPr) {
                                attr("val")?.toIntOrNull()?.coerceIn(0, 4)?.let { pIndent = it }
                            }
                            "pStyle" -> if (inParagraphProps) {
                                attr("val")?.let { applyNamedStyleToParagraph(it) }
                            }
                            "jc" -> if (inParagraphProps) {
                                pAlign = WordTextAlign.fromOoxml(attr("val"))
                                pAlignExplicit = true
                                if (inTableCell && cellAlignment == null) {
                                    cellAlignment = pAlign
                                }
                            }
                            "ind" -> if (inParagraphProps) {
                                val leftTwips = attr("left")?.toIntOrNull() ?: attr("start")?.toIntOrNull() ?: 0
                                pIndent = (leftTwips / 720).coerceIn(0, 4)
                            }
                            "spacing" -> if (inParagraphProps) {
                                attr("before")?.toIntOrNull()?.let { pSpaceBeforeDp = (it / 20f).coerceIn(0f, 36f) }
                                attr("after")?.toIntOrNull()?.let { pSpaceAfterDp = (it / 20f).coerceIn(0f, 36f) }
                                val line = attr("line")?.toIntOrNull()
                                if (line != null && line in 200..600) {
                                    pLineSpacing = (line / 240f).coerceIn(1.0f, 2.0f)
                                }
                            }
                            "pageBreakBefore" -> if (inParagraphProps) {
                                val v = attr("val")?.lowercase()
                                if (v != "false" && v != "0") pPageBreakBefore = true
                            }
                            "r" -> if (inParagraph) {
                                inRun = true
                                resetRunState()
                            }
                            "rPr" -> when {
                                inRun -> inRunProps = true
                                inParagraphProps -> inParaRPr = true
                            }
                            "rStyle" -> if (inRunProps) {
                                val rStyleDef = attr("val")?.let { styleDefs[it] }
                                if (rStyleDef != null) {
                                    if (rStyleDef.bold == true) { rBold = true; rBoldSet = true }
                                    if (rStyleDef.italic == true) { rItalic = true; rItalicSet = true }
                                    if (rStyleDef.underline == true) rUnderline = true
                                    if (rStyleDef.colorArgb != null) rColor = rStyleDef.colorArgb
                                    if (rStyleDef.sizeSp != null) rSizeSp = rStyleDef.sizeSp
                                    if (rStyleDef.fontOption != null) rFont = rStyleDef.fontOption
                                }
                            }
                            "b" -> if (inRunProps || inParaRPr) {
                                val v = attr("val")?.lowercase()
                                val flag = v != "false" && v != "0"
                                if (inRunProps) {
                                    rBold = flag; rBoldSet = true
                                } else {
                                    pDefaultBold = flag
                                }
                            }
                            "i" -> if (inRunProps || inParaRPr) {
                                val v = attr("val")?.lowercase()
                                val flag = v != "false" && v != "0"
                                if (inRunProps) {
                                    rItalic = flag; rItalicSet = true
                                } else {
                                    pDefaultItalic = flag
                                }
                            }
                            "u" -> if (inRunProps) {
                                val v = attr("val")?.lowercase()
                                rUnderline = v != "none" && v != "false" && v != "0"
                            }
                            "strike", "dstrike" -> if (inRunProps) {
                                val v = attr("val")?.lowercase()
                                rStrike = v != "false" && v != "0"
                            }
                            "color" -> if (inRunProps || inParaRPr) {
                                val col = resolveOoxmlColorAttr(
                                    attr("val"),
                                    attr("themeColor"),
                                    attr("themeTint"),
                                    attr("themeShade"),
                                    themeColors
                                )
                                if (col != null) {
                                    if (inRunProps) rColor = col else pDefaultColor = col
                                }
                            }
                            "highlight" -> if (inRunProps) {
                                parseOoxmlHighlightName(attr("val"))?.let { rHighlight = it }
                            }
                            "sz" -> if (inRunProps || inParaRPr) {
                                val halfPts = attr("val")?.toFloatOrNull()
                                if (halfPts != null && halfPts in 10f..144f) {
                                    val sp = halfPts / 2f
                                    if (inRunProps) rSizeSp = sp else pDefaultSizeSp = sp
                                }
                            }
                            "rFonts" -> if (inRunProps || inParaRPr) {
                                val fontName = attr("ascii") ?: attr("hAnsi") ?: attr("cs")
                                if (!fontName.isNullOrBlank()) {
                                    val opt = WordFontOption.fromOoxmlName(fontName)
                                    if (inRunProps) rFont = opt else pDefaultFont = opt
                                    if (dominantFont == null) dominantFont = opt
                                }
                            }
                            "t", "delText" -> if (inRun || inTableCell) inText = true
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
                            "imagedata" -> if (inParagraph && pImageEmbedId == null) {
                                val embedId = attr("id")
                                if (!embedId.isNullOrBlank()) {
                                    pImageEmbedId = embedId
                                }
                            }
                        }
                    }

                    XmlPullParser.TEXT -> {
                        if (inText) {
                            if (inRun) {
                                rText.append(parser.text)
                            } else if (inTableCell) {
                                cellText.append(parser.text)
                            }
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        val tag = parser.name.substringAfter(':')
                        when (tag) {
                            "t", "delText" -> inText = false
                            "rPr" -> {
                                if (inRunProps) inRunProps = false
                                if (inParaRPr) inParaRPr = false
                            }
                            "pBdr" -> inParaPBdr = false
                            "numPr" -> inNumPr = false
                            "tblBorders" -> inTblBorders = false
                            "tblPr" -> inTblPr = false
                            "tblGrid" -> inTblGrid = false
                            "trPr" -> inTrPr = false
                            "tcBorders" -> inTcBorders = false
                            "tcPr" -> inTcPr = false

                            "r" -> if (inRun) {
                                inRun = false
                                val chunk = rText.toString()
                                val effBold = if (rBoldSet) rBold else (pDefaultBold == true)
                                val effItalic = if (rItalicSet) rItalic else (pDefaultItalic == true)
                                val effColor = rColor ?: pDefaultColor
                                val effSize = rSizeSp ?: pDefaultSizeSp
                                val effFont = rFont ?: pDefaultFont
                                if (chunk.isNotEmpty()) {
                                    if (inTableCell) {
                                        val start = cellText.length
                                        cellText.append(chunk)
                                        val end = cellText.length
                                        val span = WordTextSpan(
                                            start = start,
                                            end = end,
                                            isBold = effBold,
                                            isItalic = effItalic,
                                            isUnderline = rUnderline,
                                            isStrikethrough = rStrike,
                                            colorArgb = effColor,
                                            highlightArgb = rHighlight,
                                            fontSizeSp = effSize,
                                            fontFamily = effFont
                                        )
                                        if (span.hasAnyFormatting()) cellSpans.add(span)
                                    } else if (inParagraph) {
                                        val start = pText.length
                                        pText.append(chunk)
                                        val end = pText.length
                                        val span = WordTextSpan(
                                            start = start,
                                            end = end,
                                            isBold = effBold,
                                            isItalic = effItalic,
                                            isUnderline = rUnderline,
                                            isStrikethrough = rStrike,
                                            colorArgb = effColor,
                                            highlightArgb = rHighlight,
                                            fontSizeSp = effSize,
                                            fontFamily = effFont
                                        )
                                        if (span.hasAnyFormatting()) {
                                            pSpans.add(span)
                                        }
                                    }
                                }
                            }

                            "pPr" -> inParagraphProps = false
                            "p" -> if (inParagraph) {
                                inParagraph = false
                                if (inTableCell) {
                                    // Preserve cell-level paragraph background if cell itself had none
                                    if (tcBgColor == null && pBgColorArgb != null) {
                                        tcBgColor = pBgColorArgb
                                    }
                                } else {
                                    val imgPair = pImageEmbedId?.let { relIdToLocalImage[it] }
                                    val txt = pText.toString()
                                    if (imgPair != null && txt.isEmpty()) {
                                        paragraphs.add(
                                            WordParagraph(
                                                imagePath = imgPair.first,
                                                imageAspectRatio = imgPair.second,
                                                pageBreakBefore = pPageBreakBefore
                                            )
                                        )
                                    } else if (txt.isEmpty() && pBottomBorderVisible && pBgColorArgb == null) {
                                        paragraphs.add(
                                            WordParagraph(
                                                isHorizontalRule = true,
                                                borderColorArgb = pBottomBorderColorArgb,
                                                pageBreakBefore = pPageBreakBefore
                                            )
                                        )
                                    } else {
                                        // Only keep box border when >= 2 sides or explicitly shaded, else left accent stripe
                                        val boxBdr = if (pBoxBorderCount >= 2 || (pBorderColorArgb != null && pBorderLeftColorArgb == null)) {
                                            pBorderColorArgb
                                        } else null
                                        paragraphs.add(
                                            WordParagraph(
                                                text = txt,
                                                spans = WordSpanTransform.normalizeSpans(pSpans, txt.length),
                                                style = pStyle,
                                                alignment = pAlign,
                                                listType = pListType,
                                                indentLevel = pIndent,
                                                lineSpacingMult = pLineSpacing,
                                                pageBreakBefore = pPageBreakBefore,
                                                bgColorArgb = pBgColorArgb,
                                                borderColorArgb = boxBdr,
                                                borderLeftColorArgb = pBorderLeftColorArgb,
                                                spaceBeforeDp = pSpaceBeforeDp,
                                                spaceAfterDp = pSpaceAfterDp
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
                            }

                            "tc" -> if (inTable && inTableCell) {
                                inTableCell = false
                                if (richTableRows.isEmpty() && tcWidthTwips != null) {
                                    firstRowCellWidthsTwips.add(tcWidthTwips!!)
                                }
                                val (cleanTxt, cleanSpans) = trimCellWithSpans(cellText.toString(), cellSpans)
                                val rowIsHdr = trIsHeader || richTableRows.isEmpty()
                                currentRichRow?.add(
                                    WordTableCell(
                                        text = cleanTxt,
                                        spans = cleanSpans,
                                        bgColorArgb = tcBgColor ?: tblShdColor,
                                        borderColorArgb = tcBorderColor,
                                        alignment = cellAlignment ?: WordTextAlign.LEFT,
                                        colSpan = tcColSpan,
                                        isHeader = rowIsHdr
                                    )
                                )
                            }

                            "tr" -> if (inTable) {
                                val row = currentRichRow
                                if (row != null && row.isNotEmpty()) {
                                    richTableRows.add(row)
                                }
                                currentRichRow = null
                            }

                            "tbl" -> if (inTable) {
                                inTable = false
                                if (richTableRows.isNotEmpty()) {
                                    val maxLogicalCols = richTableRows.maxOf { row ->
                                        row.sumOf { it.colSpan.coerceAtLeast(1) }.coerceAtLeast(row.size)
                                    }.coerceAtLeast(1)

                                    val rawWidths = when {
                                        gridColWidthsTwips.isNotEmpty() -> gridColWidthsTwips
                                        firstRowCellWidthsTwips.size == maxLogicalCols -> firstRowCellWidthsTwips
                                        else -> emptyList()
                                    }
                                    val weights = if (rawWidths.size == maxLogicalCols && rawWidths.all { it > 0f }) {
                                        val minW = rawWidths.minOrNull()?.coerceAtLeast(100f) ?: 1000f
                                        rawWidths.map { (it / minW).coerceIn(0.45f, 4.5f) }
                                    } else null

                                    // Keep plain tableRows mirror for backwards compatibility and editing sync
                                    val plainRows = richTableRows.map { r ->
                                        val plainCells = r.map { it.text }
                                        if (plainCells.size < maxLogicalCols && r.sumOf { it.colSpan } < maxLogicalCols) {
                                            plainCells + List(maxLogicalCols - plainCells.size) { "" }
                                        } else plainCells
                                    }
                                    val effTableBorder = if (tblExplicitNoneBorders >= 4 && tblVisibleBorders == 0) {
                                        0 // sentinel for borderless card strips
                                    } else {
                                        tblBorderColor
                                    }

                                    paragraphs.add(
                                        WordParagraph(
                                            tableRows = plainRows,
                                            richTableRows = richTableRows.map { it.toList() },
                                            tableColumnWeights = weights,
                                            tableBorderColorArgb = effTableBorder
                                        )
                                    )
                                }
                                richTableRows.clear()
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

                    // Table block (rich proportional columns, colored cells, styled runs)
                    val richTable = p.effectiveRichTableRows()
                    if (richTable != null && richTable.isNotEmpty()) {
                        append("""<w:tbl><w:tblPr><w:tblW w:w="9000" w:type="dxa"/>""")
                        if (p.tableBorderColorArgb != 0) {
                            val bdrHex = p.tableBorderColorArgb?.let { argbToHexRgb(it) } ?: "CBD5E1"
                            append("""<w:tblBorders>""")
                            append("""<w:top w:val="single" w:sz="6" w:space="0" w:color="$bdrHex"/>""")
                            append("""<w:left w:val="single" w:sz="6" w:space="0" w:color="$bdrHex"/>""")
                            append("""<w:bottom w:val="single" w:sz="6" w:space="0" w:color="$bdrHex"/>""")
                            append("""<w:right w:val="single" w:sz="6" w:space="0" w:color="$bdrHex"/>""")
                            append("""<w:insideH w:val="single" w:sz="4" w:space="0" w:color="$bdrHex"/>""")
                            append("""<w:insideV w:val="single" w:sz="4" w:space="0" w:color="$bdrHex"/>""")
                            append("""</w:tblBorders>""")
                        } else {
                            append("""<w:tblBorders><w:top w:val="none"/><w:left w:val="none"/><w:bottom w:val="none"/><w:right w:val="none"/><w:insideH w:val="none"/><w:insideV w:val="none"/></w:tblBorders>""")
                        }
                        append("""</w:tblPr>""")

                        val colWeights = p.tableColumnWeights?.takeIf { it.isNotEmpty() }
                        if (colWeights != null) {
                            val totalWeight = colWeights.sum().coerceAtLeast(0.1f)
                            append("<w:tblGrid>")
                            colWeights.forEach { w ->
                                val dxa = ((w / totalWeight) * 9000f).roundToInt().coerceAtLeast(450)
                                append("""<w:gridCol w:w="$dxa"/>""")
                            }
                            append("</w:tblGrid>")
                        }

                        for ((rIdx, row) in richTable.withIndex()) {
                            append("<w:tr>")
                            if (row.any { it.isHeader } || rIdx == 0) {
                                append("<w:trPr><w:tblHeader/></w:trPr>")
                            }
                            for (cell in row) {
                                append("<w:tc>")
                                if (cell.bgColorArgb != null || cell.colSpan > 1 || cell.borderColorArgb != null) {
                                    append("<w:tcPr>")
                                    if (cell.colSpan > 1) append("""<w:gridSpan w:val="${cell.colSpan}"/>""")
                                    cell.bgColorArgb?.let { bg ->
                                        append("""<w:shd w:val="clear" w:color="auto" w:fill="${argbToHexRgb(bg)}"/>""")
                                    }
                                    cell.borderColorArgb?.let { cb ->
                                        val hx = argbToHexRgb(cb)
                                        append("""<w:tcBorders><w:top w:val="single" w:sz="6" w:color="$hx"/><w:bottom w:val="single" w:sz="6" w:color="$hx"/><w:left w:val="single" w:sz="6" w:color="$hx"/><w:right w:val="single" w:sz="6" w:color="$hx"/></w:tcBorders>""")
                                    }
                                    append("</w:tcPr>")
                                }

                                // Split cell text across newlines so multi-line cards keep distinct paragraphs & spans
                                val fullCellText = cell.text
                                val cellNormSpans = WordSpanTransform.normalizeSpans(cell.spans, fullCellText.length)
                                val lines = fullCellText.split('\n')
                                var lineOffset = 0
                                for (line in lines) {
                                    val lineStart = lineOffset
                                    val lineEnd = lineStart + line.length
                                    lineOffset = lineEnd + 1 // +1 for '\n'
                                    append("<w:p><w:pPr><w:jc w:val=\"${cell.alignment.ooxmlValue}\"/><w:spacing w:before=\"30\" w:after=\"30\"/></w:pPr>")
                                    if (line.isNotEmpty()) {
                                        val lineSpans = cellNormSpans.mapNotNull { sp ->
                                            val ovS = maxOf(sp.start, lineStart) - lineStart
                                            val ovE = minOf(sp.end, lineEnd) - lineStart
                                            if (ovE > ovS) sp.copy(start = ovS, end = ovE) else null
                                        }
                                        val segs = buildRunSegments(line, WordSpanTransform.normalizeSpans(lineSpans, line.length))
                                        for ((segText, sp) in segs) {
                                            if (segText.isEmpty()) continue
                                            append("<w:r><w:rPr>")
                                            val effFont = sp?.fontFamily ?: data.defaultFont
                                            append("<w:rFonts w:ascii=\"${xmlEscape(effFont.ooxmlName)}\" w:hAnsi=\"${xmlEscape(effFont.ooxmlName)}\"/>")
                                            if (sp?.isBold ?: cell.isHeader) append("<w:b/>")
                                            if (sp?.isItalic == true) append("<w:i/>")
                                            if (sp?.isUnderline == true) append("<w:u w:val=\"single\"/>")
                                            if (sp?.isStrikethrough == true) append("<w:strike/>")
                                            sp?.colorArgb?.let { c -> append("<w:color w:val=\"${argbToHexRgb(c)}\"/>") }
                                            sp?.fontSizeSp?.let { sz ->
                                                val hpt = (sz * 2f).roundToInt().coerceIn(14, 144)
                                                append("<w:sz w:val=\"$hpt\"/><w:szCs w:val=\"$hpt\"/>")
                                            }
                                            append("</w:rPr><w:t xml:space=\"preserve\">${xmlEscape(segText)}</w:t></w:r>")
                                        }
                                    }
                                    append("</w:p>")
                                }
                                append("</w:tc>")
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
                        val hrHex = p.borderColorArgb?.let { argbToHexRgb(it) } ?: "94A3B8"
                        append("<w:p><w:pPr><w:pBdr><w:bottom w:val=\"single\" w:sz=\"8\" w:space=\"4\" w:color=\"$hrHex\"/></w:pBdr></w:pPr></w:p>")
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
                    val sbTwips = ((p.spaceBeforeDp ?: p.style.spaceBeforeDp) * 20f).roundToInt().coerceAtLeast(0)
                    val saTwips = ((p.spaceAfterDp ?: p.style.spaceAfterDp) * 20f).roundToInt().coerceAtLeast(0)
                    append("<w:spacing w:line=\"$lineVal\" w:lineRule=\"auto\" w:before=\"$sbTwips\" w:after=\"$saTwips\"/>")
                    p.bgColorArgb?.let { bg ->
                        append("""<w:shd w:val="clear" w:color="auto" w:fill="${argbToHexRgb(bg)}"/>""")
                    }
                    if (p.borderLeftColorArgb != null || p.borderColorArgb != null || p.style == WordParagraphStyle.QUOTE) {
                        append("<w:pBdr>")
                        val leftHex = p.borderLeftColorArgb?.let { argbToHexRgb(it) }
                            ?: if (p.style == WordParagraphStyle.QUOTE) "2563EB" else p.borderColorArgb?.let { argbToHexRgb(it) }
                        if (leftHex != null) {
                            append("<w:left w:val=\"single\" w:sz=\"18\" w:space=\"10\" w:color=\"$leftHex\"/>")
                        }
                        p.borderColorArgb?.let { box ->
                            val bx = argbToHexRgb(box)
                            append("<w:top w:val=\"single\" w:sz=\"6\" w:space=\"4\" w:color=\"$bx\"/>")
                            append("<w:bottom w:val=\"single\" w:sz=\"6\" w:space=\"4\" w:color=\"$bx\"/>")
                            append("<w:right w:val=\"single\" w:sz=\"6\" w:space=\"4\" w:color=\"$bx\"/>")
                        }
                        append("</w:pBdr>")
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

                    // 3. Rich Table Block (proportional columns, cell colors, styled cell spans)
                    val richTable = p.effectiveRichTableRows()
                    if (richTable != null && richTable.isNotEmpty()) {
                        val logicalCols = richTable.maxOf { row ->
                            row.sumOf { it.colSpan.coerceAtLeast(1) }.coerceAtLeast(row.size)
                        }.coerceAtLeast(1)
                        val weights = p.tableColumnWeights?.takeIf { it.size == logicalCols }
                            ?: List(logicalCols) { 1f }
                        val totalW = weights.sum().coerceAtLeast(0.1f)
                        val colWidths = weights.map { (it / totalW) * baseContentW.toFloat() }
                        val defaultCellBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
                        val cellBorderPaint = Paint(tableBorderPaint).apply {
                            color = p.tableBorderColorArgb?.takeIf { it != 0 } ?: data.paperTheme.subtleLineColorArgb
                        }

                        for ((rIdx, row) in richTable.withIndex()) {
                            var colCursor = 0
                            val cellRects = mutableListOf<Triple<WordTableCell, Float, Float>>()
                            val cellLayouts = mutableListOf<StaticLayout>()
                            for (cell in row) {
                                val spanCols = cell.colSpan.coerceIn(1, (logicalCols - colCursor).coerceAtLeast(1))
                                val cellLeft = marginH + colWidths.take(colCursor).sum()
                                val cellW = colWidths.drop(colCursor).take(spanCols).sum().coerceAtLeast(36f)
                                colCursor += spanCols

                                val darkBg = cell.bgColorArgb?.let { isWordDarkColorArgb(it) } == true
                                val cellBaseColor = if (darkBg) 0xFFFFFFFF.toInt() else data.paperTheme.defaultTextColorArgb
                                val cellBasePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                                    color = cellBaseColor
                                    textSize = 10f
                                    val tf = typefaceCache[data.defaultFont] ?: Typeface.SANS_SERIF
                                    typeface = if (cell.isHeader && cell.spans.none { it.isBold }) {
                                        Typeface.create(tf, Typeface.BOLD)
                                    } else tf
                                }
                                val cssb = SpannableStringBuilder(cell.text)
                                val cellNormSpans = WordSpanTransform.normalizeSpans(cell.spans, cell.text.length)
                                for (sp in cellNormSpans) {
                                    if (sp.isBold && sp.isItalic) {
                                        cssb.setSpan(StyleSpan(Typeface.BOLD_ITALIC), sp.start, sp.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                    } else if (sp.isBold) {
                                        cssb.setSpan(StyleSpan(Typeface.BOLD), sp.start, sp.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                    } else if (sp.isItalic) {
                                        cssb.setSpan(StyleSpan(Typeface.ITALIC), sp.start, sp.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                    }
                                    sp.colorArgb?.let { c ->
                                        val safeC = if (darkBg && isWordDarkColorArgb(c)) 0xFFFFFFFF.toInt() else c
                                        cssb.setSpan(ForegroundColorSpan(safeC), sp.start, sp.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                    }
                                    sp.fontSizeSp?.let { sz ->
                                        cssb.setSpan(AbsoluteSizeSpan((sz * 0.88f).roundToInt().coerceAtLeast(7), false), sp.start, sp.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                                    }
                                }
                                val cAlign = when (cell.alignment) {
                                    WordTextAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
                                    WordTextAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                                    else -> Layout.Alignment.ALIGN_NORMAL
                                }
                                val layout = StaticLayout.Builder.obtain(
                                    cssb, 0, cssb.length, cellBasePaint, (cellW - 14f).toInt().coerceAtLeast(24)
                                ).setAlignment(cAlign).setLineSpacing(0f, 1.15f).build()
                                cellLayouts.add(layout)
                                cellRects.add(Triple(cell, cellLeft, cellW))
                            }

                            val rowH = (cellLayouts.maxOfOrNull { it.height } ?: 14) + 14f
                            if (cursorY + rowH > maxY && cursorY > marginTop + 8f) {
                                finishCurrentPage(isFinal = false)
                            }
                            cellRects.forEachIndexed { idxCell, (cell, cellLeft, cellW) ->
                                val bg = cell.bgColorArgb ?: if (rIdx == 0 && richTable.size > 1 && row.all { it.bgColorArgb == null }) {
                                    tableHeaderBgPaint.color
                                } else null
                                if (bg != null) {
                                    defaultCellBgPaint.color = bg
                                    canvas.drawRect(cellLeft, cursorY, cellLeft + cellW, cursorY + rowH, defaultCellBgPaint)
                                }
                                if (p.tableBorderColorArgb != 0 || cell.borderColorArgb != null) {
                                    cellBorderPaint.color = cell.borderColorArgb
                                        ?: p.tableBorderColorArgb?.takeIf { it != 0 }
                                        ?: data.paperTheme.subtleLineColorArgb
                                    canvas.drawRect(cellLeft, cursorY, cellLeft + cellW, cursorY + rowH, cellBorderPaint)
                                }
                                canvas.save()
                                canvas.translate(cellLeft + 7f, cursorY + 7f)
                                cellLayouts[idxCell].draw(canvas)
                                canvas.restore()
                            }
                            cursorY += rowH
                        }
                        cursorY += 10f
                        continue
                    }

                    // 4. Rich Text Paragraph (handles shaded banners, accented cards & normal copy)
                    cursorY += (p.spaceBeforeDp ?: p.style.spaceBeforeDp) * 0.75f
                    val hasBoxPad = p.bgColorArgb != null || p.borderColorArgb != null || p.borderLeftColorArgb != null
                    val boxPadH = if (hasBoxPad) 10f else 0f
                    val boxPadV = if (hasBoxPad) 7f else 0f
                    val indentPx = (p.indentLevel * 18f) +
                        (if (p.style == WordParagraphStyle.QUOTE) 14f else 0f) +
                        (if (p.listType != WordListType.NONE) 18f else 0f) +
                        boxPadH
                    val availW = (baseContentW - indentPx - boxPadH).toInt().coerceAtLeast(80)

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

                    val darkParaBg = p.bgColorArgb?.let { isWordDarkColorArgb(it) } == true
                    val basePaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                        color = if (darkParaBg) 0xFFFFFFFF.toInt() else data.paperTheme.defaultTextColorArgb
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
                            val safeArgb = if (darkParaBg && isWordDarkColorArgb(argb)) 0xFFFFFFFF.toInt() else argb
                            ssb.setSpan(ForegroundColorSpan(safeArgb), s, e, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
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
                    if (cursorY + sl.height + boxPadV * 2f > maxY && cursorY > marginTop + 12f && sl.height < (maxY - marginTop)) {
                        finishCurrentPage(isFinal = false)
                    }

                    if (hasBoxPad) {
                        val blockH = sl.height + boxPadV * 2f
                        p.bgColorArgb?.let { bg ->
                            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg }
                            canvas.drawRoundRect(
                                marginH, cursorY, pageW - marginH, cursorY + blockH, 4f, 4f, bgPaint
                            )
                        }
                        p.borderColorArgb?.let { bdr ->
                            val bPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = bdr
                                style = Paint.Style.STROKE
                                strokeWidth = 1f
                            }
                            canvas.drawRoundRect(marginH, cursorY, pageW - marginH, cursorY + blockH, 4f, 4f, bPaint)
                        }
                        p.borderLeftColorArgb?.let { lb ->
                            val lPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = lb
                                strokeWidth = 3.5f
                            }
                            canvas.drawLine(marginH + 1.5f, cursorY + 2f, marginH + 1.5f, cursorY + blockH - 2f, lPaint)
                        }
                        cursorY += boxPadV
                    }

                    val startPageCursorY = cursorY
                    for (lineIdx in 0 until sl.lineCount) {
                        val top = sl.getLineTop(lineIdx)
                        val bottom = sl.getLineBottom(lineIdx)
                        val lineH = (bottom - top).toFloat()
                        if (cursorY + lineH > maxY) {
                            finishCurrentPage(isFinal = false)
                        }
                        if (p.style == WordParagraphStyle.CODE && p.bgColorArgb == null) {
                            canvas.drawRect(marginH, cursorY, pageW - marginH, cursorY + lineH, codeBgPaint)
                        }
                        if (p.style == WordParagraphStyle.QUOTE && p.borderLeftColorArgb == null) {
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
                    cursorY += boxPadV + (p.spaceAfterDp ?: p.style.spaceAfterDp) * 0.75f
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
