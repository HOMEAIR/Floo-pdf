package com.example.pdf.engine

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.ComposeShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.OpenableColumns
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.util.LruCache
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.InkGradientPreset
import com.example.core.database.NotebookPaperStyle
import com.example.core.database.NormalizedPoint
import com.example.core.database.PencilGrade
import com.example.core.database.StampFrameShape
import com.example.core.database.StampPayload
import com.example.core.database.StickyNotePayload
import com.example.core.database.StickyNoteShape
import com.example.core.database.TextEditAlignment
import com.example.core.database.TextEditFontFamily
import com.example.core.database.TextEditPayload
import com.example.core.performance.SilentPerformanceBoosterEngine
import com.example.editor.TransparentAssetProcessor
import java.text.Normalizer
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
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.math.abs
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

data class PositionedTextLine(
    val id: Int,
    val text: String,
    val leftNorm: Float,
    val topNorm: Float,
    val rightNorm: Float,
    val bottomNorm: Float,
    val fontSizePt: Float,
    val fontName: String,
    val isBold: Boolean,
    val isItalic: Boolean,
    val isBengali: Boolean
)

enum class PdfReorgColorMode(val displayName: String) {
    ORIGINAL("Original Color"),
    GRAYSCALE("Crisp Grayscale"),
    BLACK_AND_WHITE("B&W Document Scan")
}

class PdfEngine(private val context: Context) {
    private val renderMutex = Mutex()
    private val diskWriteScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prewarmScope = CoroutineScope(SupervisorJob() + SilentPerformanceBoosterEngine.throttledPdfRenderDispatcher)
    private var activePrewarmJob: Job? = null

    // Persistent open PdfRenderer cache (guarded by renderMutex) so page turns NEVER re-open PFD or re-parse PDF!
    private var cachedRendererPath: String? = null
    private var cachedRendererLastMod: Long = -1L
    private var cachedPfd: ParcelFileDescriptor? = null
    private var cachedPdfRenderer: PdfRenderer? = null

    private fun closeCachedRendererLocked() {
        runCatching { cachedPdfRenderer?.close() }
        runCatching { cachedPfd?.close() }
        cachedPdfRenderer = null
        cachedPfd = null
        cachedRendererPath = null
        cachedRendererLastMod = -1L
    }

