package com.example.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Locale

enum class DocumentCategory {
    PDF,
    NOTEBOOK,
    IMAGE_PDF,
    DOC_PDF,
    WORD_DOC
}

enum class NotebookPaperStyle(val displayName: String, val bgColorHex: Long, val lineColorHex: Long) {
    BLANK_WHITE("Blank White", 0xFFFFFFFF, 0x00000000),
    CREAM_PAPER("Soft Cream", 0xFFFDF8EE, 0x00000000),
    LINED_RULED("Ruled Lines", 0xFFFDFBF7, 0xFFD6CFC2),
    GRID_GRAPH("Grid Graph", 0xFFFFFFFF, 0xFFE2E8F0),
    DOTTED_MATRIX("Dot Matrix", 0xFFFDFBF7, 0xFFC7B299)
}

enum class AnnotationToolType(val displayName: String) {
    NONE("Read"),
    TEXT_EDIT("Edit Text"),
    PEN("Pen"),
    PINPOINT_PEN("Pinpoint"),
    BALLPOINT_PEN("Ballpoint"),
    GEL_PEN("Gel Pen"),
    ROLLERBALL_PEN("Roller"),
    FOUNTAIN_PEN("Fountain"),
    BRUSH_PEN("Brush"),
    PENCIL("Pencil"),
    HIGHLIGHTER("Highlight"),
    MARKER("Marker"),
    ERASER("Eraser"),
    STAMP("Stamp"),
    SIGNATURE("Sign"),
    LINE("Line"),
    ARROW("Arrow"),
    RECTANGLE("Rect"),
    CIRCLE("Circle"),
    UNDERLINE("Underline"),
    TEXT("Add Text"),
    STICKY_NOTE("Note"),
    SELECT("Move");

    val isPenFamilyTool: Boolean
        get() = this == PEN ||
            this == PINPOINT_PEN ||
            this == BALLPOINT_PEN ||
            this == GEL_PEN ||
            this == ROLLERBALL_PEN ||
            this == FOUNTAIN_PEN ||
            this == BRUSH_PEN

    val isFreehandInkTool: Boolean
        get() = isPenFamilyTool ||
            this == PENCIL ||
            this == HIGHLIGHTER ||
            this == MARKER
}

enum class PencilGrade(
    val code: String,
    val displayName: String,
    val alphaMult: Float,
    val widthMult: Float,
    val grainDensity: Float,
    val coreWeight: Float
) {
    H2("2H", "2H Light", 0.44f, 0.72f, 0.62f, 0.52f),
    HB("HB", "HB Crisp", 0.68f, 0.88f, 0.80f, 0.74f),
    B2("2B", "2B Classic", 0.82f, 0.98f, 0.94f, 0.88f),
    B4("4B", "4B Sketch", 0.92f, 1.08f, 1.06f, 0.98f),
    B6("6B", "6B Rich", 1.02f, 1.20f, 1.20f, 1.08f),
    B8("8B", "8B Soft", 1.12f, 1.32f, 1.32f, 1.18f),
    B10("10B", "10B Dark", 1.22f, 1.44f, 1.44f, 1.28f),
    B12("12B", "12B Velvet", 1.32f, 1.56f, 1.58f, 1.38f);

    fun encodeTag(): String = "$PREFIX$name"

    companion object {
        const val PREFIX = "PENCIL_GRADE:"

        fun decodeFromAnnotation(raw: String): PencilGrade {
            val token = raw.split('|').firstOrNull { it.startsWith(PREFIX) } ?: return B2
            val name = token.removePrefix(PREFIX).trim()
            return runCatching { valueOf(name) }.getOrDefault(B2)
        }
    }
}

