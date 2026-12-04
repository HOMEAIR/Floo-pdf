package com.example.word

import android.content.Context
import android.graphics.Typeface
import androidx.annotation.FontRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import java.util.concurrent.atomic.AtomicLong

private val wordParagraphIdGen = AtomicLong(1000L)
fun nextWordParagraphId(): Long = wordParagraphIdGen.incrementAndGet()

enum class WordPageSize(
    val displayName: String,
    val widthPt: Float,
    val heightPt: Float
) {
    A4("A4", 595f, 842f),
    LETTER("Letter", 612f, 792f),
    LEGAL("Legal", 612f, 1008f)
}

enum class WordPaperTheme(
    val displayName: String,
    val pageColorArgb: Int,
    val defaultTextColorArgb: Int,
    val subtleLineColorArgb: Int
) {
    WHITE("Pure White", 0xFFFFFFFF.toInt(), 0xFF18181B.toInt(), 0xFFE4E4E7.toInt()),
    WARM_CREAM("Warm Ivory", 0xFFFDF8EE.toInt(), 0xFF27221E.toInt(), 0xFFE6DEC8.toInt()),
    SOFT_SLATE("Soft Slate", 0xFFF1F5F9.toInt(), 0xFF0F172A.toInt(), 0xFFCBD5E1.toInt()),
    NIGHT_INK("Dark Ink", 0xFF161922.toInt(), 0xFFF1F5F9.toInt(), 0xFF2D3343.toInt())
}

enum class WordMarginPreset(
    val displayName: String,
    val horizontalPt: Float,
    val verticalPt: Float
) {
    NARROW("Narrow", 30f, 34f),
    NORMAL("Normal", 54f, 56f),
    WIDE("Wide", 76f, 72f)
}

enum class WordFontOption(
    val displayName: String,
    val ooxmlName: String,
    @FontRes val fontResId: Int
) {
    PLUS_JAKARTA_SANS("Jakarta Sans", "Plus Jakarta Sans", R.font.plus_jakarta_sans),
    POPPINS("Poppins", "Poppins", R.font.poppins),
    LORA("Lora Serif", "Lora", R.font.lora),
    MERRIWEATHER("Merriweather", "Merriweather", R.font.merriweather),
    ROBOTO_SLAB("Roboto Slab", "Roboto Slab", R.font.roboto_slab),
    PLAYFAIR_DISPLAY("Playfair Display", "Playfair Display", R.font.playfair_display),
    JETBRAINS_MONO("JetBrains Mono", "JetBrains Mono", R.font.jetbrains_mono),
    NOTO_SANS_BENGALI("Bangla Sans", "Noto Sans Bengali", R.font.noto_sans_bengali),
    NOTO_SERIF_BENGALI("Bangla Serif", "Noto Serif Bengali", R.font.noto_serif_bengali);

    fun composeFontFamily(): FontFamily = FontFamily(Font(fontResId))

    fun loadTypeface(context: Context): Typeface {
        return runCatching { ResourcesCompat.getFont(context, fontResId) }.getOrNull()
            ?: when (this) {
                LORA, MERRIWEATHER, ROBOTO_SLAB, PLAYFAIR_DISPLAY, NOTO_SERIF_BENGALI -> Typeface.SERIF
                JETBRAINS_MONO -> Typeface.MONOSPACE
                else -> Typeface.SANS_SERIF
            }
    }

    companion object {
        fun fromOoxmlName(name: String?): WordFontOption {
            if (name.isNullOrBlank()) return PLUS_JAKARTA_SANS
            val lower = name.trim().lowercase()
            return entries.firstOrNull {
                it.ooxmlName.lowercase() == lower ||
                    it.displayName.lowercase() == lower ||
                    it.name.lowercase() == lower
            } ?: when {
                lower.contains("bengali") && lower.contains("serif") -> NOTO_SERIF_BENGALI
                lower.contains("bengali") || lower.contains("bangla") || lower.contains("solaiman") || lower.contains("kalpurush") -> NOTO_SANS_BENGALI
                lower.contains("mono") || lower.contains("courier") || lower.contains("consolas") -> JETBRAINS_MONO
                lower.contains("playfair") || lower.contains("garamond") -> PLAYFAIR_DISPLAY
                lower.contains("merriweather") || lower.contains("georgia") -> MERRIWEATHER
                lower.contains("lora") || lower.contains("times") || lower.contains("cambria") -> LORA
                lower.contains("slab") -> ROBOTO_SLAB
                lower.contains("poppins") -> POPPINS
                else -> PLUS_JAKARTA_SANS
            }
        }
    }
}

