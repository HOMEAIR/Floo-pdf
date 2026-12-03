package com.example.editor

import android.graphics.RectF
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.NormalizedPoint
import com.example.core.database.TextEditAlignment
import com.example.core.database.TextEditFontFamily
import com.example.core.database.TextEditPayload
import kotlin.math.max
import kotlin.math.min

/**
 * Multi-modal clipboard items supporting copying any PDF region text, high-resolution cropped PDF/annotation
 * image screenshots, or selected handwriting/strokes/shapes and pasting them onto ANY PDF/Notebook page
 * or into the Word Document Studio.
 */
sealed class FolioClipboardItem {
    abstract val id: String
    abstract val label: String
    abstract val createdAt: Long

    data class AnnotationsClip(
        override val id: String,
        override val label: String,
        val annotations: List<AnnotationEntity>,
        val widthNorm: Float,
        val heightNorm: Float,
        val extractedText: String = "",
        override val createdAt: Long = System.currentTimeMillis()
    ) : FolioClipboardItem()

    data class ImageSnippetClip(
        override val id: String,
        override val label: String,
        val imagePath: String,
        val widthNorm: Float,
        val heightNorm: Float,
        val aspectRatio: Float,
        val extractedText: String = "",
        override val createdAt: Long = System.currentTimeMillis()
    ) : FolioClipboardItem()

    data class TextClip(
        override val id: String,
        override val label: String,
        val text: String,
        override val createdAt: Long = System.currentTimeMillis()
    ) : FolioClipboardItem()
}

object FolioClipboardTransform {

    /**
     * Normalizes copied annotations around their geometric bounding-box center (0.5, 0.5) so they can be
     * translated cleanly onto any target page & any destination point without going out of bounds.
     */
    fun normalizeAnnotationsForClipboard(
        annotations: List<AnnotationEntity>,
        fallbackBoundsNorm: RectF? = null
    ): Triple<List<AnnotationEntity>, Float, Float> {
        if (annotations.isEmpty()) return Triple(emptyList(), 0.25f, 0.15f)
        val raw = computeAnnotationsContentBounds(annotations) ?: fallbackBoundsNorm ?: RectF(0.25f, 0.25f, 0.65f, 0.50f)
        val cx = (raw.left + raw.right) * 0.5f
        val cy = (raw.top + raw.bottom) * 0.5f
        val w = (raw.right - raw.left).coerceIn(0.03f, 0.96f)
        val h = (raw.bottom - raw.top).coerceIn(0.03f, 0.96f)

        val recentered = annotations.map { ann ->
            val pts = ann.getPoints().map { pt ->
                pt.copy(x = 0.5f + (pt.x - cx), y = 0.5f + (pt.y - cy))
            }
            ann.copy(
                id = 0L,
                pointsEncoded = NormalizedPoint.encodeList(pts)
            )
        }
        return Triple(recentered, w, h)
    }

    /**
     * Translates clipboard annotations onto [targetDocId] + [targetPageIndex], centered at [targetCenterNorm]
     * while clamping only if pasting inside a bounded PDF page (when [clampToPage] is true).
     */
    fun buildPastedAnnotations(
        clip: FolioClipboardItem.AnnotationsClip,
        targetDocId: Long,
        targetPageIndex: Int,
        targetCenterNorm: NormalizedPoint,
        clampToPage: Boolean = true
    ): List<AnnotationEntity> {
        val halfW = (clip.widthNorm * 0.5f).coerceIn(0.02f, 0.45f)
        val halfH = (clip.heightNorm * 0.5f).coerceIn(0.02f, 0.45f)
        val safeCx = if (clampToPage) {
            targetCenterNorm.x.coerceIn(halfW + 0.01f, (1f - halfW - 0.01f).coerceAtLeast(halfW + 0.01f))
        } else targetCenterNorm.x
        val safeCy = if (clampToPage) {
            targetCenterNorm.y.coerceIn(halfH + 0.01f, (1f - halfH - 0.01f).coerceAtLeast(halfH + 0.01f))
        } else targetCenterNorm.y

        val now = System.currentTimeMillis()
        return clip.annotations.mapIndexed { idx, ann ->
            val shifted = ann.getPoints().map { pt ->
                val nx = safeCx + (pt.x - 0.5f)
                val ny = safeCy + (pt.y - 0.5f)
                pt.copy(
                    x = if (clampToPage) nx.coerceIn(0.005f, 0.995f) else nx,
                    y = if (clampToPage) ny.coerceIn(0.005f, 0.995f) else ny
                )
            }
            ann.copy(
                id = 0L,
                documentId = targetDocId,
                pageIndex = targetPageIndex,
                pointsEncoded = NormalizedPoint.encodeList(shifted),
                createdAt = now + idx
            )
        }
    }