enum class InkGradientPreset(
    val displayName: String,
    val shortLabel: String,
    val colorsArgb: IntArray
) {
    SUNSET(
        displayName = "Sunset Gold-Rose",
        shortLabel = "Sunset",
        colorsArgb = intArrayOf(0xFFFF6B35.toInt(), 0xFFEC4899.toInt(), 0xFF7C3AED.toInt())
    ),
    OCEAN(
        displayName = "Ocean Cyan-Cobalt",
        shortLabel = "Ocean",
        colorsArgb = intArrayOf(0xFF06B6D4.toInt(), 0xFF2563EB.toInt(), 0xFF4F46E5.toInt())
    ),
    AURORA(
        displayName = "Aurora Emerald",
        shortLabel = "Aurora",
        colorsArgb = intArrayOf(0xFF10B981.toInt(), 0xFF14B8A6.toInt(), 0xFF8B5CF6.toInt())
    ),
    COSMIC(
        displayName = "Cosmic Neon",
        shortLabel = "Cosmic",
        colorsArgb = intArrayOf(0xFFF43F5E.toInt(), 0xFFA855F7.toInt(), 0xFF06B6D4.toInt())
    ),
    EMBER(
        displayName = "Fire Ember",
        shortLabel = "Ember",
        colorsArgb = intArrayOf(0xFFFACC15.toInt(), 0xFFF97316.toInt(), 0xFFDC2626.toInt())
    ),
    RAINBOW(
        displayName = "Royal Rainbow",
        shortLabel = "Rainbow",
        colorsArgb = intArrayOf(
            0xFFEF4444.toInt(),
            0xFFF59E0B.toInt(),
            0xFF10B981.toInt(),
            0xFF3B82F6.toInt(),
            0xFFA855F7.toInt()
        )
    );

    val primaryColorArgb: Int get() = colorsArgb.first()

    companion object {
        const val PREFIX = "GRADIENT:"

        fun fromId(id: String?): InkGradientPreset? {
            if (id.isNullOrBlank()) return null
            return entries.firstOrNull { it.name.equals(id.trim(), ignoreCase = true) }
        }

        fun decodeFromAnnotation(raw: String?): InkGradientPreset? {
            if (raw.isNullOrBlank()) return null
            val token = raw.split('|').firstOrNull { it.startsWith(PREFIX) } ?: return null
            return fromId(token.removePrefix(PREFIX))
        }

        fun encodeAnnotationMeta(pencilGrade: PencilGrade?, gradientId: String?): String {
            val parts = mutableListOf<String>()
            if (pencilGrade != null) parts.add(pencilGrade.encodeTag())
            if (fromId(gradientId) != null) parts.add("$PREFIX${gradientId!!.trim().uppercase(Locale.US)}")
            return parts.joinToString("|")
        }
    }
}

enum class StickyNoteShape(val displayName: String) {
    FOLDED("Folded"),
    ROUNDED("Rounded"),
    RECTANGLE("Square"),
    PILL("Pill"),
    CALLOUT("Callout"),
    CIRCLE("Badge"),
    HEXAGON("Hex")
}