enum class WordParagraphStyle(
    val displayName: String,
    val ooxmlStyleId: String,
    val defaultSizeSp: Float,
    val defaultBold: Boolean,
    val defaultItalic: Boolean,
    val spaceBeforeDp: Float,
    val spaceAfterDp: Float
) {
    NORMAL("Normal", "Normal", 12.5f, false, false, 0f, 6f),
    TITLE("Title", "Title", 24f, true, false, 4f, 10f),
    SUBTITLE("Subtitle", "Subtitle", 15f, false, true, 0f, 10f),
    H1("Heading 1", "Heading1", 19f, true, false, 12f, 6f),
    H2("Heading 2", "Heading2", 16f, true, false, 10f, 4f),
    H3("Heading 3", "Heading3", 14f, true, false, 8f, 3f),
    QUOTE("Quote", "Quote", 12.5f, false, true, 6f, 8f),
    CODE("Code", "Code", 11f, false, false, 4f, 6f);

    companion object {
        fun fromOoxmlStyle(styleId: String?): WordParagraphStyle {
            if (styleId.isNullOrBlank()) return NORMAL
            val norm = styleId.trim().lowercase().replace(" ", "")
            return entries.firstOrNull { it.ooxmlStyleId.lowercase() == norm } ?: when {
                norm.contains("title") && norm.contains("sub") -> SUBTITLE
                norm.contains("title") -> TITLE
                norm.contains("heading1") || norm == "h1" -> H1
                norm.contains("heading2") || norm == "h2" -> H2
                norm.contains("heading3") || norm == "h3" -> H3
                norm.contains("quote") -> QUOTE
                norm.contains("code") -> CODE
                else -> NORMAL
            }
        }
    }
}

enum class WordTextAlign(val displayName: String, val ooxmlValue: String) {
    LEFT("Left", "left"),
    CENTER("Center", "center"),
    RIGHT("Right", "right"),
    JUSTIFY("Justify", "both");

    companion object {
        fun fromOoxml(value: String?): WordTextAlign = when (value?.lowercase()) {
            "center" -> CENTER
            "right", "end" -> RIGHT
            "both", "distribute", "justify" -> JUSTIFY
            else -> LEFT
        }
    }
}

enum class WordListType(val displayName: String) {
    NONE("None"),
    BULLET("Bullets"),
    NUMBERED("Numbered"),
    CHECKBOX("Checklist")
}

data class WordTextSpan(
    val start: Int,
    val end: Int,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val isUnderline: Boolean = false,
    val isStrikethrough: Boolean = false,
    val colorArgb: Int? = null,
    val highlightArgb: Int? = null,
    val fontSizeSp: Float? = null,
    val fontFamily: WordFontOption? = null
) {
    fun hasAnyFormatting(): Boolean {
        return isBold || isItalic || isUnderline || isStrikethrough ||
            colorArgb != null || highlightArgb != null ||
            fontSizeSp != null || fontFamily != null
    }

    fun sameStyleAs(other: WordTextSpan): Boolean {
        return isBold == other.isBold &&
            isItalic == other.isItalic &&
            isUnderline == other.isUnderline &&
            isStrikethrough == other.isStrikethrough &&
            colorArgb == other.colorArgb &&
            highlightArgb == other.highlightArgb &&
            fontSizeSp == other.fontSizeSp &&
            fontFamily == other.fontFamily
    }
}

