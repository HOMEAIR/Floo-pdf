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
    FOUNTAIN_PEN("Fountain"),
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
    SELECT("Move")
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

data class StampPayload(
    val label: String,
    val subLabel: String = "",
    val style: StampStyle = StampStyle.APPROVED
) {
    fun encode(): String = "${style.name}\u001F${label.replace("\u001F", " ")}\u001F${subLabel.replace("\u001F", " ")}"

    companion object {
        fun decode(raw: String): StampPayload {
            val parts = raw.split("\u001F")
            if (parts.size < 2) return StampPayload(label = raw.ifBlank { "APPROVED" })
            val st = runCatching { StampStyle.valueOf(parts[0]) }.getOrDefault(StampStyle.APPROVED)
            return StampPayload(
                label = parts[1],
                subLabel = parts.getOrNull(2) ?: "",
                style = st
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
    fun encode(): String {
        val base = String.format(Locale.US, "%.5f,%.5f,%.3f", x, y, pressure)
        return if (kotlin.math.abs(tilt) > 0.005f || kotlin.math.abs(orientation) > 0.005f) {
            String.format(Locale.US, "%s,%.3f,%.3f", base, tilt, orientation)
        } else {
            base
        }
    }

    companion object {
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

        fun encodeList(points: List<NormalizedPoint>): String =
            points.joinToString(";") { it.encode() }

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