data class StickyNotePayload(
    val text: String,
    val bgColorArgb: Int = 0xFFFEF08A.toInt(),
    val textColorArgb: Int = 0xFF1C1917.toInt(),
    val shape: StickyNoteShape = StickyNoteShape.FOLDED,
    val boxWidthNorm: Float? = null,
    val boxHeightNorm: Float? = null,
    val hasConnector: Boolean = false,
    val anchorXNorm: Float = 0.5f,
    val anchorYNorm: Float = 0.5f,
    val connectorColorArgb: Int = 0xFF2563EB.toInt(),
    val boundLinePreview: String = ""
) {
    fun encode(): String {
        val safeText = text.replace("\u001F", " ")
        val safePreview = boundLinePreview.replace("\u001F", " ").take(80)
        val bw = boxWidthNorm?.let { String.format(Locale.US, "%.4f", it) } ?: ""
        val bh = boxHeightNorm?.let { String.format(Locale.US, "%.4f", it) } ?: ""
        return listOf(
            HEADER,
            bgColorArgb.toString(),
            textColorArgb.toString(),
            shape.name,
            bw,
            bh,
            if (hasConnector) "1" else "0",
            String.format(Locale.US, "%.5f", anchorXNorm),
            String.format(Locale.US, "%.5f", anchorYNorm),
            connectorColorArgb.toString(),
            safePreview,
            safeText
        ).joinToString("\u001F")
    }

    fun computeBoxSizeNorm(scaleFactor: Float): Pair<Float, Float> {
        val scale = scaleFactor.coerceIn(0.45f, 3.2f)
        if (boxWidthNorm != null && boxHeightNorm != null) {
            return (boxWidthNorm.coerceIn(0.055f, 0.55f) * scale) to
                (boxHeightNorm.coerceIn(0.036f, 0.45f) * scale)
        }
        val clean = text.trim()
        if (clean.isEmpty()) return (0.088f * scale) to (0.044f * scale)
        val explicitLines = clean.split('\n')
        val maxLineChars = explicitLines.maxOfOrNull { it.length } ?: clean.length
        val wrappedWidth = when {
            maxLineChars <= 3 -> 0.072f
            maxLineChars <= 8 -> 0.082f + (maxLineChars - 3) * 0.011f
            maxLineChars <= 24 -> 0.137f + (maxLineChars - 8) * 0.007f
            else -> 0.255f
        }
        val estCharsPerLine = ((wrappedWidth - 0.022f) / 0.0086f).toInt().coerceAtLeast(5)
        var totalLines = 0
        for (ln in explicitLines) {
            totalLines += ((ln.length.coerceAtLeast(1) + estCharsPerLine - 1) / estCharsPerLine).coerceAtLeast(1)
        }
        totalLines = totalLines.coerceIn(1, 8)
        val rawH = 0.024f + totalLines * 0.022f
        val extraPad = when (shape) {
            StickyNoteShape.CIRCLE -> 0.022f
            StickyNoteShape.HEXAGON -> 0.014f
            StickyNoteShape.CALLOUT -> 0.010f
            else -> 0f
        }
        val finalW = if (shape == StickyNoteShape.CIRCLE) {
            maxOf(wrappedWidth, rawH + extraPad)
        } else {
            wrappedWidth
        }
        val finalH = if (shape == StickyNoteShape.CIRCLE) {
            finalW * 0.78f
        } else {
            rawH + extraPad
        }
        return (finalW.coerceIn(0.068f, 0.34f) * scale) to
            (finalH.coerceIn(0.040f, 0.28f) * scale)
    }

    companion object {
        private const val HEADER = "SNV2"

        fun isEncoded(raw: String): Boolean = raw.startsWith("$HEADER\u001F")

        fun extractPlainText(raw: String): String =
            if (isEncoded(raw)) decode(raw).text else raw

        fun decode(raw: String, fallbackBgColor: Int = 0xFFFEF08A.toInt()): StickyNotePayload {
            if (!raw.startsWith("$HEADER\u001F")) {
                return StickyNotePayload(
                    text = raw,
                    bgColorArgb = fallbackBgColor.takeIf { it != 0 && it != 0xFFF59E0B.toInt() }
                        ?: 0xFFFEF08A.toInt()
                )
            }
            val p = raw.split("\u001F")
            if (p.size < 12) return StickyNotePayload(text = raw, bgColorArgb = 0xFFFEF08A.toInt())
            val sh = runCatching { StickyNoteShape.valueOf(p[3]) }.getOrDefault(StickyNoteShape.FOLDED)
            return StickyNotePayload(
                text = p.subList(11, p.size).joinToString("\u001F"),
                bgColorArgb = p[1].toIntOrNull() ?: 0xFFFEF08A.toInt(),
                textColorArgb = p[2].toIntOrNull() ?: 0xFF1C1917.toInt(),
                shape = sh,
                boxWidthNorm = p[4].toFloatOrNull(),
                boxHeightNorm = p[5].toFloatOrNull(),
                hasConnector = p[6] == "1",
                anchorXNorm = p[7].toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.5f,
                anchorYNorm = p[8].toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.5f,
                connectorColorArgb = p[9].toIntOrNull() ?: 0xFF2563EB.toInt(),
                boundLinePreview = p[10]
            )
        }
    }
}