fun isWordDarkColorArgb(argb: Int): Boolean {
    val alpha = (argb ushr 24) and 0xFF
    if (alpha < 110) return false
    val r = ((argb ushr 16) and 0xFF) / 255f
    val g = ((argb ushr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val luminance = 0.2126f * r + 0.7152f * g + 0.0722f * b
    return luminance < 0.50f
}

data class WordTableCell(
    val text: String = "",
    val spans: List<WordTextSpan> = emptyList(),
    val bgColorArgb: Int? = null,
    val borderColorArgb: Int? = null,
    val alignment: WordTextAlign = WordTextAlign.LEFT,
    val colSpan: Int = 1,
    val isHeader: Boolean = false
)

data class WordParagraph(
    val id: Long = nextWordParagraphId(),
    val text: String = "",
    val spans: List<WordTextSpan> = emptyList(),
    val style: WordParagraphStyle = WordParagraphStyle.NORMAL,
    val alignment: WordTextAlign = WordTextAlign.LEFT,
    val listType: WordListType = WordListType.NONE,
    val checked: Boolean = false,
    val indentLevel: Int = 0,
    val lineSpacingMult: Float = 1.25f,
    val pageBreakBefore: Boolean = false,
    val isHorizontalRule: Boolean = false,
    val imagePath: String? = null,
    val imageAspectRatio: Float = 1.33f,
    val imageWidthFraction: Float = 0.85f,
    val tableRows: List<List<String>>? = null,
    val bgColorArgb: Int? = null,
    val borderColorArgb: Int? = null,
    val borderLeftColorArgb: Int? = null,
    val spaceBeforeDp: Float? = null,
    val spaceAfterDp: Float? = null,
    val richTableRows: List<List<WordTableCell>>? = null,
    val tableColumnWeights: List<Float>? = null,
    val tableBorderColorArgb: Int? = null
) {
    val isRichTextParagraph: Boolean
        get() = imagePath == null && tableRows == null && richTableRows == null && !isHorizontalRule

    fun effectiveRichTableRows(): List<List<WordTableCell>>? {
        if (richTableRows != null) return richTableRows
        val raw = tableRows ?: return null
        return raw.mapIndexed { rIdx, row ->
            row.map { cellText ->
                WordTableCell(
                    text = cellText,
                    isHeader = (rIdx == 0)
                )
            }
        }
    }
}

data class WordDocumentStats(
    val wordCount: Int,
    val charCount: Int,
    val paragraphCount: Int,
    val estimatedPages: Int
)

data class WordDocumentData(
    val title: String = "Untitled Document",
    val author: String = "Folio Studio",
    val pageSize: WordPageSize = WordPageSize.A4,
    val paperTheme: WordPaperTheme = WordPaperTheme.WHITE,
    val marginPreset: WordMarginPreset = WordMarginPreset.NORMAL,
    val defaultFont: WordFontOption = WordFontOption.PLUS_JAKARTA_SANS,
    val showPageNumbers: Boolean = true,
    val zoomScale: Float = 1.0f,
    val paragraphs: List<WordParagraph> = listOf(WordParagraph(style = WordParagraphStyle.NORMAL))
) {
    fun computeStats(): WordDocumentStats {
        var words = 0
        var chars = 0
        for (p in paragraphs) {
            if (p.text.isNotBlank()) {
                chars += p.text.length
                words += p.text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
            }
            val tableSource = p.effectiveRichTableRows()
            tableSource?.forEach { row ->
                row.forEach { cell ->
                    if (cell.text.isNotBlank()) {
                        chars += cell.text.length
                        words += cell.text.trim().split(Regex("\\s+")).count { it.isNotEmpty() }
                    }
                }
            }
        }
        val manualBreaks = paragraphs.count { it.pageBreakBefore }
        val estFromWords = (words / 320).coerceAtLeast(0) + 1
        val estPages = (estFromWords + manualBreaks).coerceAtLeast(1)
        return WordDocumentStats(
            wordCount = words,
            charCount = chars,
            paragraphCount = paragraphs.size,
            estimatedPages = estPages
        )
    }
}

object WordSpanTransform {

    fun normalizeSpans(spans: List<WordTextSpan>, textLength: Int): List<WordTextSpan> {
        if (textLength <= 0 || spans.isEmpty()) return emptyList()
        val clipped = spans.mapNotNull { span ->
            val s = span.start.coerceIn(0, textLength)
            val e = span.end.coerceIn(0, textLength)
            if (e > s && span.hasAnyFormatting()) span.copy(start = s, end = e) else null
        }
        if (clipped.isEmpty()) return emptyList()

        val boundaries = sortedSetOf<Int>()
        for (sp in clipped) {
            boundaries.add(sp.start)
            boundaries.add(sp.end)
        }
        val pts = boundaries.toList()
        val merged = mutableListOf<WordTextSpan>()
        for (i in 0 until pts.lastIndex) {
            val segStart = pts[i]
            val segEnd = pts[i + 1]
            if (segEnd <= segStart) continue
            val covering = clipped.filter { it.start <= segStart && it.end >= segEnd }
            if (covering.isEmpty()) continue
            val combined = covering.fold(WordTextSpan(segStart, segEnd)) { acc, next ->
                WordTextSpan(
                    start = segStart,
                    end = segEnd,
                    isBold = acc.isBold || next.isBold,
                    isItalic = acc.isItalic || next.isItalic,
                    isUnderline = acc.isUnderline || next.isUnderline,
                    isStrikethrough = acc.isStrikethrough || next.isStrikethrough,
                    colorArgb = next.colorArgb ?: acc.colorArgb,
                    highlightArgb = next.highlightArgb ?: acc.highlightArgb,
                    fontSizeSp = next.fontSizeSp ?: acc.fontSizeSp,
                    fontFamily = next.fontFamily ?: acc.fontFamily
                )
            }
            if (!combined.hasAnyFormatting()) continue
            val prev = merged.lastOrNull()
            if (prev != null && prev.end == combined.start && prev.sameStyleAs(combined)) {
                merged[merged.lastIndex] = prev.copy(end = combined.end)
            } else {
                merged.add(combined)
            }
        }
        return merged
    }

    fun applyFormatToRange(
        currentSpans: List<WordTextSpan>,
        textLength: Int,
        selStart: Int,
        selEnd: Int,
        baseSpan: WordTextSpan = WordTextSpan(0, 0),
        transform: (WordTextSpan) -> WordTextSpan
    ): List<WordTextSpan> {
        if (textLength <= 0) return emptyList()
        val start = selStart.coerceIn(0, textLength)
        val end = selEnd.coerceIn(0, textLength)
        if (end <= start) return normalizeSpans(currentSpans, textLength)

        val normalized = normalizeSpans(currentSpans, textLength)
        val boundaries = sortedSetOf(0, start, end, textLength)
        for (sp in normalized) {
            boundaries.add(sp.start)
            boundaries.add(sp.end)
        }
        val pts = boundaries.toList()
        val out = mutableListOf<WordTextSpan>()
        for (i in 0 until pts.lastIndex) {
            val s = pts[i]
            val e = pts[i + 1]
            if (e <= s) continue
            val existing = normalized.firstOrNull { it.start <= s && it.end >= e }
            val insideSelection = s >= start && e <= end
            val resulting = if (insideSelection) {
                val seed = (existing ?: baseSpan).copy(start = s, end = e)
                transform(seed).copy(start = s, end = e)
            } else {
                existing?.copy(start = s, end = e)
            }
            if (resulting != null && resulting.hasAnyFormatting()) {
                out.add(resulting)
            }
        }
        return normalizeSpans(out, textLength)
    }

    fun spansAfterTextEdit(
        oldText: String,
        newText: String,
        oldSpans: List<WordTextSpan>,
        activeTypingSpan: WordTextSpan?
    ): List<WordTextSpan> {
        if (newText.isEmpty()) return emptyList()
        if (oldText == newText) return normalizeSpans(oldSpans, newText.length)

        var prefix = 0
        val minLen = minOf(oldText.length, newText.length)
        while (prefix < minLen && oldText[prefix] == newText[prefix]) {
            prefix++
        }
        var oldSuffix = oldText.length
        var newSuffix = newText.length
        while (oldSuffix > prefix && newSuffix > prefix && oldText[oldSuffix - 1] == newText[newSuffix - 1]) {
            oldSuffix--
            newSuffix--
        }

        val deletedCount = (oldSuffix - prefix).coerceAtLeast(0)
        val insertedCount = (newSuffix - prefix).coerceAtLeast(0)
        val delta = insertedCount - deletedCount
        val normalizedOld = normalizeSpans(oldSpans, oldText.length)

        val adjusted = mutableListOf<WordTextSpan>()
        for (sp in normalizedOld) {
            val newStart = when {
                sp.start <= prefix -> sp.start
                sp.start >= oldSuffix -> (sp.start + delta).coerceAtLeast(prefix + insertedCount)
                else -> prefix
            }
            val newEnd = when {
                sp.end <= prefix -> sp.end
                sp.end >= oldSuffix -> (sp.end + delta).coerceAtLeast(prefix + insertedCount)
                else -> prefix
            }
            if (newEnd > newStart) {
                adjusted.add(sp.copy(start = newStart, end = newEnd))
            }
        }

        if (insertedCount > 0 && activeTypingSpan != null && activeTypingSpan.hasAnyFormatting()) {
            adjusted.add(
                activeTypingSpan.copy(
                    start = prefix,
                    end = prefix + insertedCount
                )
            )
        }
        return normalizeSpans(adjusted, newText.length)
    }

    fun computeSpanAtCursor(
        paragraph: WordParagraph,
        cursorPos: Int,
        defaultFont: WordFontOption,
        paperTheme: WordPaperTheme
    ): WordTextSpan {
        val len = paragraph.text.length
        val probe = if (len == 0) -1 else (cursorPos - 1).coerceIn(0, len - 1)
        val hit = if (probe >= 0) {
            paragraph.spans.firstOrNull { probe in it.start until it.end }
        } else null
        return WordTextSpan(
            start = 0,
            end = 0,
            isBold = hit?.isBold ?: paragraph.style.defaultBold,
            isItalic = hit?.isItalic ?: paragraph.style.defaultItalic,
            isUnderline = hit?.isUnderline ?: false,
            isStrikethrough = hit?.isStrikethrough ?: false,
            colorArgb = hit?.colorArgb ?: paperTheme.defaultTextColorArgb,
            highlightArgb = hit?.highlightArgb,
            fontSizeSp = hit?.fontSizeSp ?: paragraph.style.defaultSizeSp,
            fontFamily = hit?.fontFamily ?: if (paragraph.style == WordParagraphStyle.CODE) {
                WordFontOption.JETBRAINS_MONO
            } else {
                defaultFont
            }
        )
    }

    fun buildStyledAnnotatedString(
        paragraph: WordParagraph,
        paperTheme: WordPaperTheme,
        defaultFont: WordFontOption,
        searchQuery: String = "",
        zoomScale: Float = 1.0f,
        overrideBaseColorArgb: Int? = null
    ): AnnotatedString {
        val text = paragraph.text
        val baseFont = if (paragraph.style == WordParagraphStyle.CODE) WordFontOption.JETBRAINS_MONO else defaultFont
        val resolvedDefaultColor = overrideBaseColorArgb
            ?: if (paragraph.bgColorArgb != null && isWordDarkColorArgb(paragraph.bgColorArgb)) {
                0xFFFFFFFF.toInt()
            } else {
                paperTheme.defaultTextColorArgb
            }
        val baseColor = when {
            overrideBaseColorArgb != null -> Color(overrideBaseColorArgb)
            paragraph.bgColorArgb != null && isWordDarkColorArgb(paragraph.bgColorArgb) -> Color.White
            paragraph.style == WordParagraphStyle.SUBTITLE || paragraph.style == WordParagraphStyle.QUOTE ->
                Color(resolvedDefaultColor).copy(alpha = 0.78f)
            else -> Color(resolvedDefaultColor)
        }
        return buildAnnotatedString {
            append(text)
            addStyle(
                SpanStyle(
                    fontFamily = baseFont.composeFontFamily(),
                    fontSize = (paragraph.style.defaultSizeSp * zoomScale).sp,
                    fontWeight = if (paragraph.style.defaultBold) FontWeight.Bold else FontWeight.Normal,
                    fontStyle = if (paragraph.style.defaultItalic) FontStyle.Italic else FontStyle.Normal,
                    color = baseColor
                ),
                start = 0,
                end = text.length
            )
            val norm = normalizeSpans(paragraph.spans, text.length)
            for (sp in norm) {
                val deco = when {
                    sp.isUnderline && sp.isStrikethrough -> TextDecoration.combine(
                        listOf(TextDecoration.Underline, TextDecoration.LineThrough)
                    )
                    sp.isUnderline -> TextDecoration.Underline
                    sp.isStrikethrough -> TextDecoration.LineThrough
                    else -> TextDecoration.None
                }
                addStyle(
                    SpanStyle(
                        fontWeight = if (sp.isBold) FontWeight.Bold else null,
                        fontStyle = if (sp.isItalic) FontStyle.Italic else null,
                        textDecoration = deco,
                        color = sp.colorArgb?.let { Color(it) } ?: Color.Unspecified,
                        background = sp.highlightArgb?.let { Color(it) } ?: Color.Unspecified,
                        fontSize = sp.fontSizeSp?.let { (it * zoomScale).sp } ?: androidx.compose.ui.unit.TextUnit.Unspecified,
                        fontFamily = sp.fontFamily?.composeFontFamily()
                    ),
                    start = sp.start,
                    end = sp.end
                )
            }
            if (searchQuery.isNotBlank() && text.isNotEmpty()) {
                var idx = text.indexOf(searchQuery, ignoreCase = true)
                while (idx >= 0) {
                    val end = (idx + searchQuery.length).coerceAtMost(text.length)
                    addStyle(
                        SpanStyle(
                            background = Color(0xFFFFD54F),
                            color = Color(0xFF18181B),
                            fontWeight = FontWeight.Bold
                        ),
                        start = idx,
                        end = end
                    )
                    idx = text.indexOf(searchQuery, startIndex = end.coerceAtLeast(idx + 1), ignoreCase = true)
                }
            }
        }
    }

    fun buildStyledCellAnnotatedString(
        cell: WordTableCell,
        paperTheme: WordPaperTheme,
        defaultFont: WordFontOption,
        searchQuery: String = "",
        zoomScale: Float = 1.0f
    ): AnnotatedString {
        val text = cell.text
        val darkBg = cell.bgColorArgb?.let { isWordDarkColorArgb(it) } == true
        val baseColor = if (darkBg) Color.White else Color(paperTheme.defaultTextColorArgb)
        val hasExplicitBoldSpans = cell.spans.any { it.isBold }
        val defaultWeight = if (cell.isHeader && !hasExplicitBoldSpans) FontWeight.Bold else FontWeight.Normal

        return buildAnnotatedString {
            append(text)
            addStyle(
                SpanStyle(
                    fontFamily = defaultFont.composeFontFamily(),
                    fontSize = (11f * zoomScale).sp,
                    fontWeight = defaultWeight,
                    color = baseColor
                ),
                start = 0,
                end = text.length
            )
            val norm = normalizeSpans(cell.spans, text.length)
            for (sp in norm) {
                val deco = when {
                    sp.isUnderline && sp.isStrikethrough -> TextDecoration.combine(
                        listOf(TextDecoration.Underline, TextDecoration.LineThrough)
                    )
                    sp.isUnderline -> TextDecoration.Underline
                    sp.isStrikethrough -> TextDecoration.LineThrough
                    else -> TextDecoration.None
                }
                val safeSpanColor = sp.colorArgb?.let { c ->
                    // Guard against invisible dark-on-dark if a theme defaulted ink to black on a dark shaded cell
                    if (darkBg && isWordDarkColorArgb(c)) Color.White else Color(c)
                } ?: Color.Unspecified
                addStyle(
                    SpanStyle(
                        fontWeight = if (sp.isBold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (sp.isItalic) FontStyle.Italic else null,
                        textDecoration = deco,
                        color = safeSpanColor,
                        background = sp.highlightArgb?.let { Color(it) } ?: Color.Unspecified,
                        fontSize = sp.fontSizeSp?.let { (it * zoomScale).sp } ?: androidx.compose.ui.unit.TextUnit.Unspecified,
                        fontFamily = sp.fontFamily?.composeFontFamily()
                    ),
                    start = sp.start,
                    end = sp.end
                )
            }
            if (searchQuery.isNotBlank() && text.isNotEmpty()) {
                var idx = text.indexOf(searchQuery, ignoreCase = true)
                while (idx >= 0) {
                    val end = (idx + searchQuery.length).coerceAtMost(text.length)
                    addStyle(
                        SpanStyle(
                            background = Color(0xFFFFD54F),
                            color = Color(0xFF18181B),
                            fontWeight = FontWeight.Bold
                        ),
                        start = idx,
                        end = end
                    )
                    idx = text.indexOf(searchQuery, startIndex = end.coerceAtLeast(idx + 1), ignoreCase = true)
                }
            }
        }
    }
}

val WORD_INK_SWATCHES: List<Color> = listOf(
    Color(0xFF18181B), // Obsidian Black
    Color(0xFF334155), // Slate Ink
    Color(0xFF1D4ED8), // Royal Blue
    Color(0xFF0369A1), // Deep Cyan
    Color(0xFF047857), // Emerald Ink
    Color(0xFFB45309), // Amber Ochre
    Color(0xFFDC2626), // Crimson Red
    Color(0xFF7C3AED), // Violet Ink
    Color(0xFFDB2777), // Magenta
    Color(0xFFF8FAFC)  // Crisp White (for Night Ink)
)

val WORD_HIGHLIGHT_SWATCHES: List<Color?> = listOf(
    null,              // Clear highlight
    Color(0xFFFEF08A), // Canary Yellow
    Color(0xFFBBF7D0), // Mint Green
    Color(0xFFBAE6FD), // Sky Blue
    Color(0xFFFECDD3), // Rose Pink
    Color(0xFFE9D5FF), // Lavender
    Color(0xFFFED7AA)  // Peach Amber
)

enum class WordTemplateKind(
    val displayName: String,
    val subtitle: String,
    val accentHex: Long
) {
    BLANK("Blank Doc", "Clean canvas", 0xFF2563EB),
    REPORT("Pro Report", "Headings & table", 0xFF0EA5E9),
    RESUME("Modern CV", "Executive layout", 0xFF7C3AED),
    MEETING_NOTES("Meeting", "Checklists & notes", 0xFF059669),
    BANGLA_LETTER("বাংলা পত্র", "Bangla typography", 0xFFD97706)
}

object WordDocTemplates {
    fun create(kind: WordTemplateKind): WordDocumentData {
        return when (kind) {
            WordTemplateKind.BLANK -> WordDocumentData(
                title = "Untitled Document",
                paragraphs = listOf(
                    WordParagraph(
                        text = "",
                        style = WordParagraphStyle.NORMAL
                    )
                )
            )

            WordTemplateKind.REPORT -> WordDocumentData(
                title = "Quarterly Executive Report",
                defaultFont = WordFontOption.PLUS_JAKARTA_SANS,
                paragraphs = listOf(
                    WordParagraph(
                        text = "Quarterly Performance & Strategic Brief",
                        style = WordParagraphStyle.TITLE
                    ),
                    WordParagraph(
                        text = "Prepared in Folio Word Studio  •  Executive Summary",
                        style = WordParagraphStyle.SUBTITLE
                    ),
                    WordParagraph(isHorizontalRule = true),
                    WordParagraph(
                        text = "1. Key Highlights",
                        style = WordParagraphStyle.H1
                    ),
                    WordParagraph(
                        text = "Revenue momentum accelerated across core mobile workflows with stronger cross-document productivity and rapid PDF-to-Word turnaround.",
                        style = WordParagraphStyle.NORMAL
                    ),
                    WordParagraph(
                        text = "Adopted universal selection and high-precision rendering across portrait and landscape sessions.",
                        style = WordParagraphStyle.NORMAL,
                        listType = WordListType.BULLET
                    ),
                    WordParagraph(
                        text = "Delivered clean OOXML (.docx) interoperability and high-DPI archival PDF export.",
                        style = WordParagraphStyle.NORMAL,
                        listType = WordListType.BULLET
                    ),
                    WordParagraph(
                        text = "2. Departmental Metrics",
                        style = WordParagraphStyle.H2
                    ),
                    WordParagraph(
                        tableRows = listOf(
                            listOf("Metric", "Q3 Actual", "Q4 Target"),
                            listOf("Active Documents", "14,280", "18,500"),
                            listOf("Completion Rate", "94.2%", "97.0%"),
                            listOf("Export Quality", "300 DPI", "Vector PDF")
                        )
                    ),
                    WordParagraph(
                        text = "\"Clarity of typography turns raw notes into lasting decisions.\"",
                        style = WordParagraphStyle.QUOTE
                    )
                )
            )

            WordTemplateKind.RESUME -> WordDocumentData(
                title = "Modern Curriculum Vitae",
                defaultFont = WordFontOption.LORA,
                paragraphs = listOf(
                    WordParagraph(
                        text = "Aarav Rahman",
                        style = WordParagraphStyle.TITLE,
                        alignment = WordTextAlign.CENTER
                    ),
                    WordParagraph(
                        text = "Senior Product Engineer  •  aarav@studio.example  •  Dhaka & Remote",
                        style = WordParagraphStyle.SUBTITLE,
                        alignment = WordTextAlign.CENTER
                    ),
                    WordParagraph(isHorizontalRule = true),
                    WordParagraph(text = "Experience", style = WordParagraphStyle.H1),
                    WordParagraph(
                        text = "Lead Android & Document Systems Architect",
                        style = WordParagraphStyle.H2
                    ),
                    WordParagraph(
                        text = "Designed silky 120Hz ink engines, adaptive multi-pane reading layouts, and OOXML publishing pipelines.",
                        style = WordParagraphStyle.NORMAL,
                        listType = WordListType.BULLET
                    ),
                    WordParagraph(
                        text = "Core Capabilities",
                        style = WordParagraphStyle.H1
                    ),
                    WordParagraph(
                        tableRows = listOf(
                            listOf("Engineering", "Design", "Publishing"),
                            listOf("Kotlin & Compose", "Material 3 Typography", "OOXML & Vector PDF")
                        )
                    )
                )
            )

            WordTemplateKind.MEETING_NOTES -> WordDocumentData(
                title = "Product Sync & Action Items",
                defaultFont = WordFontOption.POPPINS,
                paragraphs = listOf(
                    WordParagraph(text = "Weekly Product Sync", style = WordParagraphStyle.TITLE),
                    WordParagraph(text = "Attendees: Design, Mobile, QA", style = WordParagraphStyle.SUBTITLE),
                    WordParagraph(text = "Agenda Items", style = WordParagraphStyle.H2),
                    WordParagraph(
                        text = "Review PDF region screenshot & cross-page paste workflow",
                        listType = WordListType.NUMBERED
                    ),
                    WordParagraph(
                        text = "Finalize Word Studio font pairing and color palette",
                        listType = WordListType.NUMBERED
                    ),
                    WordParagraph(text = "Action Checklist", style = WordParagraphStyle.H2),
                    WordParagraph(
                        text = "Verify pinch-to-zoom while region box is active",
                        listType = WordListType.CHECKBOX,
                        checked = true
                    ),
                    WordParagraph(
                        text = "Share exported .docx and archival PDF with stakeholders",
                        listType = WordListType.CHECKBOX,
                        checked = false
                    )
                )
            )

            WordTemplateKind.BANGLA_LETTER -> WordDocumentData(
                title = "বাংলা আবেদন ও প্রবন্ধ",
                defaultFont = WordFontOption.NOTO_SERIF_BENGALI,
                paperTheme = WordPaperTheme.WARM_CREAM,
                paragraphs = listOf(
                    WordParagraph(
                        text = "অফিসিয়াল চিঠি ও নথি",
                        style = WordParagraphStyle.TITLE,
                        alignment = WordTextAlign.CENTER
                    ),
                    WordParagraph(
                        text = "তারিখ: আজকের তারিখ  •  বিষয়: জরুরি অনুমোদন প্রসঙ্গে",
                        style = WordParagraphStyle.SUBTITLE
                    ),
                    WordParagraph(isHorizontalRule = true),
                    WordParagraph(
                        text = "মহোদয়,",
                        style = WordParagraphStyle.H3
                    ),
                    WordParagraph(
                        text = "যথাবিহিত সম্মান প্রদর্শন পূর্বক নিবেদন এই যে, ফোলিও ওয়ার্ড স্টুডিওর মাধ্যমে বাংলা ও ইংরেজি ইউনিকোড নথি সুন্দর টাইপোগ্রাফি, রঙ এবং টেবিলসহ সরাসরি সম্পাদনা ও পিডিএফ/ডক্স আকারে সংরক্ষণ করা যায়।",
                        style = WordParagraphStyle.NORMAL,
                        alignment = WordTextAlign.JUSTIFY
                    ),
                    WordParagraph(
                        text = "বিনীত নিবেদক,\nআপনার নাম",
                        style = WordParagraphStyle.NORMAL
                    )
                )
            )
        }
    }
}
