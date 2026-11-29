package com.example.pdf.engine

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.core.content.FileProvider
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.NotebookPaperStyle
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

data class TocItem(
    val title: String,
    val pageIndex: Int,
    val level: Int = 0
)

data class PdfSearchResult(
    val pageIndex: Int,
    val matchCount: Int,
    val snippet: String
)

data class PdfMetadataInfo(
    val title: String,
    val author: String,
    val creator: String,
    val pageCount: Int,
    val fileSizeBytes: Long,
    val isEncrypted: Boolean,
    val filePath: String
)

class PdfEngine(private val context: Context) {
    private val renderMutex = Mutex()

    // Memory-aware Bitmap LRU cache (1/6th of available heap in KB)
    private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024).toInt()
    private val cacheSizeKb = (maxMemoryKb / 6).coerceAtLeast(16 * 1024)
    private val bitmapCache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return value.byteCount / 1024
        }
    }

    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    fun clearCacheForFile(filePath: String) {
        val snapshot = bitmapCache.snapshot()
        for (key in snapshot.keys) {
            if (key.startsWith(filePath)) {
                bitmapCache.remove(key)
            }
        }
    }

    /**
     * Imports an external content:// or file:// Uri into internal app storage so it remains
     * accessible offline, supports annotations, and survives permission expiry.
     */
    suspend fun importExternalUriToInternalFile(uri: Uri): Pair<File, String>? = withContext(Dispatchers.IO) {
        try {
            val displayName = resolveDisplayName(uri) ?: "Document_${System.currentTimeMillis()}.pdf"
            val sanitizedName = displayName.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim()
            val finalFileName = if (sanitizedName.lowercase().endsWith(".pdf")) {
                sanitizedName
            } else {
                "$sanitizedName.pdf"
            }

            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            var targetFile = File(docsDir, finalFileName)
            if (targetFile.exists()) {
                val base = finalFileName.removeSuffix(".pdf")
                targetFile = File(docsDir, "${base}_${System.currentTimeMillis() % 10000}.pdf")
            }

            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext null

            val cleanTitle = displayName.substringBeforeLast(".")
            Pair(targetFile, cleanTitle)
        } catch (e: Exception) {
            null
        }
    }

    fun resolveDisplayName(uri: Uri): String? {
        if (uri.scheme == "content") {
            try {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return cursor.getString(idx)
                    }
                }
            } catch (_: Exception) {
            }
        }
        return uri.lastPathSegment?.substringAfterLast("/")
    }

    suspend fun isPdfPasswordProtected(file: File): Boolean = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext false
        try {
            PDDocument.load(file).use { doc ->
                false
            }
        } catch (e: Exception) {
            val msg = e.message?.lowercase() ?: ""
            msg.contains("password") || msg.contains("decrypt") || msg.contains("encrypted")
        }
    }

    suspend fun unlockPdfToTempOrInPlace(file: File, password: String, overwriteInPlace: Boolean = false): File? =
        withContext(Dispatchers.IO) {
            try {
                PDDocument.load(file, password).use { doc ->
                    doc.isAllSecurityToBeRemoved = true
                    val out = if (overwriteInPlace) {
                        file
                    } else {
                        val unlockedDir = File(context.cacheDir, "unlocked").apply { mkdirs() }
                        File(unlockedDir, "unlocked_${file.name}")
                    }
                    doc.save(out)
                    clearCacheForFile(file.absolutePath)
                    out
                }
            } catch (_: Exception) {
                null
            }
        }

    suspend fun getPageCount(file: File, password: String? = null): Int = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext 1
        try {
            val doc = if (password != null) PDDocument.load(file, password) else PDDocument.load(file)
            doc.use { return@withContext it.numberOfPages.coerceAtLeast(1) }
        } catch (_: Throwable) {
            try {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        return@withContext renderer.pageCount.coerceAtLeast(1)
                    }
                }
            } catch (_: Throwable) {
                1
            }
        }
    }

    /**
     * Renders a single PDF page to a Bitmap with LruCache support.
     * Supports optional overlay of vector annotations if includeAnnotations is passed.
     */
    suspend fun renderPage(
        filePath: String,
        pageIndex: Int,
        targetWidthPx: Int = 1080,
        annotations: List<AnnotationEntity> = emptyList(),
        useCache: Boolean = true
    ): Bitmap = withContext(Dispatchers.IO) {
        val cacheKey = "$filePath#p$pageIndex#w$targetWidthPx#a${annotations.hashCode()}"
        if (useCache) {
            bitmapCache.get(cacheKey)?.let { cached ->
                if (!cached.isRecycled) return@withContext cached
            }
        }

        renderMutex.withLock {
            if (useCache) {
                bitmapCache.get(cacheKey)?.let { cached ->
                    if (!cached.isRecycled) return@withContext cached
                }
            }

            val file = File(filePath)
            val bitmap = if (file.exists()) {
                try {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            val safeIndex = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                            renderer.openPage(safeIndex).use { page ->
                                val aspect = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                                val w = targetWidthPx.coerceIn(180, 2560)
                                val h = (w * aspect).toInt().coerceIn(180, 3600)
                                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                bmp.eraseColor(Color.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                bmp
                            }
                        }
                    }
                } catch (_: Throwable) {
                    try {
                        PDDocument.load(file).use { doc ->
                            val safeIndex = pageIndex.coerceIn(0, (doc.numberOfPages - 1).coerceAtLeast(0))
                            val boxRenderer = com.tom_roush.pdfbox.rendering.PDFRenderer(doc)
                            val scale = (targetWidthPx.toFloat() / 595f).coerceIn(0.5f, 3.0f)
                            boxRenderer.renderImage(safeIndex, scale, com.tom_roush.pdfbox.rendering.ImageType.ARGB)
                        }
                    } catch (_: Throwable) {
                        createFallbackPageBitmap(targetWidthPx, (targetWidthPx * 1.414f).toInt(), pageIndex)
                    }
                }
            } else {
                createFallbackPageBitmap(targetWidthPx, (targetWidthPx * 1.414f).toInt(), pageIndex)
            }

            if (annotations.isNotEmpty()) {
                val canvas = Canvas(bitmap)
                drawAnnotationsOnAndroidCanvas(canvas, bitmap.width.toFloat(), bitmap.height.toFloat(), annotations)
            }

            if (useCache) {
                bitmapCache.put(cacheKey, bitmap)
            }
            bitmap
        }
    }

    private fun createFallbackPageBitmap(w: Int, h: Int, pageIndex: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#FDFBF7"))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#78716C")
            textSize = w * 0.04f
        }
        canvas.drawText("Page ${pageIndex + 1}", w * 0.42f, h * 0.5f, paint)
        return bmp
    }

    fun drawAnnotationsOnAndroidCanvas(
        canvas: Canvas,
        width: Float,
        height: Float,
        annotations: List<AnnotationEntity>
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }

        for (ann in annotations) {
            val tool = runCatching { AnnotationToolType.valueOf(ann.toolType) }
                .getOrDefault(AnnotationToolType.PEN)
            val points = ann.getPoints()
            if (points.isEmpty()) continue

            val baseAlpha = (ann.opacity.coerceIn(0.08f, 1f) * 255).toInt()
            paint.color = ann.colorArgb
            paint.alpha = baseAlpha
            val scaledStroke = (ann.strokeWidth * (width / 600f) * ann.scaleFactor).coerceAtLeast(1.5f)
            paint.strokeWidth = scaledStroke

            when (tool) {
                AnnotationToolType.PENCIL,
                AnnotationToolType.PEN,
                AnnotationToolType.HIGHLIGHTER,
                AnnotationToolType.MARKER -> {
                    if (tool == AnnotationToolType.HIGHLIGHTER) {
                        paint.strokeCap = Paint.Cap.SQUARE
                        paint.alpha = (ann.opacity.coerceIn(0.15f, 0.55f) * 255).toInt()
                    } else {
                        paint.strokeCap = Paint.Cap.ROUND
                    }
                    if (points.size == 1) {
                        val p = points.first()
                        paint.style = Paint.Style.FILL
                        canvas.drawCircle(p.x * width, p.y * height, scaledStroke / 2f, paint)
                        paint.style = Paint.Style.STROKE
                    } else {
                        val path = Path()
                        path.moveTo(points[0].x * width, points[0].y * height)
                        for (i in 1 until points.size) {
                            val prev = points[i - 1]
                            val curr = points[i]
                            val midX = (prev.x + curr.x) * 0.5f * width
                            val midY = (prev.y + curr.y) * 0.5f * height
                            path.quadTo(prev.x * width, prev.y * height, midX, midY)
                        }
                        val last = points.last()
                        path.lineTo(last.x * width, last.y * height)
                        canvas.drawPath(path, paint)
                    }
                }
                AnnotationToolType.LINE, AnnotationToolType.UNDERLINE -> {
                    val start = points.first()
                    val end = points.last()
                    canvas.drawLine(
                        start.x * width,
                        start.y * height,
                        end.x * width,
                        end.y * height,
                        paint
                    )
                }
                AnnotationToolType.ARROW -> {
                    val start = points.first()
                    val end = points.last()
                    val sx = start.x * width
                    val sy = start.y * height
                    val ex = end.x * width
                    val ey = end.y * height
                    canvas.drawLine(sx, sy, ex, ey, paint)
                    val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
                    val headLen = scaledStroke * 4.2f
                    val a1 = angle - Math.toRadians(28.0)
                    val a2 = angle + Math.toRadians(28.0)
                    canvas.drawLine(
                        ex,
                        ey,
                        (ex - headLen * cos(a1)).toFloat(),
                        (ey - headLen * sin(a1)).toFloat(),
                        paint
                    )
                    canvas.drawLine(
                        ex,
                        ey,
                        (ex - headLen * cos(a2)).toFloat(),
                        (ey - headLen * sin(a2)).toFloat(),
                        paint
                    )
                }
                AnnotationToolType.RECTANGLE -> {
                    val start = points.first()
                    val end = points.last()
                    val left = min(start.x, end.x) * width
                    val top = min(start.y, end.y) * height
                    val right = max(start.x, end.x) * width
                    val bottom = max(start.y, end.y) * height
                    canvas.drawRect(left, top, right, bottom, paint)
                }
                AnnotationToolType.CIRCLE -> {
                    val start = points.first()
                    val end = points.last()
                    val rect = RectF(
                        min(start.x, end.x) * width,
                        min(start.y, end.y) * height,
                        max(start.x, end.x) * width,
                        max(start.y, end.y) * height
                    )
                    canvas.drawOval(rect, paint)
                }
                AnnotationToolType.TEXT -> {
                    val anchor = points.first()
                    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = ann.colorArgb
                        alpha = baseAlpha
                        textSize = (ann.strokeWidth * (width / 550f) * ann.scaleFactor).coerceAtLeast(14f)
                    }
                    val lines = ann.textContent.ifBlank { "Note" }.split("\n")
                    var ty = anchor.y * height
                    for (line in lines) {
                        canvas.drawText(line, anchor.x * width, ty, textPaint)
                        ty += textPaint.textSize * 1.25f
                    }
                }
                AnnotationToolType.STICKY_NOTE -> {
                    val anchor = points.first()
                    val cx = anchor.x * width
                    val cy = anchor.y * height
                    val boxW = width * 0.24f * ann.scaleFactor
                    val boxH = width * 0.14f * ann.scaleFactor
                    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = Color.parseColor("#FEF08A")
                    }
                    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = 2f
                        color = Color.parseColor("#CA8A04")
                    }
                    val rect = RectF(cx, cy, cx + boxW, cy + boxH)
                    canvas.drawRoundRect(rect, 10f, 10f, fillPaint)
                    canvas.drawRoundRect(rect, 10f, 10f, borderPaint)

                    val noteTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.parseColor("#1C1917")
                        textSize = (width * 0.022f * ann.scaleFactor).coerceAtLeast(11f)
                    }
                    val snippet = ann.textContent.take(36)
                    canvas.drawText(snippet, cx + 10f, cy + boxH * 0.55f, noteTextPaint)
                }
                else -> {}
            }
        }
    }

    /**
     * Extracts readable text for a specific 0-indexed page using PDFBox.
     */
    suspend fun extractPageText(filePath: String, pageIndex: Int): String = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) return@withContext ""
        try {
            PDDocument.load(file).use { doc ->
                if (pageIndex < 0 || pageIndex >= doc.numberOfPages) return@withContext ""
                val stripper = PDFTextStripper().apply {
                    startPage = pageIndex + 1
                    endPage = pageIndex + 1
                }
                stripper.getText(doc).trim()
            }
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * Searches across all pages in the PDF and returns matching page snippets.
     */
    suspend fun searchInPdf(filePath: String, query: String): List<PdfSearchResult> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) return@withContext emptyList()
        val file = File(filePath)
        if (!file.exists()) return@withContext emptyList()

        val results = mutableListOf<PdfSearchResult>()
        try {
            PDDocument.load(file).use { doc ->
                val stripper = PDFTextStripper()
                for (pageIdx in 0 until doc.numberOfPages) {
                    stripper.startPage = pageIdx + 1
                    stripper.endPage = pageIdx + 1
                    val pageText = stripper.getText(doc) ?: continue
                    val lowerText = pageText.lowercase()
                    val lowerQ = cleanQuery.lowercase()

                    var count = 0
                    var firstPos = -1
                    var startIdx = 0
                    while (true) {
                        val found = lowerText.indexOf(lowerQ, startIdx)
                        if (found < 0) break
                        if (firstPos < 0) firstPos = found
                        count++
                        startIdx = found + lowerQ.length
                    }

                    if (count > 0) {
                        val snippetStart = (firstPos - 40).coerceAtLeast(0)
                        val snippetEnd = (firstPos + cleanQuery.length + 65).coerceAtMost(pageText.length)
                        val rawSnippet = pageText.substring(snippetStart, snippetEnd)
                            .replace("\n", " ")
                            .replace(Regex("\\s+"), " ")
                            .trim()
                        val formattedSnippet = (if (snippetStart > 0) "…" else "") +
                            rawSnippet +
                            (if (snippetEnd < pageText.length) "…" else "")
                        results.add(
                            PdfSearchResult(
                                pageIndex = pageIdx,
                                matchCount = count,
                                snippet = formattedSnippet
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
        }
        results
    }

    /**
     * Extracts the Table of Contents from the PDF outline or falls back to scanning chapter headings.
     */
    suspend fun extractTableOfContents(filePath: String): List<TocItem> = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) return@withContext emptyList()
        val items = mutableListOf<TocItem>()
        try {
            PDDocument.load(file).use { doc ->
                val outline = doc.documentCatalog.documentOutline
                if (outline != null) {
                    collectOutlineNodes(doc, outline, 0, items)
                }
                if (items.isEmpty()) {
                    // Fallback: scan first lines of each page for chapter/section titles
                    val stripper = PDFTextStripper()
                    for (i in 0 until doc.numberOfPages) {
                        stripper.startPage = i + 1
                        stripper.endPage = i + 1
                        val lines = stripper.getText(doc)
                            .lines()
                            .map { it.trim() }
                            .filter { it.length in 3..80 }
                        val heading = lines.firstOrNull { line ->
                            line.startsWith("Chapter", ignoreCase = true) ||
                                line.startsWith("Section", ignoreCase = true) ||
                                line.startsWith("I.") ||
                                line.startsWith("II.") ||
                                line.startsWith("III.") ||
                                line.startsWith("IV.") ||
                                line.startsWith("V.")
                        } ?: lines.firstOrNull()
                        if (heading != null) {
                            items.add(TocItem(title = heading, pageIndex = i, level = 0))
                        } else {
                            items.add(TocItem(title = "Page ${i + 1}", pageIndex = i, level = 0))
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
        items
    }

    private fun collectOutlineNodes(
        doc: PDDocument,
        node: PDOutlineNode,
        level: Int,
        out: MutableList<TocItem>
    ) {
        var current = node.firstChild
        while (current != null) {
            val pageIndex = try {
                val page = current.findDestinationPage(doc)
                if (page != null) doc.pages.indexOf(page).coerceAtLeast(0) else 0
            } catch (_: Exception) {
                (current.destination as? PDPageDestination)?.retrievePageNumber()?.coerceAtLeast(0) ?: 0
            }
            out.add(TocItem(title = current.title ?: "Section", pageIndex = pageIndex, level = level))
            collectOutlineNodes(doc, current, level + 1, out)
            current = current.nextSibling
        }
    }

    suspend fun getDocumentMetadata(filePath: String): PdfMetadataInfo = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) {
            return@withContext PdfMetadataInfo("Unknown", "Unknown", "Folio PDF", 0, 0L, false, filePath)
        }
        try {
            PDDocument.load(file).use { doc ->
                val info = doc.documentInformation
                PdfMetadataInfo(
                    title = info.title?.takeIf { it.isNotBlank() } ?: file.nameWithoutExtension,
                    author = info.author?.takeIf { it.isNotBlank() } ?: "Editorial Library",
                    creator = info.creator?.takeIf { it.isNotBlank() } ?: "Folio PDF Studio",
                    pageCount = doc.numberOfPages,
                    fileSizeBytes = file.length(),
                    isEncrypted = doc.isEncrypted,
                    filePath = file.absolutePath
                )
            }
        } catch (_: Exception) {
            PdfMetadataInfo(
                title = file.nameWithoutExtension,
                author = "Protected / Standard PDF",
                creator = "Folio PDF",
                pageCount = getPageCount(file),
                fileSizeBytes = file.length(),
                isEncrypted = true,
                filePath = file.absolutePath
            )
        }
    }

    // ==================== ADVANCED PDF MANAGEMENT OPERATIONS ====================

    /**
     * 1. Merge multiple PDFs into a new PDF file.
     */
    suspend fun mergePdfs(sourceFiles: List<File>, outputTitle: String): File? = withContext(Dispatchers.IO) {
        if (sourceFiles.isEmpty()) return@withContext null
        try {
            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val cleanName = outputTitle.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim().ifBlank { "Merged_Document" }
            val outFile = File(docsDir, "${cleanName}_${System.currentTimeMillis() % 10000}.pdf")

            val merger = PDFMergerUtility()
            for (src in sourceFiles) {
                if (src.exists()) merger.addSource(src)
            }
            merger.destinationFileName = outFile.absolutePath
            merger.mergeDocuments(null)
            outFile
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 2. Split / Extract specific 0-indexed pages into a new PDF file.
     */
    suspend fun extractPagesToNewPdf(
        sourceFile: File,
        selectedPageIndices: List<Int>,
        outputTitle: String
    ): File? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || selectedPageIndices.isEmpty()) return@withContext null
        try {
            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val cleanName = outputTitle.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim().ifBlank { "Extracted_PDF" }
            val outFile = File(docsDir, "${cleanName}_${System.currentTimeMillis() % 10000}.pdf")

            PDDocument.load(sourceFile).use { srcDoc ->
                PDDocument().use { newDoc ->
                    for (idx in selectedPageIndices) {
                        if (idx in 0 until srcDoc.numberOfPages) {
                            newDoc.importPage(srcDoc.getPage(idx))
                        }
                    }
                    newDoc.save(outFile)
                }
            }
            outFile
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 3. Rearrange, Rotate, Duplicate, or Delete pages in a PDF.
     * Takes a list of PageInstructions (originalPageIndex, additionalRotationDegrees).
     */
    data class PageTransformSpec(
        val sourcePageIndex: Int,
        val extraRotationDegrees: Int = 0
    )

    suspend fun applyPageTransforms(
        sourceFile: File,
        pageSpecs: List<PageTransformSpec>,
        overwriteOriginal: Boolean,
        newTitleIfCopy: String = "${sourceFile.nameWithoutExtension}_Edited"
    ): File? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || pageSpecs.isEmpty()) return@withContext null
        try {
            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val tempOut = File(docsDir, "tmp_transform_${System.currentTimeMillis()}.pdf")

            PDDocument.load(sourceFile).use { srcDoc ->
                PDDocument().use { dstDoc ->
                    dstDoc.documentInformation = srcDoc.documentInformation
                    for (spec in pageSpecs) {
                        if (spec.sourcePageIndex in 0 until srcDoc.numberOfPages) {
                            val imported = dstDoc.importPage(srcDoc.getPage(spec.sourcePageIndex))
                            val currentRot = imported.rotation
                            imported.rotation = (currentRot + spec.extraRotationDegrees) % 360
                        }
                    }
                    dstDoc.save(tempOut)
                }
            }

            val finalFile = if (overwriteOriginal) {
                tempOut.copyTo(sourceFile, overwrite = true)
                tempOut.delete()
                clearCacheForFile(sourceFile.absolutePath)
                sourceFile
            } else {
                val cleanName = newTitleIfCopy.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").trim()
                val target = File(docsDir, "${cleanName}_${System.currentTimeMillis() % 10000}.pdf")
                tempOut.copyTo(target, overwrite = true)
                tempOut.delete()
                target
            }
            finalFile
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 4. Add a notebook page with template to an existing PDF.
     */
    suspend fun appendNotebookPage(
        sourceFile: File,
        paperStyle: NotebookPaperStyle,
        isLandscape: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        if (!sourceFile.exists()) return@withContext false
        try {
            val tempOut = File(sourceFile.parentFile, "tmp_nb_${System.currentTimeMillis()}.pdf")
            PDDocument.load(sourceFile).use { doc ->
                val rect = if (isLandscape) {
                    PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width)
                } else {
                    PDRectangle.A4
                }
                val newPage = PDPage(rect)
                doc.addPage(newPage)
                PDPageContentStream(doc, newPage).use { cs ->
                    SampleLibraryGenerator.drawPaperTemplateOnStream(
                        cs = cs,
                        w = rect.width,
                        h = rect.height,
                        paperStyle = paperStyle,
                        pageNumber = doc.numberOfPages
                    )
                }
                doc.save(tempOut)
            }
            tempOut.copyTo(sourceFile, overwrite = true)
            tempOut.delete()
            clearCacheForFile(sourceFile.absolutePath)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * 5. Protect PDF with AES/Standard 128-bit password encryption.
     */
    suspend fun protectPdfWithPassword(
        sourceFile: File,
        userPassword: String,
        overwriteOriginal: Boolean
    ): File? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || userPassword.isBlank()) return@withContext null
        try {
            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val outFile = if (overwriteOriginal) {
                sourceFile
            } else {
                File(docsDir, "${sourceFile.nameWithoutExtension}_Protected.pdf")
            }

            PDDocument.load(sourceFile).use { doc ->
                val ap = AccessPermission()
                val spp = StandardProtectionPolicy(userPassword, userPassword, ap).apply {
                    encryptionKeyLength = 128
                    permissions = ap
                }
                doc.protect(spp)
                doc.save(outFile)
            }
            clearCacheForFile(outFile.absolutePath)
            outFile
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 6. Add Watermark, Headers, Footers, and Page Numbers to a PDF.
     */
    suspend fun stampWatermarkAndHeaderFooter(
        sourceFile: File,
        watermarkText: String,
        headerText: String,
        footerText: String,
        includePageNumbers: Boolean,
        overwriteOriginal: Boolean
    ): File? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists()) return@withContext null
        try {
            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val tempOut = File(docsDir, "tmp_stamp_${System.currentTimeMillis()}.pdf")

            PDDocument.load(sourceFile).use { doc ->
                val total = doc.numberOfPages
                for (i in 0 until total) {
                    val page = doc.getPage(i)
                    val box = page.mediaBox ?: PDRectangle.A4
                    val w = box.width
                    val h = box.height

                    PDPageContentStream(
                        doc,
                        page,
                        PDPageContentStream.AppendMode.APPEND,
                        true,
                        true
                    ).use { cs ->
                        if (watermarkText.isNotBlank()) {
                            cs.beginText()
                            cs.setFont(PDType1Font.HELVETICA_BOLD, 38f)
                            cs.setNonStrokingColor(0.86f, 0.55f, 0.38f)
                            val matrix = com.tom_roush.pdfbox.util.Matrix.getRotateInstance(
                                Math.toRadians(35.0),
                                w * 0.22f,
                                h * 0.38f
                            )
                            cs.setTextMatrix(matrix)
                            cs.showText(watermarkText.uppercase())
                            cs.endText()
                        }

                        if (headerText.isNotBlank()) {
                            cs.beginText()
                            cs.setFont(PDType1Font.HELVETICA, 9.5f)
                            cs.setNonStrokingColor(0.35f, 0.33f, 0.31f)
                            cs.newLineAtOffset(48f, h - 28f)
                            cs.showText(headerText)
                            cs.endText()
                        }

                        if (footerText.isNotBlank() || includePageNumbers) {
                            val combinedFooter = buildString {
                                if (footerText.isNotBlank()) append(footerText)
                                if (footerText.isNotBlank() && includePageNumbers) append("   •   ")
                                if (includePageNumbers) append("Page ${i + 1} of $total")
                            }
                            cs.beginText()
                            cs.setFont(PDType1Font.COURIER, 9.5f)
                            cs.setNonStrokingColor(0.35f, 0.33f, 0.31f)
                            cs.newLineAtOffset(48f, 24f)
                            cs.showText(combinedFooter)
                            cs.endText()
                        }
                    }
                }
                doc.save(tempOut)
            }

            val finalFile = if (overwriteOriginal) {
                tempOut.copyTo(sourceFile, overwrite = true)
                tempOut.delete()
                clearCacheForFile(sourceFile.absolutePath)
                sourceFile
            } else {
                val target = File(docsDir, "${sourceFile.nameWithoutExtension}_Stamped.pdf")
                tempOut.copyTo(target, overwrite = true)
                tempOut.delete()
                target
            }
            finalFile
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 7. Compress PDF by re-encoding pages at optimized resolution and JPEG quality.
     */
    suspend fun compressPdf(
        sourceFile: File,
        qualityFactor: Float = 0.65f,
        overwriteOriginal: Boolean = false
    ): File? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists()) return@withContext null
        try {
            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val outFile = if (overwriteOriginal) {
                File(docsDir, "tmp_compress_${System.currentTimeMillis()}.pdf")
            } else {
                File(docsDir, "${sourceFile.nameWithoutExtension}_Compressed.pdf")
            }

            val pageCount = getPageCount(sourceFile)
            val targetWidth = (900 * qualityFactor.coerceIn(0.4f, 0.9f)).toInt().coerceAtLeast(480)

            PDDocument().use { outDoc ->
                for (i in 0 until pageCount) {
                    val bmp = renderPage(sourceFile.absolutePath, i, targetWidthPx = targetWidth, useCache = false)
                    val pageRect = PDRectangle.A4
                    val pdPage = PDPage(pageRect)
                    outDoc.addPage(pdPage)
                    val pdImage = JPEGFactory.createFromImage(outDoc, bmp, qualityFactor.coerceIn(0.35f, 0.85f))
                    PDPageContentStream(outDoc, pdPage).use { cs ->
                        cs.drawImage(pdImage, 0f, 0f, pageRect.width, pageRect.height)
                    }
                }
                outDoc.save(outFile)
            }

            if (overwriteOriginal) {
                outFile.copyTo(sourceFile, overwrite = true)
                outFile.delete()
                clearCacheForFile(sourceFile.absolutePath)
                sourceFile
            } else {
                outFile
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 8. Flatten all vector annotations permanently onto the PDF file.
     */
    suspend fun flattenAnnotationsToPdf(
        sourceFile: File,
        allAnnotations: List<AnnotationEntity>,
        overwriteOriginal: Boolean
    ): File? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists()) return@withContext null
        try {
            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val tempOut = File(docsDir, "tmp_flat_${System.currentTimeMillis()}.pdf")
            val byPage = allAnnotations.groupBy { it.pageIndex }

            PDDocument.load(sourceFile).use { doc ->
                for ((pageIndex, pageAnns) in byPage) {
                    if (pageIndex < 0 || pageIndex >= doc.numberOfPages || pageAnns.isEmpty()) continue
                    val page = doc.getPage(pageIndex)
                    val box = page.mediaBox ?: PDRectangle.A4
                    val wPx = (box.width * 2f).toInt().coerceAtLeast(800)
                    val hPx = (box.height * 2f).toInt().coerceAtLeast(1100)

                    // Render transparent overlay bitmap with vector annotations
                    val overlayBmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(overlayBmp)
                    drawAnnotationsOnAndroidCanvas(canvas, wPx.toFloat(), hPx.toFloat(), pageAnns)

                    val pdImage = LosslessFactory.createFromImage(doc, overlayBmp)
                    PDPageContentStream(
                        doc,
                        page,
                        PDPageContentStream.AppendMode.APPEND,
                        true,
                        true
                    ).use { cs ->
                        cs.drawImage(pdImage, 0f, 0f, box.width, box.height)
                    }
                    overlayBmp.recycle()
                }
                doc.save(tempOut)
            }

            val finalFile = if (overwriteOriginal) {
                tempOut.copyTo(sourceFile, overwrite = true)
                tempOut.delete()
                clearCacheForFile(sourceFile.absolutePath)
                sourceFile
            } else {
                val target = File(docsDir, "${sourceFile.nameWithoutExtension}_Flattened.pdf")
                tempOut.copyTo(target, overwrite = true)
                tempOut.delete()
                target
            }
            finalFile
        } catch (_: Exception) {
            null
        }
    }

    /**
     * 9. Share PDF via Android Sharesheet using FileProvider.
     */
    fun sharePdfDocument(file: File, title: String) {
        if (!file.exists()) return
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "Share $title").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: Exception) {
        }
    }

    /**
     * 10. Print PDF using Android PrintManager.
     */
    fun printPdfDocument(activityContext: Context, file: File, jobName: String) {
        if (!file.exists()) return
        try {
            val printManager = activityContext.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
            val adapter = object : PrintDocumentAdapter() {
                override fun onLayout(
                    oldAttributes: PrintAttributes?,
                    newAttributes: PrintAttributes,
                    cancellationSignal: CancellationSignal?,
                    callback: LayoutResultCallback,
                    extras: Bundle?
                ) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onLayoutCancelled()
                        return
                    }
                    val info = PrintDocumentInfo.Builder(file.name)
                        .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                        .build()
                    callback.onLayoutFinished(info, true)
                }

                override fun onWrite(
                    pages: Array<out PageRange>?,
                    destination: ParcelFileDescriptor,
                    cancellationSignal: CancellationSignal?,
                    callback: WriteResultCallback
                ) {
                    try {
                        FileInputStream(file).use { input ->
                            FileOutputStream(destination.fileDescriptor).use { output ->
                                input.copyTo(output)
                            }
                        }
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    } catch (e: Exception) {
                        callback.onWriteFailed(e.message)
                    }
                }
            }
            printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        } catch (_: Exception) {
        }
    }
}