enum class TextEditFontFamily(val displayName: String) {
    MATCH_AUTO("Match PDF"),
    BENGALI_SANS("Bangla Sans"),
    BENGALI_SERIF("Bangla Serif"),
    ENGLISH_SERIF("Serif"),
    ENGLISH_SANS("Sans"),
    MONO("Mono")
}

enum class TextEditAlignment(val displayName: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right")
}

data class WordStyleOverride(
    val wordIndex: Int,
    val isBold: Boolean? = null,
    val isItalic: Boolean? = null,
    val sizeScale: Float = 1.0f,
    val inkColorArgb: Int? = null,
    val bgColorArgb: Int? = null
) {
    fun isEmpty(): Boolean =
        isBold == null && isItalic == null && kotlin.math.abs(sizeScale - 1.0f) < 0.02f &&
            inkColorArgb == null && bgColorArgb == null

    fun encode(): String {
        val b = when (isBold) { true -> "1"; false -> "0"; null -> "" }
        val it = when (isItalic) { true -> "1"; false -> "0"; null -> "" }
        val sc = String.format(Locale.US, "%.2f", sizeScale.coerceIn(0.55f, 2.4f))
        val ink = inkColorArgb?.toString() ?: ""
        val bg = bgColorArgb?.toString() ?: ""
        return "$wordIndex:$b:$it:$sc:$ink:$bg"
    }

    companion object {
        fun decode(raw: String): WordStyleOverride? {
            val p = raw.split(":")
            if (p.size < 6) return null
            val idx = p[0].toIntOrNull() ?: return null
            val b = when (p[1]) { "1" -> true; "0" -> false; else -> null }
            val it = when (p[2]) { "1" -> true; "0" -> false; else -> null }
            val sc = p[3].toFloatOrNull()?.coerceIn(0.55f, 2.4f) ?: 1.0f
            val ink = p[4].toIntOrNull()
            val bg = p[5].toIntOrNull()
            return WordStyleOverride(idx, b, it, sc, ink, bg).takeUnless { it.isEmpty() }
        }

        fun encodeList(list: List<WordStyleOverride>): String =
            list.filter { !it.isEmpty() }.joinToString(";") { it.encode() }

        fun decodeList(raw: String): List<WordStyleOverride> {
            if (raw.isBlank()) return emptyList()
            return raw.split(";").mapNotNull { decode(it) }
        }
    }
}