    /**
     * Builds a 2-point aspect-accurate image overlay STAMP annotation (`IMG:<path>`) whose points[0]..points[1]
     * define exact top-left and bottom-right normalized bounds on the target page!
     */
    fun buildPastedImageAnnotation(
        clip: FolioClipboardItem.ImageSnippetClip,
        targetDocId: Long,
        targetPageIndex: Int,
        targetCenterNorm: NormalizedPoint,
        clampToPage: Boolean = true
    ): AnnotationEntity {
        var drawW = clip.widthNorm.coerceIn(0.12f, 0.88f)
        var drawH = clip.heightNorm.coerceIn(0.06f, 0.85f)
        // Preserve aspect ratio cleanly if user copied a tight area
        if (clip.aspectRatio > 0.05f && drawW > 0.05f) {
            val expectedH = drawW / clip.aspectRatio
            if (expectedH in 0.05f..0.85f && kotlin.math.abs(expectedH - drawH) > 0.08f) {
                drawH = expectedH
            }
        }
        val halfW = drawW * 0.5f
        val halfH = drawH * 0.5f
        val cx = if (clampToPage) targetCenterNorm.x.coerceIn(halfW + 0.01f, (1f - halfW - 0.01f).coerceAtLeast(halfW + 0.01f)) else targetCenterNorm.x
        val cy = if (clampToPage) targetCenterNorm.y.coerceIn(halfH + 0.01f, (1f - halfH - 0.01f).coerceAtLeast(halfH + 0.01f)) else targetCenterNorm.y

        val topLeft = NormalizedPoint(cx - halfW, cy - halfH, 1.0f)
        val bottomRight = NormalizedPoint(cx + halfW, cy + halfH, 1.0f)

        return AnnotationEntity(
            id = 0L,
            documentId = targetDocId,
            pageIndex = targetPageIndex,
            toolType = AnnotationToolType.STAMP.name,
            colorArgb = 0xFF1C1917.toInt(),
            strokeWidth = 2f,
            opacity = 1.0f,
            pointsEncoded = NormalizedPoint.encodeList(listOf(topLeft, bottomRight)),
            textContent = "${TransparentAssetProcessor.IMAGE_PREFIX}${clip.imagePath}",
            scaleFactor = 1.0f,
            createdAt = System.currentTimeMillis()
        )
    }

    fun buildPastedTextAnnotation(
        text: String,
        targetDocId: Long,
        targetPageIndex: Int,
        targetCenterNorm: NormalizedPoint,
        colorArgb: Int = 0xFF111827.toInt(),
        clampToPage: Boolean = true
    ): AnnotationEntity {
        val anchorX = if (clampToPage) (targetCenterNorm.x - 0.16f).coerceIn(0.03f, 0.68f) else targetCenterNorm.x
        val anchorY = if (clampToPage) (targetCenterNorm.y - 0.03f).coerceIn(0.03f, 0.90f) else targetCenterNorm.y
        val hasBangla = text.any { it in '\u0980'..'\u09FF' }
        val payload = TextEditPayload(
            editedText = text.trim(),
            fontFamily = if (hasBangla) TextEditFontFamily.BENGALI_SANS else TextEditFontFamily.ENGLISH_SANS,
            bgColorArgb = 0xFAFFFFFF.toInt(),
            alignment = TextEditAlignment.LEFT,
            widthExpandNorm = 0.06f
        )
        return AnnotationEntity(
            id = 0L,
            documentId = targetDocId,
            pageIndex = targetPageIndex,
            toolType = AnnotationToolType.TEXT.name,
            colorArgb = colorArgb,
            strokeWidth = 2.0f,
            opacity = 1.0f,
            pointsEncoded = NormalizedPoint(anchorX, anchorY, 1.0f).encode(),
            textContent = payload.encode(),
            scaleFactor = 1.05f,
            createdAt = System.currentTimeMillis()
        )
    }

    private fun computeAnnotationsContentBounds(targetAnnotations: List<AnnotationEntity>): RectF? {
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        var found = false
        for (ann in targetAnnotations) {
            val pts = ann.getPoints()
            if (pts.isEmpty()) continue
            found = true
            val is2PtImage = ann.toolType == AnnotationToolType.STAMP.name &&
                pts.size >= 2 &&
                TransparentAssetProcessor.isImageEncoded(ann.textContent)
            val isCentered = !is2PtImage &&
                (ann.toolType == AnnotationToolType.STAMP.name || ann.toolType == AnnotationToolType.SIGNATURE.name)
            val halfW = if (isCentered) 0.16f * ann.scaleFactor else 0f
            val halfH = if (isCentered) 0.08f * ann.scaleFactor else 0f
            val extraW = when (ann.toolType) {
                AnnotationToolType.TEXT.name, AnnotationToolType.TEXT_EDIT.name -> 0.42f * ann.scaleFactor
                AnnotationToolType.STICKY_NOTE.name -> 0.22f * ann.scaleFactor
                else -> 0f
            }
            val extraH = when (ann.toolType) {
                AnnotationToolType.TEXT.name, AnnotationToolType.TEXT_EDIT.name -> 0.05f * ann.scaleFactor
                AnnotationToolType.STICKY_NOTE.name -> 0.11f * ann.scaleFactor
                else -> 0f
            }
            minX = min(minX, pts.minOf { it.x } - halfW)
            maxX = max(maxX, pts.maxOf { it.x } + halfW + extraW)
            minY = min(minY, pts.minOf { it.y } - halfH)
            maxY = max(maxY, pts.maxOf { it.y } + halfH + extraH)
        }
        if (!found) return null
        return RectF(minX, minY, max(maxX, minX + 0.02f), max(maxY, minY + 0.02f))
    }
}
