package com.example

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerType
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.AppDatabase
import com.example.core.database.DocumentCategory
import com.example.core.database.DocumentEntity
import com.example.core.database.NormalizedPoint
import com.example.core.database.NotebookPaperStyle
import com.example.editor.NaturalHandwritingEngine
import com.example.editor.SmartShapeRecognizer
import com.example.editor.computeRawContentBoundsNorm
import com.example.editor.computeSelectionBoundsNorm
import com.example.editor.resizeAnnotationsByHandle
import com.example.editor.rubStrokeWithPhysicalEraser
import com.example.editor.shouldRejectTouchForPalm
import com.example.pdf.engine.PdfEngine
import com.example.pdf.engine.SampleLibraryGenerator
import com.example.viewmodel.FolioViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HandwritingEngineRobolectricTest {

    @Test
    fun `01 slow handwriting produces stable tool-bounded pressure progression`() {
        val tools = listOf(
            AnnotationToolType.FOUNTAIN_PEN,
            AnnotationToolType.PEN,
            AnnotationToolType.PENCIL,
            AnnotationToolType.MARKER,
            AnnotationToolType.HIGHLIGHTER
        )
        for (tool in tools) {
            var p = 0.88f
            val pressures = mutableListOf<Float>()
            repeat(30) {
                p = NaturalHandwritingEngine.computeDynamicPressure(
                    tool = tool,
                    velocityNormPerMs = 0.00012f, // slow careful handwriting
                    previousSmoothedPressure = p,
                    rawHardwarePressure = 1.0f,
                    isStylus = false,
                    tiltRad = 0f
                )
                pressures.add(p)
                assertTrue("Pressure must be finite for $tool", p.isFinite())
                assertTrue("Pressure out of realistic range for $tool: $p", p in 0.20f..1.55f)
            }
            // Adjacent step deltas should stay smooth (no jitter spikes)
            for (i in 1 until pressures.size) {
                assertTrue(
                    "Sudden pressure jump on slow stroke ($tool): ${pressures[i] - pressures[i - 1]}",
                    abs(pressures[i] - pressures[i - 1]) < 0.25f
                )
            }
        }
    }

    @Test
    fun `02 fast handwriting Catmull-Rom interpolation eliminates gaps cleanly`() {
        val p0 = NormalizedPoint(0.10f, 0.20f, 0.9f)
        val p1 = NormalizedPoint(0.18f, 0.24f, 0.7f, tilt = 0.2f, orientation = 0.5f)
        val p2 = NormalizedPoint(0.32f, 0.36f, 0.5f, tilt = 0.4f, orientation = 0.9f)
        val p3 = NormalizedPoint(0.42f, 0.44f, 0.55f)

        val out = mutableListOf<NormalizedPoint>()
        NaturalHandwritingEngine.interpolateCatmullRomSegment(
            p0 = p0,
            p1 = p1,
            p2 = p2,
            p3 = p3,
            maxStepNorm = 0.0042f,
            outBuffer = out
        )

        assertTrue("Expected multi-point spline subdivision for fast chord", out.size >= 5)
        assertEquals(p2.x, out.last().x, 0.001f)
        assertEquals(p2.y, out.last().y, 0.001f)
        assertEquals(p2.pressure, out.last().pressure, 0.001f)
        assertEquals(p2.tilt, out.last().tilt, 0.001f)
        assertEquals(p2.orientation, out.last().orientation, 0.001f)

        var prev = p1
        for (pt in out) {
            val step = hypot(pt.x - prev.x, pt.y - prev.y)
            assertTrue("Step gap too large during fast swipe: $step", step < 0.030f)
            prev = pt
        }
    }

    @Test
    fun `03 small detailed strokes preserve sharp corners without rounding`() {
        // Construct a crisp 90-degree corner turn (PrevPrev -> Prev along +X, Prev -> Raw along +Y)
        val prevPrev = NormalizedPoint(0.300f, 0.400f, 0.9f)
        val prev = NormalizedPoint(0.312f, 0.400f, 0.9f)
        val rawCorner = NormalizedPoint(0.312f, 0.412f, 0.9f)

        val filtered = NaturalHandwritingEngine.filterPointCornerPreserving(
            rawPt = rawCorner,
            prevPt = prev,
            prevPrevPt = prevPrev,
            velocityNormPerMs = 0.0002f,
            tool = AnnotationToolType.PEN
        )

        // Because corner angle is 90 degrees (cos=0 < 0.78), alpha is boosted near ~0.77+ instead of over-damping
        val progressY = (filtered.y - prev.y) / (rawCorner.y - prev.y)
        assertTrue(
            "Sharp 90-degree corner was over-smoothed (progressY=$progressY)",
            progressY >= 0.72f
        )
        assertEquals(rawCorner.x, filtered.x, 0.002f)
    }

    @Test
    fun `04 long continuous 1500-point stroke and concurrent multi-thread rendering stay safe`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pdfEngine = PdfEngine(context)

        val longPoints = (0 until 1500).map { i ->
            val t = i / 1500f
            NormalizedPoint(
                x = 0.08f + t * 0.84f,
                y = 0.50f + 0.14f * sin(t * 18.0 * PI).toFloat(),
                pressure = (0.55f + 0.45f * cos(t * 9.0 * PI).toFloat()).coerceIn(0.28f, 1.30f),
                tilt = 0.3f,
                orientation = 0.6f
            )
        }

        val bmp = Bitmap.createBitmap(800, 1100, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        // Live render > 1000 points
        pdfEngine.drawLiveStrokeDirectOnCanvas(
            canvas = canvas,
            width = 800f,
            height = 1100f,
            tool = AnnotationToolType.FOUNTAIN_PEN,
            colorArgb = Color.rgb(30, 58, 138),
            strokeWidth = 6f,
            opacity = 1f,
            points = longPoints,
            predictedTip = NormalizedPoint(0.93f, 0.51f, 0.4f)
        )

        val entity = AnnotationEntity(
            id = 99L,
            documentId = 1L,
            pageIndex = 0,
            toolType = AnnotationToolType.FOUNTAIN_PEN.name,
            colorArgb = Color.rgb(30, 58, 138),
            strokeWidth = 6f,
            opacity = 1f,
            pointsEncoded = NormalizedPoint.encodeList(longPoints)
        )

        val liveShadow = Shadows.shadowOf(canvas)
        assertTrue("Live 1500-point stroke must emit path geometry", liveShadow.pathPaintHistoryCount > 0)

        // Concurrent rendering across 4 threads to verify ThreadLocal RenderScratch safety
        val pool = Executors.newFixedThreadPool(4)
        try {
            val tasks = (0 until 4).map {
                Callable {
                    val threadBmp = Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888)
                    val threadCanvas = Canvas(threadBmp)
                    pdfEngine.drawAnnotationsOnAndroidCanvas(
                        canvas = threadCanvas,
                        width = 600f,
                        height = 800f,
                        annotations = listOf(entity)
                    )
                    val shadow = Shadows.shadowOf(threadCanvas)
                    val pathCount = shadow.pathPaintHistoryCount
                    val bounds = RectF()
                    if (pathCount > 0) {
                        shadow.getDrawnPath(0).computeBounds(bounds, true)
                    }
                    threadBmp.recycle()
                    pathCount > 0 && bounds.width() > 300f
                }
            }
            val results = pool.invokeAll(tasks).map { it.get() }
            assertTrue("All concurrent thread renders must produce full-span ink paths", results.all { it })
        } finally {
            pool.shutdownNow()
        }
        bmp.recycle()
    }

    @Test
    fun `05 SmartShapeRecognizer snaps hand-drawn circle triangle rectangle and line`() {
        // 1. Circle
        val circlePts = (0..48).map { idx ->
            val a = (2.0 * PI * idx) / 48.0
            NormalizedPoint(0.50f + 0.14f * cos(a).toFloat(), 0.50f + 0.14f * sin(a).toFloat(), 0.9f)
        }
        val circleShape = SmartShapeRecognizer.recognize(circlePts, preserveBrushTool = AnnotationToolType.PEN)
        assertNotNull(circleShape)
        assertEquals("Circle", circleShape!!.shapeLabel)
        assertEquals(AnnotationToolType.PEN, circleShape.toolType)

        // 2. Triangle
        fun seg(a: Pair<Float, Float>, b: Pair<Float, Float>, steps: Int = 14) = (0 until steps).map { s ->
            val t = s.toFloat() / steps
            NormalizedPoint(a.first + (b.first - a.first) * t, a.second + (b.second - a.second) * t, 0.9f)
        }
        val triPts = seg(0.50f to 0.25f, 0.30f to 0.60f) +
            seg(0.30f to 0.60f, 0.70f to 0.60f) +
            seg(0.70f to 0.60f, 0.50f to 0.25f) +
            listOf(NormalizedPoint(0.50f, 0.25f, 0.9f))
        val triShape = SmartShapeRecognizer.recognize(triPts, preserveBrushTool = AnnotationToolType.PENCIL)
        assertNotNull(triShape)
        assertEquals("Triangle", triShape!!.shapeLabel)
        assertEquals(AnnotationToolType.PENCIL, triShape.toolType)

        // 3. Rectangle
        val rectPts = seg(0.25f to 0.30f, 0.75f to 0.30f) +
            seg(0.75f to 0.30f, 0.75f to 0.62f) +
            seg(0.75f to 0.62f, 0.25f to 0.62f) +
            seg(0.25f to 0.62f, 0.25f to 0.30f) +
            listOf(NormalizedPoint(0.25f, 0.30f, 0.9f))
        val rectShape = SmartShapeRecognizer.recognize(rectPts, preserveBrushTool = AnnotationToolType.FOUNTAIN_PEN)
        assertNotNull(rectShape)
        assertEquals("Rectangle", rectShape!!.shapeLabel)

        // 4. Straight line
        val linePts = (0..18).map { idx ->
            val t = idx / 18f
            NormalizedPoint(0.15f + t * 0.55f, 0.40f + 0.002f * sin(t * PI).toFloat(), 0.9f)
        }
        val lineShape = SmartShapeRecognizer.recognize(linePts, preserveBrushTool = AnnotationToolType.PEN)
        assertNotNull(lineShape)
        assertEquals("Line", lineShape!!.shapeLabel)
    }

    @Test
    fun `06 live-to-saved taper parity and physical rubber eraser stroke splitting`() {
        val rawPts = (0 until 24).map { i ->
            NormalizedPoint(0.10f + i * 0.03f, 0.50f, 0.95f)
        }
        val tapered = NaturalHandwritingEngine.applyDeterministicStrokeTaper(rawPts, AnnotationToolType.FOUNTAIN_PEN)
        assertEquals(rawPts.size, tapered.size)
        // Entry & exit points are tapered cleanly while middle retains full stroke body
        assertTrue(tapered.first().pressure < tapered[12].pressure)
        assertTrue(tapered.last().pressure < tapered[12].pressure)
        assertEquals(rawPts[12].pressure, tapered[12].pressure, 0.0001f)

        // Physical eraser sweeps across the center of the stroke -> splits into 2 surviving fragments
        val strokeEntity = AnnotationEntity(
            id = 55L,
            documentId = 1L,
            pageIndex = 0,
            toolType = AnnotationToolType.FOUNTAIN_PEN.name,
            colorArgb = Color.BLACK,
            strokeWidth = 5f,
            opacity = 1f,
            pointsEncoded = NormalizedPoint.encodeList(tapered)
        )
        val (modified, fragments) = rubStrokeWithPhysicalEraser(
            ann = strokeEntity,
            segA = NormalizedPoint(0.44f, 0.46f, 1f),
            segB = NormalizedPoint(0.46f, 0.54f, 1f),
            radiusNormY = 0.035f,
            aspectRatio = 0.71f
        )
        assertTrue("Eraser sweep through center should modify stroke", modified)
        assertEquals("Center erase should split stroke into left and right fragments", 2, fragments.size)
        val leftMaxX = fragments[0].getPoints().maxOf { it.x }
        val rightMinX = fragments[1].getPoints().minOf { it.x }
        assertTrue("Gap should exist between left ($leftMaxX) and right ($rightMinX) fragments", rightMinX > leftMaxX + 0.01f)
    }

    @Test
    fun `07 multi-tool rendering scales cleanly across zoomed viewport sizes`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pdfEngine = PdfEngine(context)

        val tools = listOf(
            AnnotationToolType.PEN,
            AnnotationToolType.FOUNTAIN_PEN,
            AnnotationToolType.PENCIL,
            AnnotationToolType.MARKER,
            AnnotationToolType.HIGHLIGHTER,
            AnnotationToolType.RECTANGLE,
            AnnotationToolType.CIRCLE
        )
        val anns = tools.mapIndexed { idx, tool ->
            val y = 0.12f + idx * 0.11f
            val pts = if (tool == AnnotationToolType.RECTANGLE || tool == AnnotationToolType.CIRCLE) {
                listOf(NormalizedPoint(0.2f, y - 0.03f, 1f), NormalizedPoint(0.6f, y + 0.03f, 1f))
            } else {
                (0..15).map { k -> NormalizedPoint(0.2f + k * 0.03f, y + 0.008f * sin(k.toFloat()), 0.85f) }
            }
            AnnotationEntity(
                id = idx + 1L,
                documentId = 1L,
                pageIndex = 0,
                toolType = tool.name,
                colorArgb = Color.rgb(20, 90, 200),
                strokeWidth = 6f,
                opacity = if (tool == AnnotationToolType.HIGHLIGHTER) 0.28f else 0.95f,
                pointsEncoded = NormalizedPoint.encodeList(pts)
            )
        }

        val smallBmp = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888)
        val smallCanvas = Canvas(smallBmp)
        pdfEngine.drawAnnotationsOnAndroidCanvas(smallCanvas, 400f, 600f, anns)

        val largeBmp = Bitmap.createBitmap(1200, 1800, Bitmap.Config.ARGB_8888)
        val largeCanvas = Canvas(largeBmp)
        pdfEngine.drawAnnotationsOnAndroidCanvas(largeCanvas, 1200f, 1800f, anns)

        val smallShadow = Shadows.shadowOf(smallCanvas)
        val largeShadow = Shadows.shadowOf(largeCanvas)
        assertTrue(smallShadow.pathPaintHistoryCount >= 5)
        assertEquals(smallShadow.pathPaintHistoryCount, largeShadow.pathPaintHistoryCount)

        // Verify path bounds scale 3x identically between 400x600 and 1200x1800 viewports
        val bSmall = RectF()
        val bLarge = RectF()
        smallShadow.getDrawnPath(0).computeBounds(bSmall, true)
        largeShadow.getDrawnPath(0).computeBounds(bLarge, true)
        assertEquals(bSmall.width() * 3f, bLarge.width(), 4.0f)
        smallBmp.recycle()
        largeBmp.recycle()
    }

    @Test
    fun `08 selection bounds and repeated 5x proportional resize have zero drift and zero strokeWidth blowup`() {
        val originalPts = listOf(
            NormalizedPoint(0.20f, 0.20f, 0.8f),
            NormalizedPoint(0.40f, 0.20f, 0.9f),
            NormalizedPoint(0.40f, 0.30f, 0.9f),
            NormalizedPoint(0.20f, 0.30f, 0.8f)
        )
        var ann = AnnotationEntity(
            id = 10L,
            documentId = 1L,
            pageIndex = 0,
            toolType = AnnotationToolType.PEN.name,
            colorArgb = Color.BLUE,
            strokeWidth = 4.5f,
            scaleFactor = 1.0f,
            opacity = 1.0f,
            pointsEncoded = NormalizedPoint.encodeList(originalPts)
        )

        val initialRaw = computeRawContentBoundsNorm(listOf(ann))!!
        val initialVisual = computeSelectionBoundsNorm(listOf(ann))!!
        // Visual box includes fixed padding around raw content bounds
        assertTrue(initialVisual.left < initialRaw.left)
        assertTrue(initialVisual.right > initialRaw.right)
        val initialAspect = initialRaw.width() / initialRaw.height()

        // Dragging bottom-right corner handle (7) by zero delta keeps EXACT coordinates (no padding drift!)
        val zeroDrag = resizeAnnotationsByHandle(
            selectedAnns = listOf(ann),
            origPointsMap = mapOf(ann.id to ann.getPoints()),
            rawBounds = initialRaw,
            handleIndex = 7,
            dragDeltaNorm = Offset(0f, 0f)
        ).first()
        assertEquals(0.20f, zeroDrag.getPoints()[0].x, 0.0001f)
        assertEquals(0.40f, zeroDrag.getPoints()[1].x, 0.0001f)

        // Repeat 5 sequential proportional resizes (grow & shrink back)
        val deltas = listOf(
            Offset(0.10f, 0.08f),
            Offset(-0.06f, -0.02f),
            Offset(0.12f, 0.03f),
            Offset(-0.08f, -0.06f),
            Offset(0.04f, 0.02f)
        )
        for (delta in deltas) {
            val rawBox = computeRawContentBoundsNorm(listOf(ann))!!
            ann = resizeAnnotationsByHandle(
                selectedAnns = listOf(ann),
                origPointsMap = mapOf(ann.id to ann.getPoints()),
                rawBounds = rawBox,
                handleIndex = 7, // Bottom-Right corner proportional lock anchored at Top-Left
                dragDeltaNorm = delta
            ).first()
            val newRaw = computeRawContentBoundsNorm(listOf(ann))!!
            val newAspect = newRaw.width() / newRaw.height()
            // Top-Left anchor (0.20, 0.20) must NOT drift across resizes
            assertEquals(0.20f, newRaw.left, 0.0005f)
            assertEquals(0.20f, newRaw.top, 0.0005f)
            // Aspect ratio must remain locked on corner resize
            assertEquals(initialAspect, newAspect, 0.005f)
            // Stroke width & scaleFactor must NEVER blow up or double-scale
            assertEquals(4.5f, ann.strokeWidth, 0.0001f)
            assertEquals(1.0f, ann.scaleFactor, 0.0001f)
        }
    }

    @Test
    fun `09 NormalizedPoint encoding and Room DB atomic persistence round-trip`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // Backward-compatible 2-field, 3-field, and 5-field point decoding
        val legacyEncoded = "0.1200,0.3400;0.5600,0.7800,0.650;0.8000,0.9000,1.120,0.425,1.571"
        val decodedLegacy = NormalizedPoint.decodeList(legacyEncoded)
        assertEquals(3, decodedLegacy.size)
        assertEquals(1.0f, decodedLegacy[0].pressure, 0.001f)
        assertEquals(0f, decodedLegacy[0].tilt, 0.001f)
        assertEquals(0.65f, decodedLegacy[1].pressure, 0.001f)
        assertEquals(0.425f, decodedLegacy[2].tilt, 0.002f)
        assertEquals(1.571f, decodedLegacy[2].orientation, 0.002f)

        val reEncoded = NormalizedPoint.encodeList(decodedLegacy)
        val reDecoded = NormalizedPoint.decodeList(reEncoded)
        assertEquals(decodedLegacy[2].tilt, reDecoded[2].tilt, 0.001f)
        assertEquals(decodedLegacy[2].orientation, reDecoded[2].orientation, 0.001f)

        // Room in-memory database test for insert, batch update, and atomic partial erase
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.folioDao()
            val docId = dao.insertDocument(
                DocumentEntity(
                    title = "Handwriting Persistence Test",
                    filePath = "/tmp/test_doc.pdf",
                    category = DocumentCategory.NOTEBOOK.name,
                    pageCount = 2
                )
            )
            val a1 = AnnotationEntity(
                documentId = docId,
                pageIndex = 0,
                toolType = AnnotationToolType.FOUNTAIN_PEN.name,
                colorArgb = Color.BLACK,
                strokeWidth = 5f,
                opacity = 1f,
                pointsEncoded = reEncoded
            )
            val id1 = dao.insertAnnotation(a1)
            val loaded = dao.getAnnotationsForPage(docId, 0)
            assertEquals(1, loaded.size)
            assertEquals(id1, loaded.first().id)

            // Batch partial erase transaction replaces id1 with 2 fragments atomically
            val frag1 = a1.copy(id = 0L, pointsEncoded = NormalizedPoint.encodeList(listOf(decodedLegacy[0])))
            val frag2 = a1.copy(id = 0L, pointsEncoded = NormalizedPoint.encodeList(listOf(decodedLegacy[2])))
            val newIds = dao.applyPartialEraseTransaction(listOf(id1), listOf(frag1, frag2))
            assertEquals(2, newIds.size)

            val afterTx = dao.getAnnotationsForPage(docId, 0)
            assertEquals(2, afterTx.size)
            assertTrue(afterTx.none { it.id == id1 })
        } finally {
            db.close()
        }
    }

    @Test
    fun `10 multi-page PDF export flattens annotations and keeps highlighters visible on transparent overlay`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pdfEngine = PdfEngine(context)

        val nbFile = File(context.cacheDir, "multi_page_export_test.pdf")
        SampleLibraryGenerator.createNotebookBasePdf(
            targetFile = nbFile,
            title = "MultiPage Export Test",
            pageCount = 4,
            paperStyle = NotebookPaperStyle.DOTTED_MATRIX,
            isLandscape = false
        )
        assertTrue(nbFile.exists())
        assertEquals(4, pdfEngine.getPageCount(nbFile))

        val yellowHighlighter = AnnotationEntity(
            id = 1L,
            documentId = 1L,
            pageIndex = 0,
            toolType = AnnotationToolType.HIGHLIGHTER.name,
            colorArgb = Color.YELLOW,
            strokeWidth = 24f,
            opacity = 0.30f,
            pointsEncoded = NormalizedPoint.encodeList(
                (0..10).map { NormalizedPoint(0.20f + it * 0.05f, 0.35f, 1.0f) }
            )
        )
        val bluePenPage3 = AnnotationEntity(
            id = 2L,
            documentId = 1L,
            pageIndex = 3,
            toolType = AnnotationToolType.FOUNTAIN_PEN.name,
            colorArgb = Color.rgb(30, 58, 138),
            strokeWidth = 5f,
            opacity = 1.0f,
            pointsEncoded = NormalizedPoint.encodeList(
                (0..15).map { NormalizedPoint(0.15f + it * 0.04f, 0.65f, 0.9f) }
            )
        )

        // Verify transparent overlay bitmap (hasOpaqueBackdrop = false) uses SRC_OVER (xfermode == null) & non-zero alpha!
        val transparentOverlay = Bitmap.createBitmap(600, 800, Bitmap.Config.ARGB_8888)
        val overlayCanvas = Canvas(transparentOverlay)
        pdfEngine.drawAnnotationsOnAndroidCanvas(
            canvas = overlayCanvas,
            width = 600f,
            height = 800f,
            annotations = listOf(yellowHighlighter),
            hasOpaqueBackdrop = false
        )
        val overlayShadow = Shadows.shadowOf(overlayCanvas)
        assertEquals(1, overlayShadow.pathPaintHistoryCount)
        val drawnPaint = overlayShadow.getDrawnPathPaint(0)
        assertTrue("Transparent export highlighter must keep non-zero alpha", drawnPaint.alpha > 20)
        assertEquals("Transparent export highlighter must NOT apply MULTIPLY xfermode on alpha=0", null, drawnPaint.xfermode)
        transparentOverlay.recycle()

        // Full PDFBox archival flatten across multiple pages
        val flattened = pdfEngine.flattenAnnotationsToPdf(
            sourceFile = nbFile,
            allAnnotations = listOf(yellowHighlighter, bluePenPage3),
            overwriteOriginal = false
        )
        assertNotNull(flattened)
        assertTrue(flattened!!.exists() && flattened.length() > nbFile.length())
        assertEquals(4, pdfEngine.getPageCount(flattened))
        flattened.delete()
        nbFile.delete()
        Unit
    }

    @Test
    fun `11 FolioViewModel undo and redo work symmetrically across draw transform and partial erase`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = FolioViewModel(app)
        val dao = AppDatabase.getInstance(app).folioDao()

        suspend fun drainUntil(check: suspend () -> Boolean) {
            repeat(250) {
                Shadows.shadowOf(Looper.getMainLooper()).idle()
                if (check()) return
                delay(20L)
            }
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }

        val testPdfFile = File(app.cacheDir, "undo_test_${System.currentTimeMillis()}.pdf").apply {
            writeBytes("%PDF-1.4\n%%EOF".toByteArray())
        }
        val docId = dao.insertDocument(
            DocumentEntity(
                title = "Undo Symmetry Test",
                filePath = testPdfFile.absolutePath,
                category = DocumentCategory.NOTEBOOK.name,
                pageCount = 1
            )
        )
        vm.openDocument(docId)
        drainUntil {
            vm.activeDocument.value?.id == docId &&
                vm.currentScreen.value == com.example.viewmodel.AppScreen.READER_EDITOR
        }

        // 1. Commit stroke -> Undo -> Redo
        val stroke = AnnotationEntity(
            documentId = docId,
            pageIndex = 0,
            toolType = AnnotationToolType.PEN.name,
            colorArgb = Color.BLACK,
            strokeWidth = 4.5f,
            opacity = 1.0f,
            pointsEncoded = NormalizedPoint.encodeList(
                listOf(NormalizedPoint(0.2f, 0.2f, 0.9f), NormalizedPoint(0.5f, 0.2f, 0.9f))
            )
        )
        vm.commitAnnotation(stroke)
        drainUntil { dao.getAnnotationsForPage(docId, 0).size == 1 && vm.activeAnnotations.value.size == 1 && vm.canUndo.value }
        val pageAnns = dao.getAnnotationsForPage(docId, 0)
        assertEquals(1, pageAnns.size)
        assertTrue(vm.canUndo.value)

        // 2. Transform (move) -> Undo restores original coordinates -> Redo restores moved coordinates
        val committed = pageAnns.first()
        val moved = committed.copy(
            pointsEncoded = NormalizedPoint.encodeList(
                listOf(NormalizedPoint(0.4f, 0.4f, 0.9f), NormalizedPoint(0.7f, 0.4f, 0.9f))
            )
        )
        vm.updateAnnotationsBatch(listOf(moved))
        drainUntil {
            val first = dao.getAnnotationsForPage(docId, 0).firstOrNull()
            first != null && abs(first.getPoints().first().x - 0.4f) < 0.001f
        }
        assertEquals(0.4f, dao.getAnnotationsForPage(docId, 0).first().getPoints().first().x, 0.001f)

        vm.undoAnnotation()
        drainUntil {
            val first = dao.getAnnotationsForPage(docId, 0).firstOrNull()
            first != null && abs(first.getPoints().first().x - 0.2f) < 0.001f && vm.canRedo.value
        }
        assertEquals(0.2f, dao.getAnnotationsForPage(docId, 0).first().getPoints().first().x, 0.001f)
        assertTrue(vm.canRedo.value)

        vm.redoAnnotation()
        drainUntil {
            val first = dao.getAnnotationsForPage(docId, 0).firstOrNull()
            first != null && abs(first.getPoints().first().x - 0.4f) < 0.001f && vm.activeAnnotations.value.isNotEmpty()
        }
        assertEquals(0.4f, dao.getAnnotationsForPage(docId, 0).first().getPoints().first().x, 0.001f)

        // 3. Partial erase -> Undo restores pre-erase stroke -> Redo re-splits
        val fragA = moved.copy(
            id = 0L,
            pointsEncoded = NormalizedPoint.encodeList(listOf(NormalizedPoint(0.40f, 0.40f, 0.9f)))
        )
        val fragB = moved.copy(
            id = 0L,
            pointsEncoded = NormalizedPoint.encodeList(listOf(NormalizedPoint(0.70f, 0.40f, 0.9f)))
        )
        vm.applyPhysicalPartialEraseBatch(listOf(committed.id), listOf(fragA, fragB))
        drainUntil { dao.getAnnotationsForPage(docId, 0).size == 2 && !vm.canRedo.value }
        assertEquals(2, dao.getAnnotationsForPage(docId, 0).size)

        vm.undoAnnotation()
        drainUntil { dao.getAnnotationsForPage(docId, 0).size == 1 && vm.canRedo.value }
        val restoredPreErase = dao.getAnnotationsForPage(docId, 0)
        assertEquals(1, restoredPreErase.size)
        assertEquals(0.4f, restoredPreErase.first().getPoints().first().x, 0.001f)

        vm.redoAnnotation()
        drainUntil { dao.getAnnotationsForPage(docId, 0).size == 2 && !vm.canRedo.value }
        assertEquals(2, dao.getAnnotationsForPage(docId, 0).size)

        dao.deleteAllAnnotationsForDocument(docId)
        dao.deleteDocumentById(docId)
    }

    @Test
    fun `12 palm rejection blocks palm and touch in stylus-only mode without breaking finger drawing`() {
        val now = 10_000L
        // Finger drawing works when stylusOnlyPalmRejection = false
        assertFalse(
            shouldRejectTouchForPalm(
                pointerType = PointerType.Touch,
                stylusOnlyPalmRejection = false,
                isPalmToolType = false,
                isCanceledFlag = false,
                touchMajorPx = 18f,
                lastStylusActiveMs = 0L,
                nowMs = now
            )
        )
        // Finger is blocked when stylusOnlyPalmRejection = true
        assertTrue(
            shouldRejectTouchForPalm(
                pointerType = PointerType.Touch,
                stylusOnlyPalmRejection = true,
                isPalmToolType = false,
                isCanceledFlag = false,
                touchMajorPx = 18f,
                lastStylusActiveMs = 0L,
                nowMs = now
            )
        )
        // Stylus and Stylus Eraser are ALWAYS allowed even when stylusOnlyPalmRejection = true
        assertFalse(
            shouldRejectTouchForPalm(
                pointerType = PointerType.Stylus,
                stylusOnlyPalmRejection = true,
                isPalmToolType = false,
                isCanceledFlag = false,
                touchMajorPx = 12f,
                lastStylusActiveMs = now,
                nowMs = now
            )
        )
        assertFalse(
            shouldRejectTouchForPalm(
                pointerType = PointerType.Eraser,
                stylusOnlyPalmRejection = true,
                isPalmToolType = false,
                isCanceledFlag = false,
                touchMajorPx = 12f,
                lastStylusActiveMs = now,
                nowMs = now
            )
        )
        // Palm tool type, OS cancel flag, large touch while stylus active, and giant palm contact are always rejected
        assertTrue(shouldRejectTouchForPalm(PointerType.Touch, false, isPalmToolType = true, isCanceledFlag = false, 20f, 0L, now))
        assertTrue(shouldRejectTouchForPalm(PointerType.Touch, false, isPalmToolType = false, isCanceledFlag = true, 20f, 0L, now))
        assertTrue(shouldRejectTouchForPalm(PointerType.Touch, false, isPalmToolType = false, isCanceledFlag = false, 58f, now - 200L, now))
        assertTrue(shouldRejectTouchForPalm(PointerType.Touch, false, isPalmToolType = false, isCanceledFlag = false, 165f, 0L, now))
    }

    @Test
    fun `13 stylus pressure and tilt modulate dynamic stroke weight accurately`() {
        val lightStylus = NaturalHandwritingEngine.computeDynamicPressure(
            tool = AnnotationToolType.FOUNTAIN_PEN,
            velocityNormPerMs = 0.001f,
            previousSmoothedPressure = 0.35f,
            rawHardwarePressure = 0.25f,
            isStylus = true,
            tiltRad = 0f
        )
        val heavyStylus = NaturalHandwritingEngine.computeDynamicPressure(
            tool = AnnotationToolType.FOUNTAIN_PEN,
            velocityNormPerMs = 0.001f,
            previousSmoothedPressure = 1.15f,
            rawHardwarePressure = 1.25f,
            isStylus = true,
            tiltRad = 0f
        )
        assertTrue("Heavy stylus pressure ($heavyStylus) must exceed light ($lightStylus)", heavyStylus > lightStylus + 0.4f)

        val uprightPencil = NaturalHandwritingEngine.computeDynamicPressure(
            tool = AnnotationToolType.PENCIL,
            velocityNormPerMs = 0.001f,
            previousSmoothedPressure = 0.90f,
            rawHardwarePressure = 0.90f,
            isStylus = true,
            tiltRad = 0.05f
        )
        val tiltedPencil = NaturalHandwritingEngine.computeDynamicPressure(
            tool = AnnotationToolType.PENCIL,
            velocityNormPerMs = 0.001f,
            previousSmoothedPressure = 0.90f,
            rawHardwarePressure = 0.90f,
            isStylus = true,
            tiltRad = 0.85f
        )
        assertTrue("Tilted stylus shading ($tiltedPencil) must widen pencil stroke vs upright ($uprightPencil)", tiltedPencil > uprightPencil)
    }

    @Test
    fun `14 JVM handwriting pipeline latency benchmark stays sub-millisecond per sample`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pdfEngine = PdfEngine(context)
        val catmullOut = ArrayList<NormalizedPoint>(16)

        val sampleStartNs = System.nanoTime()
        var last = NormalizedPoint(0.05f, 0.50f, 0.9f)
        var prevPrev: NormalizedPoint? = null
        var p = 0.9f
        for (i in 1..1000) {
            val t = i / 1000f
            val raw = NormalizedPoint(0.05f + t * 0.90f, 0.50f + 0.08f * sin(t * 20.0 * PI).toFloat(), 0.85f)
            p = NaturalHandwritingEngine.computeDynamicPressure(AnnotationToolType.FOUNTAIN_PEN, 0.002f, p, 0.85f, false)
            val filtered = NaturalHandwritingEngine.filterPointCornerPreserving(raw.copy(pressure = p), last, prevPrev, 0.002f, AnnotationToolType.FOUNTAIN_PEN)
            catmullOut.clear()
            NaturalHandwritingEngine.interpolateCatmullRomSegment(prevPrev ?: last, last, filtered, filtered, 0.0040f, catmullOut)
            prevPrev = last
            last = filtered
        }
        val sampleElapsedMs = (System.nanoTime() - sampleStartNs) / 1_000_000.0

        val stroke250 = (0 until 250).map { i ->
            val t = i / 250f
            NormalizedPoint(0.10f + t * 0.80f, 0.50f + 0.05f * sin(t * 10.0 * PI).toFloat(), 0.45f + 0.55f * (i % 7) / 6f)
        }
        val bmp = Bitmap.createBitmap(800, 1000, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val drawStartNs = System.nanoTime()
        repeat(50) {
            pdfEngine.drawLiveStrokeDirectOnCanvas(
                canvas = canvas,
                width = 800f,
                height = 1000f,
                tool = AnnotationToolType.FOUNTAIN_PEN,
                colorArgb = Color.BLUE,
                strokeWidth = 5.5f,
                opacity = 1.0f,
                points = stroke250
            )
        }
        val drawElapsedMs = (System.nanoTime() - drawStartNs) / 1_000_000.0
        bmp.recycle()

        println("BENCHMARK: 1000-sample ink pipeline=${sampleElapsedMs}ms, 50x250pt FountainPen renders=${drawElapsedMs}ms")
        assertTrue("1000-sample ink pipeline took too long: ${sampleElapsedMs}ms", sampleElapsedMs < 250.0)
        assertTrue("50x250-point FountainPen renders took too long: ${drawElapsedMs}ms", drawElapsedMs < 1500.0)
    }
}