data class TextEditPayload(
    val editedText: String,
    val fontFamily: TextEditFontFamily = TextEditFontFamily.MATCH_AUTO,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val bgColorArgb: Int = 0xFFFFFFFF.toInt(),
    val originalFontHint: String = "",
    val alignment: TextEditAlignment = TextEditAlignment.LEFT,
    val isUnderline: Boolean = false,
    val isStrikethrough: Boolean = false,
    val letterSpacingEm: Float = 0f,
    val lineSpacingMult: Float = 1.08f,
    val offsetXNorm: Float = 0f,
    val offsetYNorm: Float = 0f,
    val widthExpandNorm: Float = 0f,
    val bgFeatherPad: Float = 1.0f,
    val highlightColorArgb: Int = 0,
    val wordStyles: List<WordStyleOverride> = emptyList()
) {
    fun encode(): String {
        val safeText = editedText.replace("\u001F", " ")
        val safeHint = originalFontHint.replace("\u001F", " ")
        val encodedWords = WordStyleOverride.encodeList(wordStyles).replace("\u001F", "")
        return listOf(
            "V3",
            fontFamily.name,
            if (isBold) "1" else "0",
            if (isItalic) "1" else "0",
            bgColorArgb.toString(),
            safeHint,
            alignment.name,
            if (isUnderline) "1" else "0",
            if (isStrikethrough) "1" else "0",
            String.format(Locale.US, "%.3f", letterSpacingEm),
            String.format(Locale.US, "%.2f", lineSpacingMult),
            String.format(Locale.US, "%.4f", offsetXNorm),
            String.format(Locale.US, "%.4f", offsetYNorm),
            String.format(Locale.US, "%.4f", widthExpandNorm),
            String.format(Locale.US, "%.2f", bgFeatherPad),
            highlightColorArgb.toString(),
            encodedWords,
            safeText
        ).joinToString("\u001F")
    }

    companion object {
        fun isEncoded(raw: String): Boolean =
            raw.startsWith("V3\u001F") || raw.startsWith("V2\u001F")

        fun extractPlainText(raw: String): String =
            if (isEncoded(raw) || raw.contains("\u001F")) decode(raw).editedText else raw

        fun decode(raw: String): TextEditPayload {
            val parts = raw.split("\u001F")
            if (parts.firstOrNull() == "V3" && parts.size >= 18) {
                val family = runCatching { TextEditFontFamily.valueOf(parts[1]) }
                    .getOrDefault(TextEditFontFamily.MATCH_AUTO)
                val align = runCatching { TextEditAlignment.valueOf(parts[6]) }
                    .getOrDefault(TextEditAlignment.LEFT)
                return TextEditPayload(
                    editedText = parts.subList(17, parts.size).joinToString("\u001F"),
                    fontFamily = family,
                    isBold = parts[2] == "1",
                    isItalic = parts[3] == "1",
                    bgColorArgb = parts[4].toIntOrNull() ?: 0xFFFFFFFF.toInt(),
                    originalFontHint = parts[5],
                    alignment = align,
                    isUnderline = parts[7] == "1",
                    isStrikethrough = parts[8] == "1",
                    letterSpacingEm = parts[9].toFloatOrNull()?.coerceIn(-0.08f, 0.30f) ?: 0f,
                    lineSpacingMult = parts[10].toFloatOrNull()?.coerceIn(0.85f, 1.80f) ?: 1.08f,
                    offsetXNorm = parts[11].toFloatOrNull()?.coerceIn(-0.12f, 0.12f) ?: 0f,
                    offsetYNorm = parts[12].toFloatOrNull()?.coerceIn(-0.12f, 0.12f) ?: 0f,
                    widthExpandNorm = parts[13].toFloatOrNull()?.coerceIn(-0.15f, 0.45f) ?: 0f,
                    bgFeatherPad = parts[14].toFloatOrNull()?.coerceIn(0.4f, 2.5f) ?: 1.0f,
                    highlightColorArgb = parts[15].toIntOrNull() ?: 0,
                    wordStyles = WordStyleOverride.decodeList(parts[16])
                )
            }
            if (parts.firstOrNull() == "V2" && parts.size >= 16) {
                val family = runCatching { TextEditFontFamily.valueOf(parts[1]) }
                    .getOrDefault(TextEditFontFamily.MATCH_AUTO)
                val align = runCatching { TextEditAlignment.valueOf(parts[6]) }
                    .getOrDefault(TextEditAlignment.LEFT)
                return TextEditPayload(
                    editedText = parts.subList(15, parts.size).joinToString("\u001F"),
                    fontFamily = family,
                    isBold = parts[2] == "1",
                    isItalic = parts[3] == "1",
                    bgColorArgb = parts[4].toIntOrNull() ?: 0xFFFFFFFF.toInt(),
                    originalFontHint = parts[5],
                    alignment = align,
                    isUnderline = parts[7] == "1",
                    isStrikethrough = parts[8] == "1",
                    letterSpacingEm = parts[9].toFloatOrNull()?.coerceIn(-0.08f, 0.30f) ?: 0f,
                    lineSpacingMult = parts[10].toFloatOrNull()?.coerceIn(0.85f, 1.80f) ?: 1.08f,
                    offsetXNorm = parts[11].toFloatOrNull()?.coerceIn(-0.12f, 0.12f) ?: 0f,
                    offsetYNorm = parts[12].toFloatOrNull()?.coerceIn(-0.12f, 0.12f) ?: 0f,
                    widthExpandNorm = parts[13].toFloatOrNull()?.coerceIn(-0.15f, 0.45f) ?: 0f,
                    bgFeatherPad = parts[14].toFloatOrNull()?.coerceIn(0.4f, 2.5f) ?: 1.0f
                )
            }
            if (parts.size < 6) {
                return TextEditPayload(editedText = raw)
            }
            val family = runCatching { TextEditFontFamily.valueOf(parts[0]) }
                .getOrDefault(TextEditFontFamily.MATCH_AUTO)
            return TextEditPayload(
                editedText = parts.subList(5, parts.size).joinToString("\u001F"),
                fontFamily = family,
                isBold = parts[1] == "1",
                isItalic = parts[2] == "1",
                bgColorArgb = parts[3].toIntOrNull() ?: 0xFFFFFFFF.toInt(),
                originalFontHint = parts[4]
            )
        }
    }
}