    private fun getOrOpenRendererLocked(file: File): PdfRenderer? {
        val path = file.absolutePath
        val lastMod = file.lastModified()
        val existing = cachedPdfRenderer
        if (existing != null && cachedRendererPath == path && cachedRendererLastMod == lastMod) {
            return existing
        }
        closeCachedRendererLocked()
        return runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            cachedPfd = pfd
            cachedPdfRenderer = renderer
            cachedRendererPath = path
            cachedRendererLastMod = lastMod
            renderer
        }.getOrNull()
    }

    init {
        SilentPerformanceBoosterEngine.init(context.applicationContext)
        SilentPerformanceBoosterEngine.registerMemoryTrimListener { level ->
            trimMemoryCaches(level)
        }
    }

    // Adaptive L1 RAM Bitmap LRU cache tailored by SilentPerformanceBoosterEngine to device RAM tier
    private val cacheSizeKb = SilentPerformanceBoosterEngine.getOptimalL1CacheSizeKb()
    private val bitmapCache = object : LruCache<String, Bitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return value.byteCount / 1024
        }
    }

    // L2 Persistent Disk Page Cache inside filesDir (automatically sized to device storage tier)
    private val diskCacheDir: File by lazy {
        File(context.applicationContext.filesDir, "persistent_page_cache").apply { mkdirs() }
    }
    private val maxDiskCacheBytes: Long
        get() = SilentPerformanceBoosterEngine.getOptimalDiskCacheCeilingBytes(context)

    // Fast in-memory LRU cache for uploaded transparent Stamp & Signature PNG bitmaps
    private val overlayAssetCache = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    // Ultra-fast LRU cache for decoded stroke points so 120Hz redraws NEVER re-parse CSV strings!
    private val decodedPointsCache = LruCache<String, List<NormalizedPoint>>(2048)

    fun trimMemoryCaches(level: Int) {
        runCatching {
            when {
                level >= android.content.ComponentCallbacks2.TRIM_MEMORY_COMPLETE ||
                    level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> {
                    bitmapCache.trimToSize(bitmapCache.maxSize() / 4)
                    overlayAssetCache.trimToSize(overlayAssetCache.maxSize() / 2)
                    decodedPointsCache.trimToSize(512)
                }
                level >= android.content.ComponentCallbacks2.TRIM_MEMORY_BACKGROUND ||
                    level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> {
                    bitmapCache.trimToSize(bitmapCache.maxSize() / 2)
                    decodedPointsCache.trimToSize(1024)
                }
                else -> {
                    bitmapCache.trimToSize((bitmapCache.maxSize() * 3) / 4)
                }
            }
        }
    }

    private fun getDecodedPointsFast(encoded: String): List<NormalizedPoint> {
        if (encoded.isBlank()) return emptyList()
        decodedPointsCache.get(encoded)?.let { return it }
        val decoded = NormalizedPoint.decodeList(encoded)
        decodedPointsCache.put(encoded, decoded)
        return decoded
    }

    fun loadOverlayBitmap(filePath: String): Bitmap? {
        if (filePath.isBlank()) return null
        overlayAssetCache.get(filePath)?.let { cached ->
            if (!cached.isRecycled) return cached
        }
        val file = File(filePath)
        if (!file.exists()) return null
        val decoded = runCatching {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
        if (decoded != null && !decoded.isRecycled) {
            overlayAssetCache.put(filePath, decoded)
        }
        return decoded
    }

    fun evictOverlayBitmap(filePath: String) {
        overlayAssetCache.remove(filePath)
    }

    // Lazily cached Typefaces (including Unicode Bengali HarfBuzz fonts)
    private val notoSansBengali: Typeface by lazy {
        runCatching { ResourcesCompat.getFont(context, R.font.noto_sans_bengali) }.getOrNull()
            ?: Typeface.SANS_SERIF
    }
    private val notoSerifBengali: Typeface by lazy {
        runCatching { ResourcesCompat.getFont(context, R.font.noto_serif_bengali) }.getOrNull()
            ?: Typeface.SERIF
    }
    private val plusJakartaSans: Typeface by lazy {
        runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull()
            ?: Typeface.SANS_SERIF
    }
    private val playfairDisplay: Typeface by lazy {
        runCatching { ResourcesCompat.getFont(context, R.font.playfair_display) }.getOrNull()
            ?: Typeface.SERIF
    }
    private val jetBrainsMono: Typeface by lazy {
        runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono) }.getOrNull()
            ?: Typeface.MONOSPACE
    }

    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    private fun shortHash(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.take(10).joinToString("") { "%02x".format(it) }
    }

    private fun diskCacheFileFor(filePath: String, fileLastMod: Long, pageIndex: Int, widthPx: Int, annHash: Int): File {
        val fileTag = shortHash(filePath)
        val entryTag = shortHash("$fileLastMod#$pageIndex#$widthPx#$annHash")
        return File(diskCacheDir, "${fileTag}_${entryTag}.webp")
    }

    /**
     * Instant synchronous L1 RAM cache lookup (with instant L2 Disk cache fallback)
     * so Compose displays cached current, next, and previous pages on Frame 0 with zero flicker or ghosting.
     */
    fun getCachedPageSync(
        filePath: String,
        pageIndex: Int,
        targetWidthPx: Int = 2160,
        annotations: List<AnnotationEntity> = emptyList()
    ): Bitmap? {
        val clampedWidth = SilentPerformanceBoosterEngine.clampRenderWidthForDevice(targetWidthPx)
        val emptyAnnHash = emptyList<AnnotationEntity>().hashCode()
        val exactKey = "$filePath#p$pageIndex#w$clampedWidth#a${annotations.hashCode()}"
        bitmapCache.get(exactKey)?.takeIf { !it.isRecycled }?.let { return it }

        val baseKey = "$filePath#p$pageIndex#w$clampedWidth#a$emptyAnnHash"
        if (annotations.isNotEmpty()) {
            // Instant RAM compositing from cached base page if available
            bitmapCache.get(baseKey)?.takeIf { !it.isRecycled }?.let { baseBmp ->
                return runCatching {
                    val composed = baseBmp.copy(Bitmap.Config.ARGB_8888, true)
                    val canvas = Canvas(composed)
                    drawAnnotationsOnAndroidCanvas(canvas, composed.width.toFloat(), composed.height.toFloat(), annotations)
                    bitmapCache.put(exactKey, composed)
                    composed
                }.getOrDefault(baseBmp)
            }
        } else {
            bitmapCache.get(baseKey)?.takeIf { !it.isRecycled }?.let { return it }
        }

        // Check if any resolution of this exact page is already in L1 RAM cache
        val prefix = "$filePath#p$pageIndex#w"
        for ((k, bmp) in bitmapCache.snapshot()) {
            if (k.startsWith(prefix) && !bmp.isRecycled) {
                return bmp
            }
        }

        // Instant L2 Disk Cache check so previously rendered pages load synchronously on Frame 0 without blank frames
        val file = File(filePath)
        if (file.exists()) {
            val baseDiskFile = diskCacheFileFor(filePath, file.lastModified(), pageIndex, clampedWidth, emptyAnnHash)
            if (baseDiskFile.exists() && baseDiskFile.length() > 128L) {
                val decoded = runCatching {
                    val opts = BitmapFactory.Options().apply {
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                        inMutable = true
                    }
                    BitmapFactory.decodeFile(baseDiskFile.absolutePath, opts)
                }.getOrNull()
                if (decoded != null && !decoded.isRecycled) {
                    bitmapCache.put(baseKey, decoded)
                    if (annotations.isEmpty()) return decoded
                    return runCatching {
                        val composed = decoded.copy(Bitmap.Config.ARGB_8888, true)
                        val canvas = Canvas(composed)
                        drawAnnotationsOnAndroidCanvas(canvas, composed.width.toFloat(), composed.height.toFloat(), annotations)
                        bitmapCache.put(exactKey, composed)
                        composed
                    }.getOrDefault(decoded)
                }
            }
        }
        return null
    }

    /**
     * Non-cancelling background pre-warmer that proactively renders and caches the adjacent
     * next (+1, +2, +3) and previous (-1, -2, -3) pages in L1 RAM so turning forward or backward
     * is 100% instant with zero blank flash and zero previous-page ghosting.
     */
    fun prewarmAdjacentPagesAsync(
        filePath: String,
        centerPage: Int,
        totalPages: Int,
        targetWidthPx: Int,
        allAnnotations: List<AnnotationEntity>,
        includeAnnotations: Boolean,
        onPageReady: (Int, Bitmap) -> Unit = { _, _ -> }
    ) {
        activePrewarmJob?.cancel()
        activePrewarmJob = prewarmScope.launch {
            val order = listOf(
                centerPage,
                centerPage + 1,
                centerPage - 1,
                centerPage + 2,
                centerPage - 2,
                centerPage + 3,
                centerPage - 3
            ).filter { it in 0 until totalPages }.distinct()

            for (pageIdx in order) {
                val pageAnns = if (includeAnnotations) {
                    allAnnotations.filter { it.pageIndex == pageIdx }
                } else {
                    emptyList()
                }
                val bmp = renderPage(
                    filePath = filePath,
                    pageIndex = pageIdx,
                    targetWidthPx = targetWidthPx,
                    annotations = pageAnns,
                    useCache = true
                )
                if (!bmp.isRecycled) {
                    onPageReady(pageIdx, bmp)
                }
            }
        }
    }

    private fun trimDiskCacheIfNeeded() {
        runCatching {
            val files = diskCacheDir.listFiles() ?: return
            var totalBytes = files.sumOf { it.length() }
            if (totalBytes <= maxDiskCacheBytes) return
            val targetBytes = (maxDiskCacheBytes * 0.80).toLong()
            files.sortedBy { it.lastModified() }.forEach { f ->
                if (totalBytes <= targetBytes) return
                val len = f.length()
                if (f.delete()) totalBytes -= len
            }
        }
    }

    fun clearCacheForFile(filePath: String) {
        if (cachedRendererPath == filePath) {
            closeCachedRendererLocked()
        }
        val snapshot = bitmapCache.snapshot()
        for (key in snapshot.keys) {
            if (key.startsWith(filePath)) {
                bitmapCache.remove(key)
            }
        }
        val fileTag = "${shortHash(filePath)}_"
        runCatching {
            diskCacheDir.listFiles()?.forEach { f ->
                if (f.name.startsWith(fileTag)) f.delete()
            }
        }
    }

    /**
     * Evicts composed (annotated) page bitmaps for [filePath] while keeping clean base PDF bitmaps
     * in L1 RAM and L2 Disk cache so subsequent page turns re-composite in ~2ms with fresh ink.
     */
    fun invalidateComposedPageCaches(filePath: String, pageIndex: Int? = null) {
        val emptyAnnSuffix = "#a${emptyList<AnnotationEntity>().hashCode()}"
        val targetPrefix = if (pageIndex != null) "$filePath#p${pageIndex}#" else "$filePath#p"
        val snapshot = bitmapCache.snapshot()
        for (key in snapshot.keys) {
            if (key.startsWith(targetPrefix) && !key.endsWith(emptyAnnSuffix)) {
                bitmapCache.remove(key)
            }
        }
    }

    suspend fun importExternalUriToInternalFile(uri: Uri): Pair<File, String>? = withContext(Dispatchers.IO) {
        try {
            val displayName = resolveDisplayName(uri) ?: "Document_${System.currentTimeMillis()}.pdf"
            val sanitizedName = displayName.replace(Regex("[^a-zA-Z0-9._\\- \\u0980-\\u09FF]"), "_").trim()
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
        } catch (_: Exception) {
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
            PDDocument.load(file).use { false }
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
     * Renders a single PDF page to a high-resolution, aspect-ratio-accurate Bitmap.
     * Supports crisp HD/4K rendering up to 3400px wide so zooming never blurs PDF text.
     */
    suspend fun renderPage(
        filePath: String,
        pageIndex: Int,
        targetWidthPx: Int = 2160,
        annotations: List<AnnotationEntity> = emptyList(),
        useCache: Boolean = true
    ): Bitmap = withContext(SilentPerformanceBoosterEngine.throttledPdfRenderDispatcher) {
        SilentPerformanceBoosterEngine.setBackgroundThreadPriority()
        val clampedWidth = SilentPerformanceBoosterEngine.clampRenderWidthForDevice(targetWidthPx)
        val annHash = annotations.hashCode()
        val emptyAnnHash = emptyList<AnnotationEntity>().hashCode()
        val cacheKey = "$filePath#p$pageIndex#w$clampedWidth#a$annHash"
        val baseKey = "$filePath#p$pageIndex#w$clampedWidth#a$emptyAnnHash"

        fun safeMutableCopy(src: Bitmap): Bitmap? {
            if (src.isRecycled) return null
            return runCatching { src.copy(Bitmap.Config.ARGB_8888, true) }.getOrNull()
        }

        if (useCache) {
            bitmapCache.get(cacheKey)?.let { cached ->
                if (!cached.isRecycled) return@withContext cached
            }
            // Instant RAM compositing: if clean base page is already cached, copy & draw annotations in ~2ms (no PdfRenderer stall!)
            if (annotations.isNotEmpty()) {
                bitmapCache.get(baseKey)?.takeIf { !it.isRecycled }?.let { baseBmp ->
                    safeMutableCopy(baseBmp)?.let { composed ->
                        val canvas = Canvas(composed)
                        drawAnnotationsOnAndroidCanvas(canvas, composed.width.toFloat(), composed.height.toFloat(), annotations)
                        bitmapCache.put(cacheKey, composed)
                        return@withContext composed
                    }
                }
            }
        }

        val file = File(filePath)
        val fileLastMod = if (file.exists()) file.lastModified() else 0L
        val baseDiskFile = if (useCache && file.exists()) {
            diskCacheFileFor(filePath, fileLastMod, pageIndex, clampedWidth, emptyAnnHash)
        } else null

        // L2 Persistent Disk Cache lookup for clean base page (survives OS process kills & multi-app switching!)
        if (baseDiskFile != null && baseDiskFile.exists() && baseDiskFile.length() > 128L) {
            val decoded = runCatching {
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                    inMutable = true
                }
                BitmapFactory.decodeFile(baseDiskFile.absolutePath, opts)
            }.getOrNull()
            if (decoded != null && !decoded.isRecycled) {
                runCatching { baseDiskFile.setLastModified(System.currentTimeMillis()) }
                bitmapCache.put(baseKey, decoded)
                if (annotations.isEmpty()) {
                    return@withContext decoded
                }
                safeMutableCopy(decoded)?.let { composed ->
                    val canvas = Canvas(composed)
                    drawAnnotationsOnAndroidCanvas(canvas, composed.width.toFloat(), composed.height.toFloat(), annotations)
                    bitmapCache.put(cacheKey, composed)
                    return@withContext composed
                }
            }
        }

        renderMutex.withLock {
            if (useCache) {
                bitmapCache.get(cacheKey)?.let { cached ->
                    if (!cached.isRecycled) return@withContext cached
                }
                if (annotations.isNotEmpty()) {
                    bitmapCache.get(baseKey)?.takeIf { !it.isRecycled }?.let { baseBmp ->
                        safeMutableCopy(baseBmp)?.let { composed ->
                            val canvas = Canvas(composed)
                            drawAnnotationsOnAndroidCanvas(canvas, composed.width.toFloat(), composed.height.toFloat(), annotations)
                            bitmapCache.put(cacheKey, composed)
                            return@withContext composed
                        }
                    }
                }
            }

            val baseBitmap = if (file.exists()) {
                try {
                    val renderer = getOrOpenRendererLocked(file)
                    if (renderer != null) {
                        val safeIndex = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                        renderer.openPage(safeIndex).use { page ->
                            val pageW = page.width.toFloat().coerceAtLeast(1f)
                            val pageH = page.height.toFloat().coerceAtLeast(1f)
                            val aspect = pageH / pageW
                            val w = clampedWidth
                            val h = (w * aspect).toInt().coerceIn(220, 4800)
                            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)
                            val renderMatrix = Matrix().apply {
                                setScale(w / pageW, h / pageH)
                            }
                            page.render(bmp, null, renderMatrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    } else {
                        throw IllegalStateException("PdfRenderer unavailable")
                    }
                } catch (_: Throwable) {
                    closeCachedRendererLocked()
                    try {
                        PDDocument.load(file).use { doc ->
                            val safeIndex = pageIndex.coerceIn(0, (doc.numberOfPages - 1).coerceAtLeast(0))
                            val boxRenderer = com.tom_roush.pdfbox.rendering.PDFRenderer(doc)
                            val scale = (clampedWidth.toFloat() / 595f).coerceIn(0.6f, 4.0f)
                            boxRenderer.renderImage(safeIndex, scale, com.tom_roush.pdfbox.rendering.ImageType.ARGB)
                        }
                    } catch (_: Throwable) {
                        createFallbackPageBitmap(clampedWidth.coerceAtMost(1080), (clampedWidth.coerceAtMost(1080) * 1.414f).toInt(), pageIndex)
                    }
                }
            } else {
                createFallbackPageBitmap(clampedWidth.coerceAtMost(1080), (clampedWidth.coerceAtMost(1080) * 1.414f).toInt(), pageIndex)
            }

            if (useCache) {
                // Put immediately into L1 RAM cache so UI and adjacent page turns have zero latency!
                bitmapCache.put(baseKey, baseBitmap)
                // Offload WebP disk cache compression asynchronously outside renderMutex so we NEVER block next/prev page rendering!
                if (baseDiskFile != null && !baseDiskFile.exists()) {
                    diskWriteScope.launch {
                        SilentPerformanceBoosterEngine.setBackgroundThreadPriority()
                        runCatching {
                            if (!baseBitmap.isRecycled && !baseDiskFile.exists()) {
                                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    Bitmap.CompressFormat.WEBP_LOSSY
                                } else {
                                    @Suppress("DEPRECATION")
                                    Bitmap.CompressFormat.WEBP
                                }
                                FileOutputStream(baseDiskFile).use { fos ->
                                    baseBitmap.compress(format, 88, fos)
                                }
                                trimDiskCacheIfNeeded()
                            }
                        }
                    }
                }
            }

            if (annotations.isEmpty()) {
                return@withContext baseBitmap
            }

            val annotatedBitmap = safeMutableCopy(baseBitmap)
                ?: createFallbackPageBitmap(baseBitmap.width.coerceAtLeast(100), baseBitmap.height.coerceAtLeast(100), pageIndex)
            val canvas = Canvas(annotatedBitmap)
            drawAnnotationsOnAndroidCanvas(canvas, annotatedBitmap.width.toFloat(), annotatedBitmap.height.toFloat(), annotations)
            if (useCache) {
                bitmapCache.put(cacheKey, annotatedBitmap)
            }
            annotatedBitmap
        }
    }

    /**
     * Google Drive-style Vector Viewport Tile Renderer:
     * Renders ONLY the currently visible zoomed sub-rectangle [normRect] of the PDF page
     * directly from native PDF vectors at exact screen pixel resolution.
     * Guarantees 0% quality drop even at 500% zoom without excessive RAM allocation.
     */
    suspend fun renderZoomedViewportTile(
        filePath: String,
        pageIndex: Int,
        normRect: RectF,
        tileWidthPx: Int,
        tileHeightPx: Int
    ): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) return@withContext null
        val safeW = tileWidthPx.coerceIn(256, 2048)
        val safeH = tileHeightPx.coerceIn(256, 2600)
        val rectW = (normRect.right - normRect.left).coerceIn(0.05f, 1f)
        val rectH = (normRect.bottom - normRect.top).coerceIn(0.05f, 1f)

        renderMutex.withLock {
            try {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val safeIndex = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                        renderer.openPage(safeIndex).use { page ->
                            val pageW = page.width.toFloat().coerceAtLeast(1f)
                            val pageH = page.height.toFloat().coerceAtLeast(1f)
                            val fullVirtualW = safeW / rectW
                            val fullVirtualH = safeH / rectH
                            val scaleX = fullVirtualW / pageW
                            val scaleY = fullVirtualH / pageH

                            val bmp = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(Color.WHITE)

                            val matrix = Matrix().apply {
                                setScale(scaleX, scaleY)
                                postTranslate(-normRect.left * fullVirtualW, -normRect.top * fullVirtualH)
                            }
                            page.render(bmp, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            } catch (_: Throwable) {
                null
            }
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

    /**
     * Extracts positioned lines of text (Bangla & English) with normalized bounding boxes,
     * detected font family, bold/italic hints, and exact point size for in-place text editing.
     */
    suspend fun extractPositionedTextLines(filePath: String, pageIndex: Int): List<PositionedTextLine> =
        withContext(Dispatchers.IO) {
            val file = File(filePath)
            if (!file.exists()) return@withContext emptyList()
            val rawLines = mutableListOf<PositionedTextLine>()
            try {
                PDDocument.load(file).use { doc ->
                    if (pageIndex < 0 || pageIndex >= doc.numberOfPages) return@withContext emptyList()
                    val page = doc.getPage(pageIndex)
                    val mediaBox = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
                    val pageW = mediaBox.width.coerceAtLeast(1f)
                    val pageH = mediaBox.height.coerceAtLeast(1f)

                    var nextId = 1
                    val stripper = object : PDFTextStripper() {
                        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
                            val cleanText = text?.trim()
                            if (cleanText.isNullOrEmpty() || textPositions.isNullOrEmpty()) return

                            var minX = Float.MAX_VALUE
                            var maxX = Float.MIN_VALUE
                            var minY = Float.MAX_VALUE
                            var maxY = Float.MIN_VALUE
                            var fontSizeSum = 0f
                            var fontCount = 0
                            var sampleFontName = ""

                            for (tp in textPositions) {
                                val x = tp.xDirAdj
                                val endX = x + tp.widthDirAdj
                                val topY = tp.yDirAdj - tp.heightDir
                                val botY = tp.yDirAdj + tp.heightDir * 0.25f

                                minX = min(minX, x)
                                maxX = max(maxX, endX)
                                minY = min(minY, topY)
                                maxY = max(maxY, botY)

                                val fs = tp.fontSizeInPt.takeIf { it > 1f } ?: tp.yScale.takeIf { it > 1f } ?: 11f
                                fontSizeSum += fs
                                fontCount++
                                if (sampleFontName.isEmpty()) {
                                    sampleFontName = tp.font?.name ?: ""
                                }
                            }

                            if (minX < maxX && minY < maxY) {
                                val avgPt = if (fontCount > 0) fontSizeSum / fontCount else 11f
                                val lowerFont = sampleFontName.lowercase()
                                val normalizedText = runCatching {
                                    Normalizer.normalize(cleanText, Normalizer.Form.NFC)
                                }.getOrDefault(cleanText)
                                val isBengali = normalizedText.any { ch -> ch in '\u0980'..'\u09FF' }
                                // Bengali upper/lower matra glyphs extend further vertically than Latin
                                val extraTop = if (isBengali) (avgPt * 0.18f / pageH) else 0f
                                val extraBot = if (isBengali) (avgPt * 0.22f / pageH) else 0f
                                rawLines.add(
                                    PositionedTextLine(
                                        id = nextId++,
                                        text = normalizedText,
                                        leftNorm = (minX / pageW).coerceIn(0.01f, 0.96f),
                                        topNorm = ((minY / pageH) - extraTop).coerceIn(0.01f, 0.96f),
                                        rightNorm = (maxX / pageW).coerceIn(0.04f, 0.99f),
                                        bottomNorm = ((maxY / pageH) + extraBot).coerceIn(0.03f, 0.99f),
                                        fontSizePt = avgPt.coerceIn(7f, 46f),
                                        fontName = sampleFontName,
                                        isBold = lowerFont.contains("bold") || lowerFont.contains("black") || lowerFont.contains("semi") || lowerFont.contains("heavy"),
                                        isItalic = lowerFont.contains("italic") || lowerFont.contains("oblique"),
                                        isBengali = isBengali
                                    )
                                )
                            }
                        }
                    }.apply {
                        sortByPosition = true
                        startPage = pageIndex + 1
                        endPage = pageIndex + 1
                    }

                    stripper.getText(doc)
                }
            } catch (_: Throwable) {
            }

            // Merge fragments that sit on the exact same horizontal baseline into coherent editable lines
            val merged = mutableListOf<PositionedTextLine>()
            for (frag in rawLines) {
                val prev = merged.lastOrNull()
                val sameBaseline = prev != null &&
                    abs(prev.topNorm - frag.topNorm) < 0.014f &&
                    (frag.leftNorm - prev.rightNorm) in -0.025f..0.065f
                if (sameBaseline && prev != null) {
                    val gap = if (frag.leftNorm - prev.rightNorm > 0.0035f) " " else ""
                    merged[merged.lastIndex] = prev.copy(
                        text = prev.text + gap + frag.text,
                        leftNorm = min(prev.leftNorm, frag.leftNorm),
                        topNorm = min(prev.topNorm, frag.topNorm),
                        rightNorm = max(prev.rightNorm, frag.rightNorm),
                        bottomNorm = max(prev.bottomNorm, frag.bottomNorm),
                        isBengali = prev.isBengali || frag.isBengali
                    )
                } else {
                    merged.add(frag)
                }
            }
            merged
        }

    /**
     * Samples the local background color (around perimeter of bounding box) and foreground ink color
     * from the rendered page bitmap so in-place edited text matches the PDF background seamlessly.
     * Returns Pair(bgColorArgb, inkColorArgb).
     */
    fun sampleLineColorsFromBitmap(bitmap: Bitmap?, line: PositionedTextLine): Pair<Int, Int> {
        if (bitmap == null || bitmap.isRecycled) {
            return Pair(Color.WHITE, Color.parseColor("#1C1917"))
        }
        try {
            val w = bitmap.width
            val h = bitmap.height
            val lx = (line.leftNorm * w).toInt().coerceIn(2, w - 3)
            val rx = (line.rightNorm * w).toInt().coerceIn(lx + 1, w - 2)
            val ty = (line.topNorm * h).toInt().coerceIn(2, h - 3)
            val by = (line.bottomNorm * h).toInt().coerceIn(ty + 1, h - 2)

            // Sample 8 perimeter points slightly outside the glyphs for accurate paper/banner tone
            val midX = (lx + rx) / 2
            val midY = (ty + by) / 2
            val bgSamples = listOf(
                bitmap.getPixel((lx - 3).coerceAtLeast(0), (ty - 2).coerceAtLeast(0)),
                bitmap.getPixel((rx + 3).coerceAtMost(w - 1), (ty - 2).coerceAtLeast(0)),
                bitmap.getPixel((lx - 3).coerceAtLeast(0), (by + 2).coerceAtMost(h - 1)),
                bitmap.getPixel((rx + 3).coerceAtMost(w - 1), (by + 2).coerceAtMost(h - 1)),
                bitmap.getPixel(midX, (ty - 2).coerceAtLeast(0)),
                bitmap.getPixel(midX, (by + 2).coerceAtMost(h - 1)),
                bitmap.getPixel((lx - 3).coerceAtLeast(0), midY),
                bitmap.getPixel((rx + 3).coerceAtMost(w - 1), midY)
            )
            // Pick median luminance perimeter pixel (robust against dark borders & stray lines)
            val sortedBg = bgSamples.sortedBy { c ->
                Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114
            }
            val bgColor = sortedBg[sortedBg.size / 2]

            // Find the ink pixel with highest contrast against bgColor inside the box
            val bgLum = 0.299f * Color.red(bgColor) + 0.587f * Color.green(bgColor) + 0.114f * Color.blue(bgColor)
            var bestInkColor = if (bgLum < 128f) Color.WHITE else Color.parseColor("#1C1917")
            var bestContrast = 42f

            val stepX = max(1, (rx - lx) / 32)
            val stepY = max(1, (by - ty) / 12)
            var y = ty
            while (y <= by) {
                var x = lx
                while (x <= rx) {
                    val px = bitmap.getPixel(x, y)
                    val lum = 0.299f * Color.red(px) + 0.587f * Color.green(px) + 0.114f * Color.blue(px)
                    val contrast = abs(lum - bgLum)
                    if (contrast > bestContrast) {
                        bestContrast = contrast
                        bestInkColor = px
                    }
                    x += stepX
                }
                y += stepY
            }
            return Pair(bgColor, bestInkColor)
        } catch (_: Exception) {
            return Pair(Color.WHITE, Color.parseColor("#1C1917"))
        }
    }

    private fun resolveEditTypeface(payload: TextEditPayload): Typeface {
        val containsBengali = payload.editedText.any { it in '\u0980'..'\u09FF' }
        val base = when (payload.fontFamily) {
            TextEditFontFamily.MATCH_AUTO -> {
                val hint = payload.originalFontHint.lowercase()
                when {
                    containsBengali && hint.contains("serif") -> notoSerifBengali
                    containsBengali -> notoSansBengali
                    hint.contains("mono") || hint.contains("courier") -> jetBrainsMono
                    hint.contains("times") || hint.contains("serif") || hint.contains("garamond") -> playfairDisplay
                    else -> plusJakartaSans
                }
            }
            TextEditFontFamily.BENGALI_SANS -> notoSansBengali
            TextEditFontFamily.BENGALI_SERIF -> notoSerifBengali
            TextEditFontFamily.ENGLISH_SERIF -> playfairDisplay
            TextEditFontFamily.ENGLISH_SANS -> plusJakartaSans
            TextEditFontFamily.MONO -> jetBrainsMono
        }
        val style = when {
            payload.isBold && payload.isItalic -> Typeface.BOLD_ITALIC
            payload.isBold -> Typeface.BOLD
            payload.isItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        return Typeface.create(base, style)
    }

    // Lazily generated 96x96 seamless procedural Graphite Paper-Tooth Grain Shaders (Redmi Notes style!)
    private val pencilCoreGrainShader: android.graphics.BitmapShader by lazy {
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        val rng = java.util.Random(42071L)
        for (y in 0 until size) {
            for (x in 0 until size) {
                // Organic paper tooth clusters: ~76% rich graphite lead particles with micro paper pores
                val wave = ((kotlin.math.sin(x * 0.65) + kotlin.math.cos(y * 0.72)) * 22.0).toInt()
                val noise = rng.nextInt(100)
                val alpha = when {
                    noise < 16 -> rng.nextInt(35) // Paper pore valley (transparent grain tooth)
                    noise < 38 -> (125 + rng.nextInt(70) + wave).coerceIn(75, 220)
                    else -> (205 + rng.nextInt(50) + wave).coerceIn(165, 255)
                }
                pixels[y * size + x] = Color.argb(alpha, 255, 255, 255)
            }
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        android.graphics.BitmapShader(bmp, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT)
    }

    private val pencilEdgeGrainShader: android.graphics.BitmapShader by lazy {
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(size * size)
        val rng = java.util.Random(91823L)
        for (y in 0 until size) {
            for (x in 0 until size) {
                // Outer fibrous paper-tooth stipple (~46% textured specks, ~54% clear pores for realistic rough edge)
                val n = rng.nextInt(100)
                val alpha = when {
                    n < 52 -> 0
                    n < 76 -> 85 + rng.nextInt(95)
                    else -> 175 + rng.nextInt(80)
                }
                pixels[y * size + x] = Color.argb(alpha, 255, 255, 255)
            }
        }
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        android.graphics.BitmapShader(bmp, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.REPEAT)
    }

    private val pencilOuterDiscreteEffect by lazy {
        android.graphics.DiscretePathEffect(2.3f, 0.82f)
    }

    private val pencilCoreDiscreteEffect by lazy {
        android.graphics.DiscretePathEffect(1.6f, 0.34f)
    }

    // Thread-local pre-allocated buffers & Paint cache for lock-free 120Hz UI + IO export thread safety
    private class RenderScratch {
        var ribbonScratchCapacity = 512
        var scratchSx = FloatArray(ribbonScratchCapacity)
        var scratchSy = FloatArray(ribbonScratchCapacity)
        var scratchSp = FloatArray(ribbonScratchCapacity)
        var scratchLeftX = FloatArray(ribbonScratchCapacity)
        var scratchLeftY = FloatArray(ribbonScratchCapacity)
        var scratchRightX = FloatArray(ribbonScratchCapacity)
        var scratchRightY = FloatArray(ribbonScratchCapacity)
        val reusableRibbonPath = Path()
        val reusableSmoothPath = Path()
        val reusableBatchPath = Path()
        val reusableDotPath = Path()
        val reusableRectF = RectF()
        val reusableLivePointsBuffer = ArrayList<NormalizedPoint>(512)

        val multiplyXfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.MULTIPLY)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            style = Paint.Style.FILL
        }
        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        var lastEdgeTint: Int = Int.MIN_VALUE
        var lastEdgeFilter: android.graphics.PorterDuffColorFilter? = null
        var lastCoreTint: Int = Int.MIN_VALUE
        var lastCoreFilter: android.graphics.PorterDuffColorFilter? = null

        fun ensureCapacity(required: Int) {
            if (required <= ribbonScratchCapacity) return
            var nextCap = ribbonScratchCapacity
            while (nextCap < required) {
                nextCap *= 2
            }
            ribbonScratchCapacity = nextCap
            scratchSx = FloatArray(nextCap)
            scratchSy = FloatArray(nextCap)
            scratchSp = FloatArray(nextCap)
            scratchLeftX = FloatArray(nextCap)
            scratchLeftY = FloatArray(nextCap)
            scratchRightX = FloatArray(nextCap)
            scratchRightY = FloatArray(nextCap)
        }

        fun getEdgeColorFilter(tint: Int): android.graphics.PorterDuffColorFilter {
            val cached = lastEdgeFilter
            if (cached != null && lastEdgeTint == tint) return cached
            return android.graphics.PorterDuffColorFilter(tint, android.graphics.PorterDuff.Mode.SRC_IN).also {
                lastEdgeTint = tint
                lastEdgeFilter = it
            }
        }

        fun getCoreColorFilter(tint: Int): android.graphics.PorterDuffColorFilter {
            val cached = lastCoreFilter
            if (cached != null && lastCoreTint == tint) return cached
            return android.graphics.PorterDuffColorFilter(tint, android.graphics.PorterDuff.Mode.SRC_IN).also {
                lastCoreTint = tint
                lastCoreFilter = it
            }
        }
    }

    private val threadScratch = object : ThreadLocal<RenderScratch>() {
        override fun initialValue(): RenderScratch = RenderScratch()
    }

    private fun scratch(): RenderScratch = threadScratch.get() ?: RenderScratch()

    /**
     * Hardware-accelerated zero-allocation direct live stroke renderer:
     * Renders the active in-progress stroke directly from in-memory [points] without String encoding/decoding,
     * applying the exact same taper and brush geometry as committed strokes for 100% live-to-saved visual parity!
     */
    private fun buildGradientShaderForPoints(
        points: List<NormalizedPoint>,
        width: Float,
        height: Float,
        preset: InkGradientPreset?
    ): Shader? {
        if (preset == null || points.isEmpty()) return null
        var minX = Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        for (i in points.indices) {
            val px = points[i].x * width
            val py = points[i].y * height
            if (px < minX) minX = px
            if (py < minY) minY = py
            if (px > maxX) maxX = px
            if (py > maxY) maxY = py
        }
        val spanX = maxX - minX
        val spanY = maxY - minY
        val x1 = if (spanX > 8f) maxX else minX + width * 0.22f
        val y1 = if (spanY > 8f) maxY else minY + height * 0.14f
        return LinearGradient(
            minX, minY, x1, y1,
            preset.colorsArgb,
            null,
            Shader.TileMode.MIRROR
        )
    }

    fun drawLiveStrokeDirectOnCanvas(
        canvas: Canvas,
        width: Float,
        height: Float,
        tool: AnnotationToolType,
        colorArgb: Int,
        strokeWidth: Float,
        opacity: Float,
        points: List<NormalizedPoint>,
        predictedTip: NormalizedPoint? = null,
        pencilGrade: PencilGrade = PencilGrade.B2,
        gradientPreset: InkGradientPreset? = null
    ) {
        if (points.isEmpty()) return
        val sc = scratch()
        val liveBuffer = sc.reusableLivePointsBuffer
        liveBuffer.clear()
        val n = points.size
        val applyLiveTaper = n >= 5 && (
            tool.isPenFamilyTool ||
                tool == AnnotationToolType.PENCIL ||
                tool == AnnotationToolType.MARKER
            )
        val isFountain = tool == AnnotationToolType.FOUNTAIN_PEN || tool == AnnotationToolType.BRUSH_PEN
        val isPinpoint = tool == AnnotationToolType.PINPOINT_PEN
        val isPencil = tool == AnnotationToolType.PENCIL

        for (i in 0 until n) {
            val pt = points[i]
            if (applyLiveTaper) {
                val env = when {
                    isPinpoint -> when {
                        i == 0 -> 0.84f
                        i == n - 1 -> 0.76f
                        else -> 1.0f
                    }
                    isPencil -> when {
                        i == 0 -> 0.72f
                        i == n - 1 -> 0.68f
                        else -> 1.0f
                    }
                    n >= 6 && i == 0 -> if (isFountain) 0.34f else 0.50f
                    n >= 6 && i == 1 -> if (isFountain) 0.60f else 0.74f
                    n >= 6 && i == 2 -> if (isFountain) 0.84f else 0.90f
                    n >= 5 && i == n - 1 -> if (isFountain) 0.24f else 0.38f
                    n >= 5 && i == n - 2 -> if (isFountain) 0.50f else 0.64f
                    n >= 6 && i == n - 3 -> if (isFountain) 0.76f else 0.84f
                    else -> 1.0f
                }
                val minP = when {
                    isPinpoint -> 0.68f
                    isFountain -> 0.20f
                    else -> 0.32f
                }
                liveBuffer.add(pt.copy(pressure = (pt.pressure * env).coerceAtLeast(minP)))
            } else {
                liveBuffer.add(pt)
            }
        }
        if (predictedTip != null && n >= 2) {
            val minP = when {
                isPinpoint -> 0.68f
                isFountain -> 0.20f
                else -> 0.30f
            }
            liveBuffer.add(
                predictedTip.copy(pressure = (predictedTip.pressure * (if (isFountain) 0.32f else 0.45f)).coerceAtLeast(minP))
            )
        }

        val baseAlpha = (opacity.coerceIn(0.01f, 1f) * 255f).toInt().coerceIn(2, 255)
        val scaledStroke = (strokeWidth * (width / 600f)).coerceAtLeast(1.2f)
        val gradShader = buildGradientShaderForPoints(liveBuffer, width, height, gradientPreset)
        val paint = sc.strokePaint.apply {
            xfermode = null
            shader = gradShader
            colorFilter = null
            pathEffect = null
            color = colorArgb
            alpha = baseAlpha
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            this.strokeWidth = scaledStroke
        }
        drawFreehandOrShapeToolPoints(
            canvas = canvas,
            width = width,
            height = height,
            tool = tool,
            colorArgb = colorArgb,
            baseAlpha = baseAlpha,
            opacity = opacity,
            scaledStroke = scaledStroke,
            points = liveBuffer,
            paint = paint,
            sc = sc,
            hasOpaqueBackdrop = true,
            pencilGrade = pencilGrade,
            gradientShader = gradShader
        )
        paint.shader = null
    }

    private fun drawRealisticGraphitePencilStroke(
        canvas: Canvas,
        fullPath: Path,
        colorArgb: Int,
        baseAlpha: Int,
        scaledStroke: Float,
        avgPressure: Float = 0.92f,
        avgTilt: Float = 0f,
        sc: RenderScratch = scratch(),
        pencilGrade: PencilGrade = PencilGrade.B2,
        gradientShader: Shader? = null
    ) {
        val r = Color.red(colorArgb)
        val g = Color.green(colorArgb)
        val b = Color.blue(colorArgb)
        val pressureMod = avgPressure.coerceIn(0.60f, 1.28f)
        val tiltWidthBoost = if (avgTilt > 0.15f) 1.0f + sin(avgTilt.toDouble()).toFloat() * 0.32f else 1.0f
        val effectiveStroke = (scaledStroke * pencilGrade.widthMult).coerceAtLeast(1.1f)

        // Pass 1: Outer fibrous paper-tooth grain rim (modulated by pencil hardness 2H..12B)
        val edgeAlpha = (baseAlpha * 0.70f * pencilGrade.alphaMult * pressureMod.coerceIn(0.75f, 1.12f))
            .toInt().coerceIn(4, 240)
        val edgeTint = Color.argb(edgeAlpha, r, g, b)
        val edgePaint = sc.edgePaint.apply {
            strokeWidth = (effectiveStroke * 1.18f * pressureMod * tiltWidthBoost).coerceAtLeast(1.5f)
            if (gradientShader != null) {
                shader = ComposeShader(gradientShader, pencilEdgeGrainShader, PorterDuff.Mode.DST_IN)
                colorFilter = null
                alpha = edgeAlpha
            } else {
                shader = pencilEdgeGrainShader
                colorFilter = sc.getEdgeColorFilter(edgeTint)
            }
            pathEffect = null
        }
        canvas.drawPath(fullPath, edgePaint)

        // Pass 2: Dense micro-porous graphite lead core
        val coreAlpha = (baseAlpha * 0.92f * pencilGrade.coreWeight * pressureMod.coerceIn(0.80f, 1.08f))
            .toInt().coerceIn(6, 255)
        val coreTint = Color.argb(coreAlpha, r, g, b)
        val corePaint = sc.corePaint.apply {
            strokeWidth = (effectiveStroke * 0.86f * pressureMod).coerceAtLeast(1.1f)
            if (gradientShader != null) {
                shader = ComposeShader(gradientShader, pencilCoreGrainShader, PorterDuff.Mode.DST_IN)
                colorFilter = null
                alpha = coreAlpha
            } else {
                shader = pencilCoreGrainShader
                colorFilter = sc.getCoreColorFilter(coreTint)
            }
            pathEffect = null
        }
        canvas.drawPath(fullPath, corePaint)

        // Pass 3 (6B..12B Rich-Velvet Carbon Core): richer soft dark carbon deposit for B6+ art pencils
        if (pencilGrade.coreWeight >= 1.05f) {
            val velvetAlpha = (baseAlpha * (pencilGrade.coreWeight - 0.82f) * 1.15f).toInt().coerceIn(18, 220)
            val darkFactor = 0.72f
            val velvetTint = Color.argb(
                velvetAlpha,
                (r * darkFactor).toInt(),
                (g * darkFactor).toInt(),
                (b * darkFactor).toInt()
            )
            val velvetPaint = sc.corePaint.apply {
                strokeWidth = (effectiveStroke * 0.62f * pressureMod).coerceAtLeast(0.95f)
                shader = pencilCoreGrainShader
                colorFilter = sc.getCoreColorFilter(velvetTint)
                pathEffect = null
            }
            canvas.drawPath(fullPath, velvetPaint)
        }
    }

    /**
     * Google Keep / Google Notes / Xiaomi Notes Dynamic Tapered "Cikon-Mota" Pen & Calligraphy Fountain Pen Renderer:
     * Builds a SINGLE closed variable-width C1 cubic/quadratic ribbon outline Path using thread-local buffers
     * and fills it in ONE GPU call (Paint.Style.FILL).
     * Uses exact per-point pressure & stylus orientation without double-tapering so live and saved strokes match 1:1!
     */
    private fun drawVariableWidthInkRibbon(
        canvas: Canvas,
        points: List<NormalizedPoint>,
        width: Float,
        height: Float,
        baseStrokePx: Float,
        colorArgb: Int,
        baseAlpha: Int,
        isFountainPen: Boolean,
        sc: RenderScratch = scratch(),
        gradientShader: Shader? = null
    ) {
        if (points.size < 2) return
        val n = points.size
        val baseRadius = (baseStrokePx * 0.50f).coerceAtLeast(0.75f)
        sc.ensureCapacity(n)

        val sx = sc.scratchSx
        val sy = sc.scratchSy
        val sp = sc.scratchSp
        val leftX = sc.scratchLeftX
        val leftY = sc.scratchLeftY
        val rightX = sc.scratchRightX
        val rightY = sc.scratchRightY

        for (i in 0 until n) {
            val pt = points[i]
            sx[i] = pt.x * width
            sy[i] = pt.y * height
            sp[i] = pt.pressure.coerceIn(0.20f, 1.48f)
        }

        // Default 38° calligraphic fountain nib angle (modulated by hardware stylus orientation when available)
        val defaultNibCos = 0.788f
        val defaultNibSin = 0.615f

        for (i in 0 until n) {
            val prevIdx = (i - 1).coerceAtLeast(0)
            val nextIdx = (i + 1).coerceAtMost(n - 1)
            var dx = sx[nextIdx] - sx[prevIdx]
            var dy = sy[nextIdx] - sy[prevIdx]
            val len = kotlin.math.hypot(dx, dy)
            if (len > 1e-3f) {
                dx /= len
                dy /= len
            } else {
                dx = 1f
                dy = 0f
            }
            val nx = -dy
            val ny = dx

            val ptOrient = points[i].orientation
            val nibCos = if (abs(ptOrient) > 0.01f) cos(ptOrient.toDouble()).toFloat() else defaultNibCos
            val nibSin = if (abs(ptOrient) > 0.01f) sin(ptOrient.toDouble()).toFloat() else defaultNibSin

            // Direction / nib modulation for "cikon-mota" expressive line variation
            val angleFactor = if (isFountainPen) {
                val cross = abs(dx * nibSin - dy * nibCos)
                (0.30f + 1.02f * cross).coerceIn(0.30f, 1.32f)
            } else {
                val cross = abs(dx * nibSin - dy * nibCos)
                (0.74f + 0.34f * cross).coerceIn(0.72f, 1.08f)
            }

            val pressureFactor = if (isFountainPen) {
                sp[i].coerceIn(0.22f, 1.38f)
            } else {
                sp[i].coerceIn(0.32f, 1.26f)
            }

            val r = (baseRadius * pressureFactor * angleFactor).coerceAtLeast(0.42f)
            leftX[i] = sx[i] + nx * r
            leftY[i] = sy[i] + ny * r
            rightX[i] = sx[i] - nx * r
            rightY[i] = sy[i] - ny * r
        }

        sc.reusableRibbonPath.reset()
        val ribbon = sc.reusableRibbonPath.apply {
            fillType = Path.FillType.WINDING
            moveTo(leftX[0], leftY[0])
            for (i in 1 until n) {
                val midX = (leftX[i - 1] + leftX[i]) * 0.5f
                val midY = (leftY[i - 1] + leftY[i]) * 0.5f
                quadTo(leftX[i - 1], leftY[i - 1], midX, midY)
            }
            lineTo(leftX[n - 1], leftY[n - 1])
            val tipDx = leftY[n - 1] - rightY[n - 1]
            val tipDy = rightX[n - 1] - leftX[n - 1]
            quadTo(
                sx[n - 1] + tipDx * 0.35f,
                sy[n - 1] + tipDy * 0.35f,
                rightX[n - 1],
                rightY[n - 1]
            )
            for (i in n - 2 downTo 0) {
                val midX = (rightX[i + 1] + rightX[i]) * 0.5f
                val midY = (rightY[i + 1] + rightY[i]) * 0.5f
                quadTo(rightX[i + 1], rightY[i + 1], midX, midY)
            }
            lineTo(rightX[0], rightY[0])
            val startDx = rightY[0] - leftY[0]
            val startDy = leftX[0] - rightX[0]
            quadTo(
                sx[0] + startDx * 0.35f,
                sy[0] + startDy * 0.35f,
                leftX[0],
                leftY[0]
            )
            close()
        }

        val fillPaint = sc.fillPaint.apply {
            style = Paint.Style.FILL
            color = colorArgb
            shader = gradientShader
            alpha = baseAlpha
        }
        canvas.drawPath(ribbon, fillPaint)
        fillPaint.shader = null
    }

    private fun drawFreehandOrShapeToolPoints(
        canvas: Canvas,
        width: Float,
        height: Float,
        tool: AnnotationToolType,
        colorArgb: Int,
        baseAlpha: Int,
        opacity: Float,
        scaledStroke: Float,
        points: List<NormalizedPoint>,
        paint: Paint,
        sc: RenderScratch = scratch(),
        hasOpaqueBackdrop: Boolean = true,
        pencilGrade: PencilGrade = PencilGrade.B2,
        gradientShader: Shader? = null
    ) {
        paint.shader = gradientShader
        when {
            tool.isFreehandInkTool -> {
                if (points.size == 1) {
                    val p = points.first()
                    if (tool == AnnotationToolType.PENCIL) {
                        val dotPath = sc.reusableDotPath.apply {
                            reset()
                            moveTo(p.x * width, p.y * height)
                            lineTo(p.x * width + 0.5f, p.y * height + 0.5f)
                        }
                        drawRealisticGraphitePencilStroke(
                            canvas = canvas,
                            fullPath = dotPath,
                            colorArgb = colorArgb,
                            baseAlpha = baseAlpha,
                            scaledStroke = scaledStroke,
                            avgPressure = p.pressure,
                            avgTilt = p.tilt,
                            sc = sc,
                            pencilGrade = pencilGrade,
                            gradientShader = gradientShader
                        )
                    } else {
                        paint.style = Paint.Style.FILL
                        paint.alpha = when (tool) {
                            AnnotationToolType.HIGHLIGHTER -> (opacity.coerceIn(0.01f, 1.0f) * 255f).toInt().coerceIn(2, 255)
                            else -> baseAlpha
                        }
                        val dotRadius = when (tool) {
                            AnnotationToolType.PINPOINT_PEN -> (scaledStroke * 0.36f).coerceAtLeast(0.8f)
                            AnnotationToolType.BALLPOINT_PEN -> (scaledStroke * 0.42f).coerceAtLeast(1.0f)
                            AnnotationToolType.BRUSH_PEN -> (scaledStroke * 0.65f).coerceAtLeast(1.8f)
                            else -> scaledStroke / 2f
                        }
                        canvas.drawCircle(p.x * width, p.y * height, dotRadius, paint)
                        paint.style = Paint.Style.STROKE
                    }
                } else {
                    when (tool) {
                        AnnotationToolType.PENCIL -> {
                            val fullPath = buildContinuousSmoothPath(points, width, height, sc)
                            var pSum = 0f
                            var tSum = 0f
                            for (i in points.indices) {
                                pSum += points[i].pressure
                                tSum += points[i].tilt
                            }
                            val avgP = pSum / points.size
                            val avgT = tSum / points.size
                            drawRealisticGraphitePencilStroke(
                                canvas = canvas,
                                fullPath = fullPath,
                                colorArgb = colorArgb,
                                baseAlpha = baseAlpha,
                                scaledStroke = scaledStroke,
                                avgPressure = avgP,
                                avgTilt = avgT,
                                sc = sc,
                                pencilGrade = pencilGrade,
                                gradientShader = gradientShader
                            )
                        }
                        AnnotationToolType.PINPOINT_PEN -> {
                            // Ultra-fine technical pinpoint needle nib (0.3mm precision uniform width, razor crisp ink)
                            val fullPath = buildContinuousSmoothPath(points, width, height, sc)
                            paint.style = Paint.Style.STROKE
                            paint.strokeCap = Paint.Cap.ROUND
                            paint.strokeJoin = Paint.Join.ROUND
                            paint.strokeWidth = (scaledStroke * 0.68f).coerceAtLeast(1.0f)
                            paint.alpha = baseAlpha
                            canvas.drawPath(fullPath, paint)
                        }
                        AnnotationToolType.BALLPOINT_PEN -> {
                            // Oil-based ballpoint: crisp center line with slight dry pressure variation
                            paint.style = Paint.Style.STROKE
                            paint.strokeCap = Paint.Cap.ROUND
                            paint.strokeJoin = Paint.Join.ROUND
                            paint.alpha = (baseAlpha * 0.90f).toInt().coerceIn(8, 245)
                            drawBatchedPressureBezier(canvas, points, width, height, (scaledStroke * 0.78f).coerceAtLeast(1.1f), paint, sc)
                        }
                        AnnotationToolType.GEL_PEN -> {
                            // Saturated smooth pigment gel pen with vivid opaque core
                            drawVariableWidthInkRibbon(
                                canvas = canvas,
                                points = points,
                                width = width,
                                height = height,
                                baseStrokePx = (scaledStroke * 0.98f).coerceAtLeast(1.6f),
                                colorArgb = colorArgb,
                                baseAlpha = baseAlpha,
                                isFountainPen = false,
                                sc = sc,
                                gradientShader = gradientShader
                            )
                            val fullPath = buildContinuousSmoothPath(points, width, height, sc)
                            val sheenPaint = sc.strokePaint.apply {
                                style = Paint.Style.STROKE
                                strokeCap = Paint.Cap.ROUND
                                strokeJoin = Paint.Join.ROUND
                                color = Color.WHITE
                                alpha = (baseAlpha * 0.14f).toInt().coerceIn(4, 38)
                                strokeWidth = (scaledStroke * 0.24f).coerceAtLeast(0.7f)
                                shader = null
                                colorFilter = null
                                pathEffect = null
                            }
                            canvas.drawPath(fullPath, sheenPaint)
                        }
                        AnnotationToolType.ROLLERBALL_PEN -> {
                            // Free-flowing wet liquid rollerball with micro ink-absorption feather rim
                            val fullPath = buildContinuousSmoothPath(points, width, height, sc)
                            val wetRimPaint = sc.strokePaint.apply {
                                style = Paint.Style.STROKE
                                strokeCap = Paint.Cap.ROUND
                                strokeJoin = Paint.Join.ROUND
                                color = colorArgb
                                alpha = (baseAlpha * 0.22f).toInt().coerceIn(4, 64)
                                strokeWidth = (scaledStroke * 1.18f).coerceAtLeast(1.8f)
                                shader = gradientShader
                                colorFilter = null
                                pathEffect = null
                            }
                            canvas.drawPath(fullPath, wetRimPaint)
                            drawVariableWidthInkRibbon(
                                canvas = canvas,
                                points = points,
                                width = width,
                                height = height,
                                baseStrokePx = scaledStroke * 0.92f,
                                colorArgb = colorArgb,
                                baseAlpha = baseAlpha,
                                isFountainPen = false,
                                sc = sc,
                                gradientShader = gradientShader
                            )
                        }
                        AnnotationToolType.PEN -> {
                            drawVariableWidthInkRibbon(
                                canvas = canvas,
                                points = points,
                                width = width,
                                height = height,
                                baseStrokePx = scaledStroke,
                                colorArgb = colorArgb,
                                baseAlpha = baseAlpha,
                                isFountainPen = false,
                                sc = sc,
                                gradientShader = gradientShader
                            )
                        }
                        AnnotationToolType.FOUNTAIN_PEN -> {
                            drawVariableWidthInkRibbon(
                                canvas = canvas,
                                points = points,
                                width = width,
                                height = height,
                                baseStrokePx = scaledStroke * 1.15f,
                                colorArgb = colorArgb,
                                baseAlpha = baseAlpha,
                                isFountainPen = true,
                                sc = sc,
                                gradientShader = gradientShader
                            )
                        }
                        AnnotationToolType.BRUSH_PEN -> {
                            // Soft calligraphy brush pen: rich tapered hairline-to-broad expressive stroke
                            drawVariableWidthInkRibbon(
                                canvas = canvas,
                                points = points,
                                width = width,
                                height = height,
                                baseStrokePx = scaledStroke * 1.38f,
                                colorArgb = colorArgb,
                                baseAlpha = (baseAlpha * 0.96f).toInt().coerceIn(8, 250),
                                isFountainPen = true,
                                sc = sc,
                                gradientShader = gradientShader
                            )
                        }
                        AnnotationToolType.HIGHLIGHTER -> {
                            val fullPath = buildContinuousSmoothPath(points, width, height, sc)
                            paint.style = Paint.Style.STROKE
                            paint.strokeCap = Paint.Cap.BUTT
                            paint.strokeJoin = Paint.Join.ROUND
                            paint.strokeWidth = scaledStroke
                            if (hasOpaqueBackdrop) {
                                paint.alpha = (opacity.coerceIn(0.01f, 1.0f) * 255f).toInt().coerceIn(2, 255)
                                paint.xfermode = sc.multiplyXfermode
                            } else {
                                // Transparent overlay bitmap (PDF flatten export): SRC_OVER avoids PorterDuff MULTIPLY vanishing on alpha=0!
                                paint.alpha = (opacity.coerceIn(0.01f, 0.55f) * 255f).toInt().coerceIn(2, 140)
                                paint.xfermode = null
                            }
                            canvas.drawPath(fullPath, paint)
                            paint.xfermode = null
                            paint.strokeCap = Paint.Cap.ROUND
                        }
                        else -> {
                            // MARKER: smooth felt-tip chisel stroke with subtle pressure responsiveness
                            paint.style = Paint.Style.STROKE
                            paint.strokeCap = Paint.Cap.ROUND
                            paint.strokeJoin = Paint.Join.ROUND
                            paint.alpha = (baseAlpha * 0.92f).toInt().coerceIn(2, 248)
                            drawBatchedPressureBezier(canvas, points, width, height, scaledStroke, paint, sc)
                        }
                    }
                }
            }
            tool == AnnotationToolType.LINE || tool == AnnotationToolType.UNDERLINE -> {
                val start = points.first()
                val end = points.last()
                canvas.drawLine(start.x * width, start.y * height, end.x * width, end.y * height, paint)
            }
            tool == AnnotationToolType.ARROW -> {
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
                canvas.drawLine(ex, ey, (ex - headLen * cos(a1)).toFloat(), (ey - headLen * sin(a1)).toFloat(), paint)
                canvas.drawLine(ex, ey, (ex - headLen * cos(a2)).toFloat(), (ey - headLen * sin(a2)).toFloat(), paint)
            }
            tool == AnnotationToolType.RECTANGLE -> {
                val start = points.first()
                val end = points.last()
                canvas.drawRect(
                    min(start.x, end.x) * width,
                    min(start.y, end.y) * height,
                    max(start.x, end.x) * width,
                    max(start.y, end.y) * height,
                    paint
                )
            }
            tool == AnnotationToolType.CIRCLE -> {
                val start = points.first()
                val end = points.last()
                sc.reusableRectF.set(
                    min(start.x, end.x) * width,
                    min(start.y, end.y) * height,
                    max(start.x, end.x) * width,
                    max(start.y, end.y) * height
                )
                canvas.drawOval(sc.reusableRectF, paint)
            }
            else -> {}
        }
    }

    /**
     * Builds a C1-continuous Quadratic/Catmull-Rom Bezier path through [points]
     * using a thread-local pre-allocated Path instance to avoid per-frame allocations.
     */
    private fun buildContinuousSmoothPath(
        points: List<NormalizedPoint>,
        width: Float,
        height: Float,
        sc: RenderScratch = scratch()
    ): Path {
        val path = sc.reusableSmoothPath
        path.reset()
        val n = points.size
        if (n == 0) return path
        val p0x = points[0].x * width
        val p0y = points[0].y * height
        path.moveTo(p0x, p0y)
        if (n == 1) {
            path.lineTo(p0x + 0.2f, p0y + 0.2f)
            return path
        }
        if (n == 2) {
            path.lineTo(points[1].x * width, points[1].y * height)
            return path
        }
        for (i in 1 until n) {
            val prev = points[i - 1]
            val curr = points[i]
            val prevX = prev.x * width
            val prevY = prev.y * height
            val midX = (prev.x + curr.x) * 0.5f * width
            val midY = (prev.y + curr.y) * 0.5f * height
            path.quadTo(prevX, prevY, midX, midY)
        }
        val lastPt = points.last()
        path.lineTo(lastPt.x * width, lastPt.y * height)
        return path
    }

    fun drawAnnotationsOnAndroidCanvas(
        canvas: Canvas,
        width: Float,
        height: Float,
        annotations: List<AnnotationEntity>,
        hasOpaqueBackdrop: Boolean = true
    ) {
        val sc = scratch()
        val paint = sc.strokePaint

        for (ann in annotations) {
            val tool = runCatching { AnnotationToolType.valueOf(ann.toolType) }
                .getOrDefault(AnnotationToolType.PEN)

            if (tool == AnnotationToolType.SIGNATURE) {
                drawSignatureAnnotation(canvas, width, height, ann, sc)
                continue
            }

            val points = getDecodedPointsFast(ann.pointsEncoded)
            if (points.isEmpty()) continue

            val gradPreset = InkGradientPreset.decodeFromAnnotation(ann.textContent)
            val gradShader = buildGradientShaderForPoints(points, width, height, gradPreset)
            val baseAlpha = (ann.opacity.coerceIn(0.01f, 1f) * 255f).toInt().coerceIn(2, 255)
            paint.xfermode = null
            paint.shader = gradShader
            paint.colorFilter = null
            paint.pathEffect = null
            paint.style = Paint.Style.STROKE
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = ann.colorArgb
            paint.alpha = baseAlpha
            val scaledStroke = (ann.strokeWidth * (width / 600f) * ann.scaleFactor).coerceAtLeast(1.2f)
            paint.strokeWidth = scaledStroke

            when {
                tool.isFreehandInkTool ||
                    tool == AnnotationToolType.LINE ||
                    tool == AnnotationToolType.UNDERLINE -> {
                    val grade = if (tool == AnnotationToolType.PENCIL) {
                        PencilGrade.decodeFromAnnotation(ann.textContent)
                    } else PencilGrade.B2
                    drawFreehandOrShapeToolPoints(
                        canvas = canvas,
                        width = width,
                        height = height,
                        tool = tool,
                        colorArgb = ann.colorArgb,
                        baseAlpha = baseAlpha,
                        opacity = ann.opacity,
                        scaledStroke = scaledStroke,
                        points = points,
                        paint = paint,
                        sc = sc,
                        hasOpaqueBackdrop = hasOpaqueBackdrop,
                        pencilGrade = grade,
                        gradientShader = gradShader
                    )
                    paint.shader = null
                }
                else -> when (tool) {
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
                    canvas.drawLine(ex, ey, (ex - headLen * cos(a1)).toFloat(), (ey - headLen * sin(a1)).toFloat(), paint)
                    canvas.drawLine(ex, ey, (ex - headLen * cos(a2)).toFloat(), (ey - headLen * sin(a2)).toFloat(), paint)
                }
                AnnotationToolType.RECTANGLE -> {
                    val start = points.first()
                    val end = points.last()
                    canvas.drawRect(
                        min(start.x, end.x) * width,
                        min(start.y, end.y) * height,
                        max(start.x, end.x) * width,
                        max(start.y, end.y) * height,
                        paint
                    )
                }
                AnnotationToolType.CIRCLE -> {
                    val start = points.first()
                    val end = points.last()
                    sc.reusableRectF.set(
                        min(start.x, end.x) * width,
                        min(start.y, end.y) * height,
                        max(start.x, end.x) * width,
                        max(start.y, end.y) * height
                    )
                    canvas.drawOval(sc.reusableRectF, paint)
                }
                AnnotationToolType.TEXT -> {
                    val anchor = points.first()
                    val isRich = TextEditPayload.isEncoded(ann.textContent)
                    if (isRich) {
                        val payload = TextEditPayload.decode(ann.textContent)
                        val displayText = payload.editedText.ifBlank { "Note" }
                        val containsBengali = displayText.any { it in '\u0980'..'\u09FF' }
                        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                            color = ann.colorArgb
                            alpha = baseAlpha
                            textSize = (ann.strokeWidth * (width / 550f) * ann.scaleFactor).coerceAtLeast(12f)
                            typeface = resolveEditTypeface(payload)
                            isFakeBoldText = payload.isBold
                            if (payload.isItalic && containsBengali) {
                                textSkewX = -0.18f
                            }
                            isUnderlineText = payload.isUnderline
                            isStrikeThruText = payload.isStrikethrough
                            letterSpacing = payload.letterSpacingEm
                        }
                        val styledText = buildStyledSpannable(payload.copy(editedText = displayText))
                        val hasBoxBounds = points.size >= 2
                        val boxMinX = if (hasBoxBounds) min(points.first().x, points.last().x) else anchor.x
                        val boxMaxX = if (hasBoxBounds) max(points.first().x, points.last().x) else 0.96f
                        val expandPx = payload.widthExpandNorm * width
                        val rawBoxW = if (hasBoxBounds) {
                            (boxMaxX - boxMinX) * width + max(0f, expandPx)
                        } else {
                            width * max(0.42f, 1f - anchor.x) - width * 0.04f
                        }
                        val maxWidthPx = rawBoxW.coerceAtMost(width - boxMinX * width - width * 0.02f)
                            .toInt()
                            .coerceAtLeast((width * 0.22f).toInt().coerceAtLeast(120))
                        val staticAlign = when (payload.alignment) {
                            TextEditAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
                            TextEditAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                            TextEditAlignment.LEFT -> Layout.Alignment.ALIGN_NORMAL
                        }
                        val layout = StaticLayout.Builder.obtain(
                            styledText,
                            0,
                            styledText.length,
                            textPaint,
                            maxWidthPx
                        )
                            .setAlignment(staticAlign)
                            .setLineSpacing(0f, payload.lineSpacingMult.coerceIn(0.85f, 1.8f))
                            .setIncludePad(containsBengali)
                            .build()

                        val drawX = boxMinX * width
                        val drawY = (if (hasBoxBounds) min(points.first().y, points.last().y) else anchor.y) * height
                        if (Color.alpha(payload.bgColorArgb) > 0 && payload.bgColorArgb != 0xFFFFFFFF.toInt()) {
                            // Draw neat rounded sentence background pill if user chose a colored background
                            var maxLineW = 0f
                            for (ln in 0 until layout.lineCount) {
                                maxLineW = max(maxLineW, layout.getLineWidth(ln))
                            }
                            val bgPadX = width * 0.010f
                            val bgPadY = height * 0.005f
                            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.FILL
                                color = payload.bgColorArgb
                            }
                            canvas.drawRoundRect(
                                RectF(
                                    (drawX - bgPadX).coerceAtLeast(0f),
                                    (drawY - bgPadY).coerceAtLeast(0f),
                                    (drawX + maxLineW + bgPadX).coerceAtMost(width),
                                    (drawY + layout.height + bgPadY).coerceAtMost(height)
                                ),
                                8f,
                                8f,
                                bgPaint
                            )
                        }
                        canvas.save()
                        canvas.translate(drawX, drawY)
                        layout.draw(canvas)
                        canvas.restore()
                    } else {
                        val displayText = ann.textContent.ifBlank { "Note" }
                        val containsBengali = displayText.any { it in '\u0980'..'\u09FF' }
                        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                            color = ann.colorArgb
                            alpha = baseAlpha
                            textSize = (ann.strokeWidth * (width / 550f) * ann.scaleFactor).coerceAtLeast(14f)
                            typeface = if (containsBengali) notoSansBengali else plusJakartaSans
                        }
                        val hasBoxBounds = points.size >= 2
                        val boxMinX = if (hasBoxBounds) min(points.first().x, points.last().x) else anchor.x
                        val boxMaxX = if (hasBoxBounds) max(points.first().x, points.last().x) else 0.96f
                        val rawBoxW = if (hasBoxBounds) (boxMaxX - boxMinX) * width else (width * max(0.42f, 1f - anchor.x) - width * 0.04f)
                        val maxWidthPx = rawBoxW.coerceAtMost(width - boxMinX * width - width * 0.02f)
                            .toInt()
                            .coerceAtLeast((width * 0.22f).toInt().coerceAtLeast(120))
                        val layout = StaticLayout.Builder.obtain(
                            displayText,
                            0,
                            displayText.length,
                            textPaint,
                            maxWidthPx
                        ).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
                        val drawY = (if (hasBoxBounds) min(points.first().y, points.last().y) else anchor.y) * height
                        canvas.save()
                        canvas.translate(boxMinX * width, drawY)
                        layout.draw(canvas)
                        canvas.restore()
                    }
                }
                AnnotationToolType.TEXT_EDIT -> {
                    // Pro In-Place Seamless Bengali & English PDF Text Replacement Patch (Whole Line + Per-Word Rich Spans!)
                    val payload = TextEditPayload.decode(ann.textContent)
                    val p0 = points.first()
                    val p1 = points.lastOrNull() ?: NormalizedPoint((p0.x + 0.55f).coerceAtMost(0.96f), (p0.y + 0.045f).coerceAtMost(0.98f))
                    val padScale = payload.bgFeatherPad.coerceIn(0.4f, 2.5f)
                    val padX = width * 0.0065f * padScale
                    val padY = height * 0.0045f * padScale
                    val dxPx = payload.offsetXNorm * width
                    val dyPx = payload.offsetYNorm * height
                    val expandPx = payload.widthExpandNorm * width

                    val coverLeft = (min(p0.x, p1.x) * width - padX).coerceAtLeast(0f)
                    val coverTop = (min(p0.y, p1.y) * height - padY).coerceAtLeast(0f)
                    val coverRight = (max(p0.x, p1.x) * width + padX + max(0f, expandPx)).coerceAtMost(width)
                    val baseCoverBottom = (max(p0.y, p1.y) * height + padY).coerceAtMost(height)

                    // Prepare crisp HarfBuzz-shaped Bengali + English TextPaint
                    val containsBengali = payload.editedText.any { it in '\u0980'..'\u09FF' }
                    val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                        color = ann.colorArgb
                        textSize = (ann.strokeWidth * (width / 595f) * ann.scaleFactor).coerceAtLeast(9f)
                        typeface = resolveEditTypeface(payload)
                        isFakeBoldText = payload.isBold
                        // Static Noto Bengali TTF has no separate italic face -> apply subtle calligraphic skew
                        if (payload.isItalic && containsBengali) {
                            textSkewX = -0.18f
                        }
                        isUnderlineText = payload.isUnderline
                        isStrikeThruText = payload.isStrikethrough
                        letterSpacing = payload.letterSpacingEm
                    }

                    val textLeft = (coverLeft + padX * 0.45f + dxPx).coerceIn(0f, width - 32f)
                    val textTop = (coverTop + padY * 0.35f + dyPx).coerceIn(0f, height - 20f)
                    val availableW = ((coverRight - coverLeft - padX * 0.8f) + expandPx)
                        .coerceAtLeast(width * 0.14f)
                        .coerceAtMost(width - textLeft - 4f)
                    val boxWidthPx = availableW.toInt().coerceAtLeast(48)

                    val staticAlign = when (payload.alignment) {
                        TextEditAlignment.CENTER -> Layout.Alignment.ALIGN_CENTER
                        TextEditAlignment.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
                        TextEditAlignment.LEFT -> Layout.Alignment.ALIGN_NORMAL
                    }

                    val styledSpannable = buildStyledSpannable(payload)
                    val layout = StaticLayout.Builder.obtain(
                        styledSpannable,
                        0,
                        styledSpannable.length,
                        textPaint,
                        boxWidthPx
                    )
                        .setAlignment(staticAlign)
                        .setLineSpacing(0f, payload.lineSpacingMult.coerceIn(0.85f, 1.8f))
                        .setIncludePad(containsBengali)
                        .build()

                    // Auto-extend background cover rect slightly if edited Bangla/English text grew taller
                    val effectiveBottom = max(baseCoverBottom, (textTop + layout.height + padY * 0.5f)).coerceAtMost(height)
                    val effectiveRight = max(coverRight, (textLeft + boxWidthPx + padX * 0.4f)).coerceAtMost(width)

                    // 1. Seamless rounded background cover-up matching sampled PDF paper/banner color
                    if (Color.alpha(payload.bgColorArgb) > 0) {
                        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.FILL
                            color = payload.bgColorArgb
                        }
                        canvas.drawRoundRect(
                            RectF(coverLeft, coverTop, effectiveRight, effectiveBottom),
                            3.5f,
                            3.5f,
                            bgPaint
                        )
                    }

                    // 2. Render crisp HarfBuzz Bengali + English typography with per-word rich spans
                    canvas.save()
                    canvas.translate(textLeft, textTop)
                    layout.draw(canvas)
                    canvas.restore()
                }
                AnnotationToolType.STAMP -> {
                    val anchor = points.first()
                    val cx = anchor.x * width
                    val cy = anchor.y * height

                    // Uploaded Transparent PNG Custom Stamp / Official Seal OR Copied Region Image Snippet
                    if (TransparentAssetProcessor.isImageEncoded(ann.textContent)) {
                        val imgPath = TransparentAssetProcessor.extractImagePath(ann.textContent)
                        val stampBmp = loadOverlayBitmap(imgPath)
                        if (stampBmp != null && !stampBmp.isRecycled) {
                            val dstRect = if (points.size >= 2) {
                                val minX = points.minOf { it.x } * width
                                val maxX = points.maxOf { it.x } * width
                                val minY = points.minOf { it.y } * height
                                val maxY = points.maxOf { it.y } * height
                                RectF(minX, minY, max(maxX, minX + 4f), max(maxY, minY + 4f))
                            } else {
                                val bmpAspect = stampBmp.width.toFloat() / stampBmp.height.toFloat().coerceAtLeast(1f)
                                val maxDim = width * 0.30f * ann.scaleFactor
                                val drawW: Float
                                val drawH: Float
                                if (bmpAspect >= 1f) {
                                    drawW = maxDim
                                    drawH = maxDim / bmpAspect
                                } else {
                                    drawH = maxDim
                                    drawW = maxDim * bmpAspect
                                }
                                RectF(
                                    cx - drawW * 0.5f,
                                    cy - drawH * 0.5f,
                                    cx + drawW * 0.5f,
                                    cy + drawH * 0.5f
                                )
                            }
                            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                alpha = (ann.opacity * 255).toInt().coerceIn(40, 255)
                            }
                            canvas.drawBitmap(stampBmp, null, dstRect, bmpPaint)
                        }
                        continue
                    }

                    // WPS Office-style crisp double-bordered vector rubber stamp (Rectangle / Pill / Round Seal)
                    val payload = StampPayload.decode(ann.textContent)
                    val stampW = width * 0.30f * ann.scaleFactor
                    val stampH = when (payload.frameShape) {
                        StampFrameShape.CIRCLE -> stampW * 0.86f
                        StampFrameShape.PILL -> stampW * (if (payload.subLabel.isNotBlank()) 0.36f else 0.28f)
                        StampFrameShape.RECTANGLE -> stampW * (if (payload.subLabel.isNotBlank()) 0.38f else 0.30f)
                    }

                    canvas.save()
                    canvas.translate(cx, cy)
                    canvas.rotate(if (payload.frameShape == StampFrameShape.CIRCLE) -6f else -10f)

                    val fillBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = ann.colorArgb
                        alpha = (ann.opacity * 28f).toInt().coerceIn(10, 42)
                        style = Paint.Style.FILL
                    }
                    val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = ann.colorArgb
                        alpha = (ann.opacity * 235).toInt().coerceIn(70, 255)
                        style = Paint.Style.STROKE
                        strokeWidth = (stampW * 0.022f).coerceAtLeast(2.5f)
                    }
                    val innerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = ann.colorArgb
                        alpha = (ann.opacity * 210).toInt().coerceIn(60, 255)
                        style = Paint.Style.STROKE
                        strokeWidth = (stampW * 0.009f).coerceAtLeast(1.2f)
                    }

                    when (payload.frameShape) {
                        StampFrameShape.CIRCLE -> {
                            val rOuter = stampW * 0.44f
                            val rInner = rOuter * 0.86f
                            canvas.drawCircle(0f, 0f, rOuter, fillBg)
                            canvas.drawCircle(0f, 0f, rOuter, outerBorder)
                            canvas.drawCircle(0f, 0f, rInner, innerBorder)
                            // Center ribbon band
                            val bandHalfH = rInner * 0.34f
                            canvas.drawLine(-rInner * 0.92f, -bandHalfH, rInner * 0.92f, -bandHalfH, innerBorder)
                            canvas.drawLine(-rInner * 0.92f, bandHalfH, rInner * 0.92f, bandHalfH, innerBorder)
                        }
                        StampFrameShape.PILL -> {
                            val rectOuter = RectF(-stampW / 2f, -stampH / 2f, stampW / 2f, stampH / 2f)
                            val inset = stampW * 0.03f
                            val rectInner = RectF(-stampW / 2f + inset, -stampH / 2f + inset, stampW / 2f - inset, stampH / 2f - inset)
                            val rad = stampH * 0.5f
                            canvas.drawRoundRect(rectOuter, rad, rad, fillBg)
                            canvas.drawRoundRect(rectOuter, rad, rad, outerBorder)
                            canvas.drawRoundRect(rectInner, (rad - inset).coerceAtLeast(4f), (rad - inset).coerceAtLeast(4f), innerBorder)
                        }
                        StampFrameShape.RECTANGLE -> {
                            val rectOuter = RectF(-stampW / 2f, -stampH / 2f, stampW / 2f, stampH / 2f)
                            val inset = stampW * 0.03f
                            val rectInner = RectF(-stampW / 2f + inset, -stampH / 2f + inset, stampW / 2f - inset, stampH / 2f - inset)
                            canvas.drawRoundRect(rectOuter, 12f, 12f, fillBg)
                            canvas.drawRoundRect(rectOuter, 12f, 12f, outerBorder)
                            canvas.drawRoundRect(rectInner, 8f, 8f, innerBorder)
                        }
                    }

                    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = ann.colorArgb
                        alpha = (ann.opacity * 240).toInt().coerceIn(80, 255)
                        textAlign = Paint.Align.CENTER
                        typeface = Typeface.create(plusJakartaSans, Typeface.BOLD)
                        val sizeScale = if (payload.frameShape == StampFrameShape.CIRCLE) 0.24f else if (payload.subLabel.isNotBlank()) 0.40f else 0.50f
                        textSize = (stampH * sizeScale).coerceAtLeast(13f)
                        letterSpacing = 0.08f
                    }
                    val yOffset = when {
                        payload.frameShape == StampFrameShape.CIRCLE && payload.subLabel.isNotBlank() -> -stampH * 0.01f
                        payload.frameShape == StampFrameShape.CIRCLE -> stampH * 0.09f
                        payload.subLabel.isNotBlank() -> -stampH * 0.04f
                        else -> stampH * 0.17f
                    }
                    canvas.drawText(payload.label.uppercase(), 0f, yOffset, titlePaint)

                    if (payload.subLabel.isNotBlank()) {
                        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = ann.colorArgb
                            alpha = (ann.opacity * 210).toInt().coerceIn(70, 255)
                            textAlign = Paint.Align.CENTER
                            typeface = jetBrainsMono
                            val subScale = if (payload.frameShape == StampFrameShape.CIRCLE) 0.14f else 0.22f
                            textSize = (stampH * subScale).coerceAtLeast(8.5f)
                        }
                        val subY = if (payload.frameShape == StampFrameShape.CIRCLE) stampH * 0.27f else stampH * 0.28f
                        canvas.drawText(payload.subLabel, 0f, subY, subPaint)
                    }
                    canvas.restore()
                }
                AnnotationToolType.STICKY_NOTE -> {
                    val anchor = points.first()
                    val payload = StickyNotePayload.decode(ann.textContent, ann.colorArgb)
                    val (boxWNorm, boxHNorm) = payload.computeBoxSizeNorm(ann.scaleFactor)
                    val cx = anchor.x * width
                    val cy = anchor.y * height
                    val boxW = (boxWNorm * width).coerceAtLeast(44f)
                    val boxH = (boxHNorm * height).coerceAtLeast(28f)
                    val noteAlpha = (ann.opacity.coerceIn(0.15f, 1.0f) * 255f).toInt().coerceIn(38, 255)

                    // 1. Draw Logic-Gate Orthogonal Wire Connector to Bound Word/Line FIRST so note body overlaps cleanly!
                    if (payload.hasConnector) {
                        val tx = payload.anchorXNorm * width
                        val ty = payload.anchorYNorm * height
                        val noteCenterX = cx + boxW * 0.5f
                        val noteCenterY = cy + boxH * 0.5f
                        val exitRight = tx >= noteCenterX
                        val portX = if (exitRight) cx + boxW else cx
                        val portY = noteCenterY
                        val elbowX = if (abs(tx - portX) > 20f) {
                            portX + (tx - portX) * 0.42f
                        } else {
                            portX + (if (exitRight) 14f else -14f)
                        }

                        val wirePath = Path().apply {
                            moveTo(portX, portY)
                            lineTo(elbowX, portY)
                            lineTo(elbowX, ty)
                            lineTo(tx, ty)
                        }
                        val wireGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeJoin = Paint.Join.ROUND
                            strokeCap = Paint.Cap.ROUND
                            strokeWidth = (width * 0.0085f).coerceIn(4f, 9f)
                            color = payload.connectorColorArgb
                            alpha = (noteAlpha * 0.24f).toInt().coerceIn(16, 70)
                        }
                        val wireCore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeJoin = Paint.Join.ROUND
                            strokeCap = Paint.Cap.ROUND
                            strokeWidth = (width * 0.0036f).coerceIn(1.8f, 3.8f)
                            color = payload.connectorColorArgb
                            alpha = noteAlpha
                        }
                        canvas.drawPath(wirePath, wireGlow)
                        canvas.drawPath(wirePath, wireCore)

                        // Circuit Port Node on sticky edge + Logic Terminal Halo on bound line/word
                        val nodeR = (width * 0.0062f).coerceIn(3.5f, 6.8f)
                        val nodeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.FILL
                            color = payload.connectorColorArgb
                            alpha = noteAlpha
                        }
                        val nodeCenterWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.FILL
                            color = Color.WHITE
                            alpha = noteAlpha
                        }
                        canvas.drawCircle(portX, portY, nodeR, nodeFill)
                        canvas.drawCircle(portX, portY, nodeR * 0.45f, nodeCenterWhite)

                        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            style = Paint.Style.STROKE
                            strokeWidth = (nodeR * 0.45f).coerceAtLeast(1.4f)
                            color = payload.connectorColorArgb
                            alpha = (noteAlpha * 0.85f).toInt()
                        }
                        canvas.drawCircle(tx, ty, nodeR * 1.45f, haloPaint)
                        canvas.drawCircle(tx, ty, nodeR * 0.72f, nodeFill)
                    }

                    // 2. Compute fill & auto-darkened crisp border from sticky background color
                    val bgArgb = payload.bgColorArgb
                    val r = Color.red(bgArgb)
                    val g = Color.green(bgArgb)
                    val b = Color.blue(bgArgb)
                    val borderArgb = Color.rgb(
                        (r * 0.70f).toInt().coerceIn(0, 255),
                        (g * 0.68f).toInt().coerceIn(0, 255),
                        (b * 0.62f).toInt().coerceIn(0, 255)
                    )
                    val foldArgb = Color.rgb(
                        (r * 0.82f).toInt().coerceIn(0, 255),
                        (g * 0.80f).toInt().coerceIn(0, 255),
                        (b * 0.74f).toInt().coerceIn(0, 255)
                    )

                    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = Color.argb((noteAlpha * 0.16f).toInt().coerceIn(8, 45), 15, 23, 42)
                    }
                    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = bgArgb
                        alpha = noteAlpha
                    }
                    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.STROKE
                        strokeWidth = (width * 0.0028f).coerceIn(1.5f, 3.0f)
                        color = borderArgb
                        alpha = noteAlpha
                    }
                    val rect = RectF(cx, cy, cx + boxW, cy + boxH)
                    val shadowRect = RectF(cx + 2f, cy + 3f, cx + boxW + 2f, cy + boxH + 3f)

                    when (payload.shape) {
                        StickyNoteShape.RECTANGLE -> {
                            canvas.drawRoundRect(shadowRect, 4f, 4f, shadowPaint)
                            canvas.drawRoundRect(rect, 4f, 4f, fillPaint)
                            canvas.drawRoundRect(rect, 4f, 4f, borderPaint)
                        }
                        StickyNoteShape.ROUNDED -> {
                            val rad = (min(boxW, boxH) * 0.22f).coerceIn(8f, 20f)
                            canvas.drawRoundRect(shadowRect, rad, rad, shadowPaint)
                            canvas.drawRoundRect(rect, rad, rad, fillPaint)
                            canvas.drawRoundRect(rect, rad, rad, borderPaint)
                        }
                        StickyNoteShape.PILL -> {
                            val rad = boxH * 0.5f
                            canvas.drawRoundRect(shadowRect, rad, rad, shadowPaint)
                            canvas.drawRoundRect(rect, rad, rad, fillPaint)
                            canvas.drawRoundRect(rect, rad, rad, borderPaint)
                        }
                        StickyNoteShape.CIRCLE -> {
                            canvas.drawOval(shadowRect, shadowPaint)
                            canvas.drawOval(rect, fillPaint)
                            canvas.drawOval(rect, borderPaint)
                        }
                        StickyNoteShape.HEXAGON -> {
                            val cut = (boxW * 0.14f).coerceIn(8f, boxH * 0.45f)
                            val hexPath = Path().apply {
                                moveTo(cx + cut, cy)
                                lineTo(cx + boxW - cut, cy)
                                lineTo(cx + boxW, cy + boxH * 0.5f)
                                lineTo(cx + boxW - cut, cy + boxH)
                                lineTo(cx + cut, cy + boxH)
                                lineTo(cx, cy + boxH * 0.5f)
                                close()
                            }
                            canvas.save()
                            canvas.translate(2f, 3f)
                            canvas.drawPath(hexPath, shadowPaint)
                            canvas.restore()
                            canvas.drawPath(hexPath, fillPaint)
                            canvas.drawPath(hexPath, borderPaint)
                        }
                        StickyNoteShape.CALLOUT -> {
                            val rad = (min(boxW, boxH) * 0.20f).coerceIn(8f, 16f)
                            val tailH = (boxH * 0.22f).coerceIn(5f, 12f)
                            val bodyBottom = cy + boxH - tailH
                            val bodyRect = RectF(cx, cy, cx + boxW, bodyBottom)
                            val tailPath = Path().apply {
                                moveTo(cx + boxW * 0.22f, bodyBottom - 1f)
                                lineTo(cx + boxW * 0.14f, cy + boxH)
                                lineTo(cx + boxW * 0.38f, bodyBottom - 1f)
                                close()
                            }
                            canvas.drawRoundRect(RectF(cx + 2f, cy + 3f, cx + boxW + 2f, bodyBottom + 3f), rad, rad, shadowPaint)
                            canvas.drawRoundRect(bodyRect, rad, rad, fillPaint)
                            canvas.drawPath(tailPath, fillPaint)
                            canvas.drawRoundRect(bodyRect, rad, rad, borderPaint)
                            canvas.drawPath(tailPath, borderPaint)
                        }
                        StickyNoteShape.FOLDED -> {
                            val foldSize = (min(boxW, boxH) * 0.24f).coerceIn(7f, 16f)
                            val bodyPath = Path().apply {
                                moveTo(cx, cy)
                                lineTo(cx + boxW - foldSize, cy)
                                lineTo(cx + boxW, cy + foldSize)
                                lineTo(cx + boxW, cy + boxH)
                                lineTo(cx, cy + boxH)
                                close()
                            }
                            val foldPath = Path().apply {
                                moveTo(cx + boxW - foldSize, cy)
                                lineTo(cx + boxW - foldSize, cy + foldSize)
                                lineTo(cx + boxW, cy + foldSize)
                                close()
                            }
                            canvas.save()
                            canvas.translate(2f, 3f)
                            canvas.drawPath(bodyPath, shadowPaint)
                            canvas.restore()
                            canvas.drawPath(bodyPath, fillPaint)
                            val foldFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                                style = Paint.Style.FILL
                                color = foldArgb
                                alpha = noteAlpha
                            }
                            canvas.drawPath(foldPath, foldFill)
                            canvas.drawPath(bodyPath, borderPaint)
                            canvas.drawPath(foldPath, borderPaint)
                        }
                    }

                    // 3. Draw Note Text centered nicely inside compact box
                    val displayNoteText = payload.text.ifBlank { "Note" }
                    val containsBangla = displayNoteText.any { it in '\u0980'..'\u09FF' }
                    val padH = when (payload.shape) {
                        StickyNoteShape.CIRCLE, StickyNoteShape.HEXAGON -> boxW * 0.16f
                        StickyNoteShape.PILL -> boxW * 0.14f
                        else -> (boxW * 0.10f).coerceIn(6f, 14f)
                    }
                    val padTop = when (payload.shape) {
                        StickyNoteShape.CIRCLE -> boxH * 0.16f
                        else -> (boxH * 0.14f).coerceIn(4f, 10f)
                    }
                    val availW = (boxW - padH * 2f).toInt().coerceAtLeast(24)
                    val noteTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
                        color = payload.textColorArgb
                        alpha = noteAlpha
                        textSize = (width * 0.0175f * ann.scaleFactor.coerceIn(0.6f, 2.6f)).coerceIn(9.5f, 24f)
                        typeface = if (containsBangla) notoSansBengali else plusJakartaSans
                    }
                    val align = if (payload.shape == StickyNoteShape.CIRCLE || payload.shape == StickyNoteShape.PILL || displayNoteText.length <= 14) {
                        Layout.Alignment.ALIGN_CENTER
                    } else {
                        Layout.Alignment.ALIGN_NORMAL
                    }
                    val layout = StaticLayout.Builder.obtain(
                        displayNoteText,
                        0,
                        displayNoteText.length,
                        noteTextPaint,
                        availW
                    )
                        .setAlignment(align)
                        .setIncludePad(containsBangla)
                        .build()
                    val availH = if (payload.shape == StickyNoteShape.CALLOUT) boxH * 0.78f - padTop else boxH - padTop * 2f
                    val drawTopY = cy + padTop + ((availH - layout.height) * 0.5f).coerceAtLeast(0f)
                    canvas.save()
                    canvas.clipRect(cx + 2f, cy + 2f, cx + boxW - 2f, cy + boxH - 2f)
                    canvas.translate(cx + padH, drawTopY)
                    layout.draw(canvas)
                    canvas.restore()
                }
                else -> {}
            }
            }
        }
    }

    /**
     * Ultra-fast GPU batched Bezier stroke renderer: groups consecutive curve segments with similar
     * pressure into a single Path so GPU draw calls drop by ~10x while keeping butter-smooth tapering!
     */
    private fun drawBatchedPressureBezier(
        canvas: Canvas,
        points: List<NormalizedPoint>,
        width: Float,
        height: Float,
        baseStrokePx: Float,
        paint: Paint,
        sc: RenderScratch = scratch()
    ) {
        if (points.size < 2) return
        val batchPath = sc.reusableBatchPath
        batchPath.reset()
        var prevMidX = points[0].x * width
        var prevMidY = points[0].y * height
        var batchPressure = ((points[0].pressure + points[1].pressure) * 0.5f).coerceIn(0.42f, 1.48f)
        batchPath.moveTo(prevMidX, prevMidY)

        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val curr = points[i]
            val px = prev.x * width
            val py = prev.y * height
            val midX = (prev.x + curr.x) * 0.5f * width
            val midY = (prev.y + curr.y) * 0.5f * height
            val avgPressure = ((prev.pressure + curr.pressure) * 0.5f).coerceIn(0.42f, 1.48f)

            if (abs(avgPressure - batchPressure) > 0.11f) {
                paint.strokeWidth = (baseStrokePx * batchPressure).coerceAtLeast(1.1f)
                canvas.drawPath(batchPath, paint)
                batchPath.reset()
                batchPath.moveTo(prevMidX, prevMidY)
                batchPressure = avgPressure
            }
            batchPath.quadTo(px, py, midX, midY)
            prevMidX = midX
            prevMidY = midY
        }
        val last = points.last()
        batchPath.lineTo(last.x * width, last.y * height)
        paint.strokeWidth = (baseStrokePx * batchPressure).coerceAtLeast(1.1f)
        canvas.drawPath(batchPath, paint)
    }

    /**
     * Builds a rich SpannableStringBuilder supporting whole-line highlight AND per-word
     * Bold, Italic, Big/Small size scale, Ink Color, and Word Highlight/Background Color!
     */
    private fun buildStyledSpannable(payload: TextEditPayload): CharSequence {
        val text = payload.editedText
        if (payload.highlightColorArgb == 0 && payload.wordStyles.isEmpty()) {
            return text
        }
        val ssb = SpannableStringBuilder(text)
        if (payload.highlightColorArgb != 0 && ssb.isNotEmpty()) {
            ssb.setSpan(
                BackgroundColorSpan(payload.highlightColorArgb),
                0,
                ssb.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        if (payload.wordStyles.isNotEmpty() && text.isNotBlank()) {
            val styleMap = payload.wordStyles.associateBy { it.wordIndex }
            val wordMatches = Regex("\\S+").findAll(text).toList()
            for ((idx, match) in wordMatches.withIndex()) {
                val ws = styleMap[idx] ?: continue
                val start = match.range.first
                val end = (match.range.last + 1).coerceAtMost(ssb.length)
                if (start >= end) continue

                val effBold = ws.isBold ?: payload.isBold
                val effItalic = ws.isItalic ?: payload.isItalic
                val styleInt = when {
                    effBold && effItalic -> Typeface.BOLD_ITALIC
                    effBold -> Typeface.BOLD
                    effItalic -> Typeface.ITALIC
                    else -> Typeface.NORMAL
                }
                if (ws.isBold != null || ws.isItalic != null) {
                    ssb.setSpan(StyleSpan(styleInt), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                if (abs(ws.sizeScale - 1.0f) >= 0.02f) {
                    ssb.setSpan(
                        RelativeSizeSpan(ws.sizeScale.coerceIn(0.55f, 2.4f)),
                        start,
                        end,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
                ws.inkColorArgb?.let { col ->
                    ssb.setSpan(ForegroundColorSpan(col), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                ws.bgColorArgb?.let { bgCol ->
                    if (Color.alpha(bgCol) > 0) {
                        ssb.setSpan(BackgroundColorSpan(bgCol), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    }
                }
            }
        }
        return ssb
    }

    private fun drawSignatureAnnotation(
        canvas: Canvas,
        width: Float,
        height: Float,
        ann: AnnotationEntity,
        sc: RenderScratch = scratch()
    ) {
        // pointsEncoded stores anchor center (first point); textContent stores either IMG:<pngPath> or normalized vector multi-strokes
        val anchor = ann.getPoints().firstOrNull() ?: NormalizedPoint(0.5f, 0.75f, 1f)

        // Uploaded Transparent PNG Custom Signature
        if (TransparentAssetProcessor.isImageEncoded(ann.textContent)) {
            val imgPath = TransparentAssetProcessor.extractImagePath(ann.textContent)
            val sigBmp = loadOverlayBitmap(imgPath) ?: return
            if (sigBmp.isRecycled) return
            val bmpAspect = sigBmp.width.toFloat() / sigBmp.height.toFloat().coerceAtLeast(1f)
            val maxW = width * 0.36f * ann.scaleFactor
            val maxH = width * 0.22f * ann.scaleFactor
            var drawW = maxW
            var drawH = drawW / bmpAspect
            if (drawH > maxH) {
                drawH = maxH
                drawW = drawH * bmpAspect
            }
            val cx = anchor.x * width
            val cy = anchor.y * height
            sc.reusableRectF.set(
                cx - drawW * 0.5f,
                cy - drawH * 0.5f,
                cx + drawW * 0.5f,
                cy + drawH * 0.5f
            )
            sc.bmpPaint.alpha = (ann.opacity * 255).toInt().coerceIn(50, 255)
            canvas.drawBitmap(sigBmp, null, sc.reusableRectF, sc.bmpPaint)
            return
        }

        val strokes = NormalizedPoint.decodeMultiStrokes(ann.textContent)
        if (strokes.isEmpty()) return

        val sigW = width * 0.34f * ann.scaleFactor
        val sigH = sigW * 0.45f
        val left = anchor.x * width - sigW / 2f
        val top = anchor.y * height - sigH / 2f

        val sigPaint = sc.strokePaint.apply {
            xfermode = null
            shader = null
            colorFilter = null
            pathEffect = null
            color = ann.colorArgb
            alpha = (ann.opacity * 255).toInt().coerceIn(50, 255)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            strokeWidth = (ann.strokeWidth * (width / 680f) * ann.scaleFactor).coerceAtLeast(2.2f)
        }

        val path = sc.reusableSmoothPath
        for (stroke in strokes) {
            if (stroke.size == 1) {
                val p = stroke.first()
                canvas.drawPoint(left + p.x * sigW, top + p.y * sigH, sigPaint)
            } else {
                path.reset()
                path.moveTo(left + stroke[0].x * sigW, top + stroke[0].y * sigH)
                for (i in 1 until stroke.size) {
                    val prev = stroke[i - 1]
                    val curr = stroke[i]
                    val midX = left + (prev.x + curr.x) * 0.5f * sigW
                    val midY = top + (prev.y + curr.y) * 0.5f * sigH
                    path.quadTo(left + prev.x * sigW, top + prev.y * sigH, midX, midY)
                }
                val last = stroke.last()
                path.lineTo(left + last.x * sigW, top + last.y * sigH)
                canvas.drawPath(path, sigPaint)
            }
        }
    }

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
     * Extracts readable PDF text (Bangla & English, NFC-normalized) strictly inside the normalized
     * marquee selection rectangle [leftNorm..rightNorm, topNorm..bottomNorm].
     */
    suspend fun extractTextInNormalizedRect(
        filePath: String,
        pageIndex: Int,
        leftNorm: Float,
        topNorm: Float,
        rightNorm: Float,
        bottomNorm: Float
    ): String = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) return@withContext ""
        val l = min(leftNorm, rightNorm).coerceIn(0f, 1f)
        val r = max(leftNorm, rightNorm).coerceIn(0f, 1f)
        val t = min(topNorm, bottomNorm).coerceIn(0f, 1f)
        val b = max(topNorm, bottomNorm).coerceIn(0f, 1f)
        if (r - l < 0.004f || b - t < 0.004f) return@withContext ""

        try {
            data class CapturedGlyph(
                val xLeft: Float,
                val xRight: Float,
                val yBase: Float,
                val heightNorm: Float,
                val spaceWidthNorm: Float,
                val unicode: String
            )

            val capturedGlyphs = mutableListOf<CapturedGlyph>()
            PDDocument.load(file).use { doc ->
                if (pageIndex < 0 || pageIndex >= doc.numberOfPages) return@withContext ""
                val page = doc.getPage(pageIndex)
                val box = page.cropBox ?: page.mediaBox ?: PDRectangle.A4
                val pageW = box.width.coerceAtLeast(1f)
                val pageH = box.height.coerceAtLeast(1f)

                val stripper = object : PDFTextStripper() {
                    override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
                        if (textPositions.isNullOrEmpty()) return
                        for (tp in textPositions) {
                            val gxLeft = tp.xDirAdj / pageW
                            val gw = tp.widthDirAdj.coerceAtLeast(0.5f) / pageW
                            val gxCenter = gxLeft + gw * 0.5f
                            val gyBase = tp.yDirAdj / pageH
                            val gh = tp.heightDir.coerceAtLeast(4f) / pageH
                            val gyCenter = gyBase - gh * 0.35f
                            if (gxCenter in (l - 0.008f)..(r + 0.008f) && gyCenter in (t - 0.008f)..(b + 0.008f)) {
                                val glyph = tp.unicode ?: ""
                                if (glyph.isNotEmpty()) {
                                    capturedGlyphs.add(
                                        CapturedGlyph(
                                            xLeft = gxLeft,
                                            xRight = gxLeft + gw,
                                            yBase = gyBase,
                                            heightNorm = gh,
                                            spaceWidthNorm = (tp.widthOfSpace.coerceAtLeast(2f) / pageW),
                                            unicode = glyph
                                        )
                                    )
                                }
                            }
                        }
                    }
                }.apply {
                    sortByPosition = true
                    startPage = pageIndex + 1
                    endPage = pageIndex + 1
                }
                stripper.getText(doc)
            }

            if (capturedGlyphs.isEmpty()) return@withContext ""

            // Cluster glyphs strictly by visual baseline row so words on the same horizontal line NEVER break vertically
            val sortedByY = capturedGlyphs.sortedWith(compareBy<CapturedGlyph> { it.yBase }.thenBy { it.xLeft })
            val rows = mutableListOf<MutableList<CapturedGlyph>>()
            for (g in sortedByY) {
                val lastRow = rows.lastOrNull()
                if (lastRow == null) {
                    rows.add(mutableListOf(g))
                } else {
                    val rowY = lastRow.map { it.yBase }.average().toFloat()
                    val rowH = lastRow.map { it.heightNorm }.average().toFloat().coerceAtLeast(0.008f)
                    val tol = max(rowH, g.heightNorm) * 0.58f
                    if (abs(g.yBase - rowY) <= tol) {
                        lastRow.add(g)
                    } else {
                        rows.add(mutableListOf(g))
                    }
                }
            }

            val lineStrings = rows.map { row ->
                val ordered = row.sortedBy { it.xLeft }
                val sb = StringBuilder()
                var prevRight = Float.NaN
                for (g in ordered) {
                    if (!prevRight.isNaN()) {
                        val gap = g.xLeft - prevRight
                        val spaceThreshold = max(g.spaceWidthNorm * 0.36f, g.heightNorm * 0.16f)
                        if (gap > spaceThreshold && sb.isNotEmpty() && sb.last() != ' ') {
                            sb.append(' ')
                        }
                    }
                    sb.append(g.unicode)
                    prevRight = max(prevRight.takeIf { !it.isNaN() } ?: g.xRight, g.xRight)
                }
                sb.toString().replace(Regex("[ \\t]+"), " ").trim()
            }.filter { it.isNotEmpty() }

            val joined = lineStrings.joinToString("\n").trim()
            runCatching { Normalizer.normalize(joined, Normalizer.Form.NFC) }.getOrDefault(joined)
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * Captures a high-resolution rasterized screenshot (PNG) of any selected rectangle on a PDF page,
     * compositing both the underlying HD PDF content AND any annotations drawn inside that area.
     */
    suspend fun captureNormalizedRegionSnapshot(
        filePath: String,
        pageIndex: Int,
        leftNorm: Float,
        topNorm: Float,
        rightNorm: Float,
        bottomNorm: Float,
        pageAnnotations: List<AnnotationEntity>,
        targetPageWidthPx: Int = 2200
    ): File? = withContext(Dispatchers.IO) {
        val l = min(leftNorm, rightNorm).coerceIn(0f, 0.99f)
        val r = max(leftNorm, rightNorm).coerceIn(l + 0.01f, 1f)
        val t = min(topNorm, bottomNorm).coerceIn(0f, 0.99f)
        val b = max(topNorm, bottomNorm).coerceIn(t + 0.01f, 1f)

        try {
            val fullBmp = renderPage(
                filePath = filePath,
                pageIndex = pageIndex,
                targetWidthPx = targetPageWidthPx.coerceIn(1080, 2600),
                annotations = pageAnnotations,
                useCache = false
            )
            if (fullBmp.isRecycled || fullBmp.width < 4 || fullBmp.height < 4) return@withContext null
            val pxL = (l * fullBmp.width).toInt().coerceIn(0, fullBmp.width - 2)
            val pxT = (t * fullBmp.height).toInt().coerceIn(0, fullBmp.height - 2)
            val pxW = ((r - l) * fullBmp.width).toInt().coerceIn(2, fullBmp.width - pxL)
            val pxH = ((b - t) * fullBmp.height).toInt().coerceIn(2, fullBmp.height - pxT)
            val cropped = Bitmap.createBitmap(fullBmp, pxL, pxT, pxW, pxH)

            val clipDir = File(context.filesDir, "clipboard_snippets").apply { mkdirs() }
            val outFile = File(clipDir, "clip_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { out ->
                cropped.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (cropped !== fullBmp) cropped.recycle()
            outFile
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Returns width / height aspect ratio of [pageIndex] in [filePath], defaulting to A4 portrait (0.707f).
     */
    suspend fun getPageAspectRatio(filePath: String, pageIndex: Int): Float = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) return@withContext 0.707f
        renderMutex.withLock {
            runCatching {
                val renderer = getOrOpenRendererLocked(file)
                if (renderer != null && renderer.pageCount > 0) {
                    val safeIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(safeIdx).use { p ->
                        val pw = p.width.toFloat().coerceAtLeast(1f)
                        val ph = p.height.toFloat().coerceAtLeast(1f)
                        return@runCatching (pw / ph).coerceIn(0.35f, 2.5f)
                    }
                }
                0.707f
            }.getOrElse {
                runCatching {
                    PDDocument.load(file).use { doc ->
                        if (doc.numberOfPages <= 0) return@use 0.707f
                        val safeIdx = pageIndex.coerceIn(0, doc.numberOfPages - 1)
                        val box = doc.getPage(safeIdx).cropBox ?: doc.getPage(safeIdx).mediaBox ?: PDRectangle.A4
                        (box.width.coerceAtLeast(1f) / box.height.coerceAtLeast(1f)).coerceIn(0.35f, 2.5f)
                    }
                }.getOrDefault(0.707f)
            }
        }
    }

    /**
     * Captures a stitched HD snapshot spanning across both left and right pages of a 2-page spread.
     */
    suspend fun captureDoubleSpreadRegionSnapshot(
        filePath: String,
        leftPageIndex: Int,
        rightPageIndex: Int,
        spreadLeftNorm: Float,
        spreadTopNorm: Float,
        spreadRightNorm: Float,
        spreadBottomNorm: Float,
        leftAnnotations: List<AnnotationEntity>,
        rightAnnotations: List<AnnotationEntity>,
        targetPageWidthPx: Int = 1800
    ): File? = withContext(Dispatchers.IO) {
        val sl = min(spreadLeftNorm, spreadRightNorm).coerceIn(0f, 0.99f)
        val sr = max(spreadLeftNorm, spreadRightNorm).coerceIn(sl + 0.01f, 1f)
        val t = min(spreadTopNorm, spreadBottomNorm).coerceIn(0f, 0.99f)
        val b = max(spreadTopNorm, spreadBottomNorm).coerceIn(t + 0.01f, 1f)
        try {
            val leftLocalL = (sl * 2f).coerceIn(0f, 0.99f)
            val leftLocalR = (sr * 2f).coerceIn(0.01f, 1f)
            val rightLocalL = ((sl - 0.5f) * 2f).coerceIn(0f, 0.99f)
            val rightLocalR = ((sr - 0.5f) * 2f).coerceIn(0.01f, 1f)

            val leftBmp = renderPage(filePath, leftPageIndex, targetPageWidthPx, leftAnnotations, useCache = false)
            val rightBmp = renderPage(filePath, rightPageIndex, targetPageWidthPx, rightAnnotations, useCache = false)
            if (leftBmp.isRecycled || rightBmp.isRecycled) return@withContext null

            val lPxL = (leftLocalL * leftBmp.width).toInt().coerceIn(0, leftBmp.width - 1)
            val lPxR = (leftLocalR * leftBmp.width).toInt().coerceIn(lPxL + 1, leftBmp.width)
            val lPxT = (t * leftBmp.height).toInt().coerceIn(0, leftBmp.height - 2)
            val lPxB = (b * leftBmp.height).toInt().coerceIn(lPxT + 2, leftBmp.height)

            val rPxL = (rightLocalL * rightBmp.width).toInt().coerceIn(0, rightBmp.width - 1)
            val rPxR = (rightLocalR * rightBmp.width).toInt().coerceIn(rPxL + 1, rightBmp.width)
            val rPxT = (t * rightBmp.height).toInt().coerceIn(0, rightBmp.height - 2)
            val rPxB = (b * rightBmp.height).toInt().coerceIn(rPxT + 2, rightBmp.height)

            val lW = (lPxR - lPxL).coerceAtLeast(1)
            val rW = (rPxR - rPxL).coerceAtLeast(1)
            val outH = max(lPxB - lPxT, rPxB - rPxT).coerceAtLeast(4)
            val stitched = Bitmap.createBitmap(lW + rW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(stitched)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(
                leftBmp,
                android.graphics.Rect(lPxL, lPxT, lPxR, lPxB),
                android.graphics.Rect(0, 0, lW, outH),
                null
            )
            canvas.drawBitmap(
                rightBmp,
                android.graphics.Rect(rPxL, rPxT, rPxR, rPxB),
                android.graphics.Rect(lW, 0, lW + rW, outH),
                null
            )

            val clipDir = File(context.filesDir, "clipboard_snippets").apply { mkdirs() }
            val outFile = File(clipDir, "clip_spread_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { out ->
                stitched.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            stitched.recycle()
            outFile
        } catch (_: Exception) {
            null
        }
    }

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
                        results.add(PdfSearchResult(pageIndex = pageIdx, matchCount = count, snippet = formattedSnippet))
                    }
                }
            }
        } catch (_: Exception) {
        }
        results
    }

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
                                line.startsWith("অধ্যায়") ||
                                line.startsWith("বিভাগ")
                        } ?: lines.firstOrNull()
                        items.add(TocItem(title = heading ?: "Page ${i + 1}", pageIndex = i, level = 0))
                    }
                }
            }
        } catch (_: Exception) {
        }
        items
    }

    private fun collectOutlineNodes(doc: PDDocument, node: PDOutlineNode, level: Int, out: MutableList<TocItem>) {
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

    // ==================== ADVANCED PDF MANAGEMENT & QUALITY RE-ORGANIZER ====================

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
                            imported.rotation = (imported.rotation + spec.extraRotationDegrees) % 360
                        }
                    }
                    dstDoc.save(tempOut)
                }
            }
            if (overwriteOriginal) {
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
        } catch (_: Exception) {
            null
        }
    }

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

    suspend fun protectPdfWithPassword(
        sourceFile: File,
        userPassword: String,
        overwriteOriginal: Boolean
    ): File? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || userPassword.isBlank()) return@withContext null
        try {
            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val outFile = if (overwriteOriginal) sourceFile else File(docsDir, "${sourceFile.nameWithoutExtension}_Protected.pdf")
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
                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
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
            if (overwriteOriginal) {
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
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Re-organizes PDF resolution (DPI), color space (Original / Grayscale / B&W Scan), and JPEG quality.
     */
    suspend fun reorganizePdfQuality(
        sourceFile: File,
        targetDpi: Int = 220,
        colorMode: PdfReorgColorMode = PdfReorgColorMode.ORIGINAL,
        jpegQuality: Float = 0.85f,
        overwriteOriginal: Boolean = false
    ): File? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists()) return@withContext null
        try {
            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val outFile = if (overwriteOriginal) {
                File(docsDir, "tmp_reorg_${System.currentTimeMillis()}.pdf")
            } else {
                File(docsDir, "${sourceFile.nameWithoutExtension}_${targetDpi}dpi.pdf")
            }

            val pageCount = getPageCount(sourceFile)
            // A4 width is 8.27 inches -> targetWidthPx = (8.27 * targetDpi)
            val targetWidth = (targetDpi * 8.27f).toInt().coerceIn(720, 2600)

            PDDocument().use { outDoc ->
                for (i in 0 until pageCount) {
                    val rawBmp = renderPage(sourceFile.absolutePath, i, targetWidthPx = targetWidth, useCache = false)
                    val finalBmp = applyReorgColorFilter(rawBmp, colorMode)
                    val pageRect = PDRectangle(595f, (595f * (finalBmp.height.toFloat() / finalBmp.width.toFloat())))
                    val pdPage = PDPage(pageRect)
                    outDoc.addPage(pdPage)
                    val pdImage = JPEGFactory.createFromImage(outDoc, finalBmp, jpegQuality.coerceIn(0.40f, 0.98f))
                    PDPageContentStream(outDoc, pdPage).use { cs ->
                        cs.drawImage(pdImage, 0f, 0f, pageRect.width, pageRect.height)
                    }
                    if (finalBmp !== rawBmp) finalBmp.recycle()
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

    private fun applyReorgColorFilter(src: Bitmap, mode: PdfReorgColorMode): Bitmap {
        if (mode == PdfReorgColorMode.ORIGINAL) return src
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = ColorMatrix().apply { setSaturation(0f) }
        if (mode == PdfReorgColorMode.BLACK_AND_WHITE) {
            val contrast = 2.6f
            val translate = (-0.5f * contrast + 0.5f) * 255f + 35f
            val bwMatrix = ColorMatrix(
                floatArrayOf(
                    contrast, 0f, 0f, 0f, translate,
                    0f, contrast, 0f, 0f, translate,
                    0f, 0f, contrast, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            cm.postConcat(bwMatrix)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    /**
     * Flattens all annotations (including Bangla/English TEXT_EDIT patches, Stamps, Signatures, and Ink)
     * at crisp 3.5x archival resolution while keeping the underlying PDF vector text 100% untouched.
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
                    // Crisp 3.5x archival overlay resolution so Bangla & English edits & strokes stay razor-sharp
                    val wPx = (box.width * 3.5f).toInt().coerceIn(1400, 3200)
                    val hPx = (wPx * (box.height / box.width.coerceAtLeast(1f))).toInt().coerceIn(1400, 4200)

                    val overlayBmp = Bitmap.createBitmap(wPx, hPx, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(overlayBmp)
                    drawAnnotationsOnAndroidCanvas(
                        canvas = canvas,
                        width = wPx.toFloat(),
                        height = hPx.toFloat(),
                        annotations = pageAnns,
                        hasOpaqueBackdrop = false
                    )

                    val pdImage = LosslessFactory.createFromImage(doc, overlayBmp)
                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                        cs.drawImage(pdImage, 0f, 0f, box.width, box.height)
                    }
                    overlayBmp.recycle()
                }
                doc.save(tempOut)
            }

            if (overwriteOriginal) {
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
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Exports a single PDF page (with all annotations) as a high-resolution PNG and opens Sharesheet.
     */
    suspend fun exportAndSharePageAsPng(
        filePath: String,
        pageIndex: Int,
        annotations: List<AnnotationEntity>,
        title: String
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val bmp = renderPage(
                filePath = filePath,
                pageIndex = pageIndex,
                targetWidthPx = 2200,
                annotations = annotations,
                useCache = false
            )
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val safeName = title.replace(Regex("[^a-zA-Z0-9._\\- ]"), "_").take(32)
            val pngFile = File(exportsDir, "${safeName}_page_${pageIndex + 1}.png")
            FileOutputStream(pngFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pngFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share Page ${pageIndex + 1} Image").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun sharePdfDocument(file: File, title: String) {
        if (!file.exists()) return
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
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
