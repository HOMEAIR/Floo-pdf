package com.example.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Locale

enum class DocumentCategory {
    PDF,
    NOTEBOOK,
    IMAGE_PDF,
    DOC_PDF
}

enum class NotebookPaperStyle(val displayName: String, val bgColorHex: Long, val lineColorHex: Long) {
    BLANK_WHITE("Blank White", 0xFFFFFFFF, 0x00000000),
    CREAM_PAPER("Soft Cream", 0xFFFDF8EE, 0x00000000),
    LINED_RULED("Ruled Lines", 0xFFFDFBF7, 0xFFD6CFC2),
    GRID_GRAPH("Architectural Grid", 0xFFFFFFFF, 0xFFE2E8F0),
    DOTTED_MATRIX("Dot Matrix", 0xFFFDFBF7, 0xFFC7B299)
}

enum class AnnotationToolType(val displayName: String) {
    NONE("Read / Pan"),
    PENCIL("Pencil"),
    PEN("Fountain Pen"),
    HIGHLIGHTER("Highlighter"),
    MARKER("Marker"),
    ERASER("Eraser"),
    LINE("Line"),
    ARROW("Arrow"),
    RECTANGLE("Rectangle"),
    CIRCLE("Circle"),
    UNDERLINE("Underline"),
    TEXT("Text Box"),
    STICKY_NOTE("Sticky Note"),
    SELECT("Move / Resize")
}

data class NormalizedPoint(
    val x: Float,
    val y: Float,
    val pressure: Float = 1.0f
) {
    fun encode(): String = String.format(Locale.US, "%.5f,%.5f,%.3f", x, y, pressure)

    companion object {
        fun decode(raw: String): NormalizedPoint? {
            val parts = raw.split(",")
            if (parts.size < 2) return null
            val px = parts[0].toFloatOrNull() ?: return null
            val py = parts[1].toFloatOrNull() ?: return null
            val pr = if (parts.size >= 3) parts[2].toFloatOrNull() ?: 1f else 1f
            return NormalizedPoint(px, py, pr)
        }

        fun encodeList(points: List<NormalizedPoint>): String =
            points.joinToString(";") { it.encode() }

        fun decodeList(encoded: String): List<NormalizedPoint> {
            if (encoded.isBlank()) return emptyList()
            return encoded.split(";").mapNotNull { decode(it) }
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