enum class StampStyle(val displayName: String, val defaultText: String, val defaultColorArgb: Int) {
    APPROVED("Approved", "APPROVED", 0xFF15803D.toInt()),
    CONFIDENTIAL("Confidential", "CONFIDENTIAL", 0xFFDC2626.toInt()),
    DRAFT("Draft", "DRAFT", 0xFFEA580C.toInt()),
    PAID("Paid", "PAID", 0xFF2563EB.toInt()),
    REVIEWED("Reviewed", "REVIEWED", 0xFF7C3AED.toInt()),
    URGENT("Urgent", "URGENT", 0xFFB91C1C.toInt()),
    SIGNED("Signed", "SIGNED", 0xFF0F766E.toInt()),
    CUSTOM("Custom", "VERIFIED", 0xFF1C1917.toInt())
}

enum class StampFrameShape(val displayName: String) {
    RECTANGLE("Classic Box"),
    PILL("Pill Banner"),
    CIRCLE("Round Seal")
}

data class StampPayload(
    val label: String,
    val subLabel: String = "",
    val style: StampStyle = StampStyle.APPROVED,
    val frameShape: StampFrameShape = StampFrameShape.RECTANGLE
) {
    fun encode(): String =
        "${style.name}\u001F${label.replace("\u001F", " ")}\u001F${subLabel.replace("\u001F", " ")}\u001F${frameShape.name}"

    companion object {
        fun decode(raw: String): StampPayload {
            val parts = raw.split("\u001F")
            if (parts.size < 2) return StampPayload(label = raw.ifBlank { "APPROVED" })
            val st = runCatching { StampStyle.valueOf(parts[0]) }.getOrDefault(StampStyle.APPROVED)
            val fs = parts.getOrNull(3)?.let { runCatching { StampFrameShape.valueOf(it) }.getOrNull() }
                ?: StampFrameShape.RECTANGLE
            return StampPayload(
                label = parts[1],
                subLabel = parts.getOrNull(2) ?: "",
                style = st,
                frameShape = fs
            )
        }
    }
}

data class NormalizedPoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1.0f,
    val tilt: Float = 0.0f,
    val orientation: Float = 0.0f
) {
    fun encode(): String = buildString(28) {
        appendFixed(this, x, 100000)
        append(',')
        appendFixed(this, y, 100000)
        append(',')
        appendFixed(this, pressure, 1000)
        if (kotlin.math.abs(tilt) > 0.005f || kotlin.math.abs(orientation) > 0.005f) {
            append(',')
            appendFixed(this, tilt, 1000)
            append(',')
            appendFixed(this, orientation, 1000)
        }
    }

    companion object {
        private fun appendFixed(sb: StringBuilder, value: Float, scale: Int) {
            val scaled = kotlin.math.round(value * scale).toLong()
            val absVal = kotlin.math.abs(scaled)
            if (scaled < 0L) sb.append('-')
            val intPart = absVal / scale
            val fracPart = absVal % scale
            sb.append(intPart)
            sb.append('.')
            var div = scale / 10
            while (div >= 10 && fracPart < div) {
                sb.append('0')
                div /= 10
            }
            sb.append(fracPart)
        }

        fun decode(raw: String): NormalizedPoint? {
            val parts = raw.split(",")
            if (parts.size < 2) return null
            val px = parts[0].toFloatOrNull() ?: return null
            val py = parts[1].toFloatOrNull() ?: return null
            val pr = if (parts.size >= 3) parts[2].toFloatOrNull() ?: 1f else 1f
            val tl = if (parts.size >= 4) parts[3].toFloatOrNull() ?: 0f else 0f
            val or = if (parts.size >= 5) parts[4].toFloatOrNull() ?: 0f else 0f
            return NormalizedPoint(px, py, pr, tl, or)
        }

        fun encodeList(points: List<NormalizedPoint>): String {
            if (points.isEmpty()) return ""
            val sb = StringBuilder(points.size * 24)
            for (i in points.indices) {
                if (i > 0) sb.append(';')
                val p = points[i]
                appendFixed(sb, p.x, 100000)
                sb.append(',')
                appendFixed(sb, p.y, 100000)
                sb.append(',')
                appendFixed(sb, p.pressure, 1000)
                if (kotlin.math.abs(p.tilt) > 0.005f || kotlin.math.abs(p.orientation) > 0.005f) {
                    sb.append(',')
                    appendFixed(sb, p.tilt, 1000)
                    sb.append(',')
                    appendFixed(sb, p.orientation, 1000)
                }
            }
            return sb.toString()
        }

        fun decodeList(encoded: String): List<NormalizedPoint> {
            if (encoded.isBlank()) return emptyList()
            return encoded.split(";").mapNotNull { decode(it) }
        }

        fun encodeMultiStrokes(strokes: List<List<NormalizedPoint>>): String =
            strokes.filter { it.isNotEmpty() }.joinToString("|") { encodeList(it) }

        fun decodeMultiStrokes(encoded: String): List<List<NormalizedPoint>> {
            if (encoded.isBlank()) return emptyList()
            return encoded.split("|").mapNotNull { seg ->
                val list = decodeList(seg)
                list.takeIf { it.isNotEmpty() }
            }
        }
    }
}

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val filePath: String,
    val folderName: String = "Library",
    val pageCount: Int = 1,
    val currentPage: Int = 0,
    val lastOpenedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val fileSizeBytes: Long = 0L,
    val isStarred: Boolean = false,
    val isPasswordProtected: Boolean = false,
    val category: String = DocumentCategory.PDF.name,
    val paperStyle: String = NotebookPaperStyle.CREAM_PAPER.name,
    val isLandscape: Boolean = false,
    val coverColorHex: Long = 0xFFEA580C
) {
    val readingProgress: Float
        get() = if (pageCount <= 1) {
            if (currentPage >= 0) 1f else 0f
        } else {
            ((currentPage + 1).toFloat() / pageCount.toFloat()).coerceIn(0f, 1f)
        }
}

@Entity(
    tableName = "annotations",
    indices = [Index(value = ["documentId", "pageIndex"])]
)
data class AnnotationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val pageIndex: Int,
    val toolType: String,
    val colorArgb: Int,
    val strokeWidth: Float,
    val opacity: Float,
    val pointsEncoded: String,
    val textContent: String = "",
    val scaleFactor: Float = 1.0f,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun getPoints(): List<NormalizedPoint> = NormalizedPoint.decodeList(pointsEncoded)
}

@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["documentId", "pageIndex"])]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val pageIndex: Int,
    val title: String,
    val noteSnippet: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "reading_history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val documentId: Long,
    val documentTitle: String,
    val pageIndex: Int,
    val totalPages: Int,
    val actionLabel: String = "Read",
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_signatures")
data class SavedSignatureEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val strokesEncoded: String,
    val colorArgb: Int,
    val strokeWidth: Float = 4.5f,
    val createdAt: Long = System.currentTimeMillis()
)
