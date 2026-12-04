package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import com.example.converter.CompressMediaType
import com.example.converter.Gif89aLzwEncoder
import com.example.converter.UniversalCompressionEngine
import com.example.core.database.NotebookPaperStyle
import com.example.pdf.engine.PdfEngine
import com.example.pdf.engine.SampleLibraryGenerator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class UniversalCompressorRobolectricTest {

    @Test
    fun `verify continuous 0 to 100 range parameters and extreme mode monotonic scaling`() {
        val p0 = UniversalCompressionEngine.resolveParameters(0, isExtremeMode = false)
        val p37 = UniversalCompressionEngine.resolveParameters(37, isExtremeMode = false)
        val p73 = UniversalCompressionEngine.resolveParameters(73, isExtremeMode = false)
        val p100 = UniversalCompressionEngine.resolveParameters(100, isExtremeMode = false)
        val pExtreme = UniversalCompressionEngine.resolveParameters(45, isExtremeMode = true)

        assertEquals(0, p0.effectivePercent)
        assertEquals(37, p37.effectivePercent)
        assertEquals(73, p73.effectivePercent)
        assertEquals(100, p100.effectivePercent)
        assertEquals(100, pExtreme.effectivePercent)
        assertTrue(pExtreme.isExtremeMode)

        // Monotonic DPI & quality decrease from 0% -> 37% -> 73% -> 100% -> Extreme
        assertTrue(p0.pdfTargetDpi > p37.pdfTargetDpi)
        assertTrue(p37.pdfTargetDpi > p73.pdfTargetDpi)
        assertTrue(p73.pdfTargetDpi > p100.pdfTargetDpi)
        assertTrue(p100.pdfTargetDpi >= pExtreme.pdfTargetDpi)

        assertTrue(p0.photoJpegQuality > p37.photoJpegQuality)
        assertTrue(p37.photoJpegQuality > p73.photoJpegQuality)
        assertTrue(p73.photoJpegQuality > p100.photoJpegQuality)
        assertTrue(p100.photoJpegQuality > pExtreme.photoJpegQuality)

        // Live byte estimation decreases monotonically across all 4 categories
        val baseBytes = 10_000_000L
        CompressMediaType.entries.forEach { category ->
            val est20 = UniversalCompressionEngine.estimateCompressedBytes(baseBytes, category, 20, false)
            val est65 = UniversalCompressionEngine.estimateCompressedBytes(baseBytes, category, 65, false)
            val estExtreme = UniversalCompressionEngine.estimateCompressedBytes(baseBytes, category, 65, true)
            assertTrue("Expected est20 < baseBytes for $category", est20 < baseBytes)
            assertTrue("Expected est65 < est20 for $category", est65 < est20)
            assertTrue("Expected estExtreme <= est65 for $category", estExtreme <= est65)
        }
    }

    @Test
    fun `verify pdf compression across 0 to 100 range and extreme compress produces valid smaller pdf`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pdfEngine = PdfEngine(context)
        val engine = UniversalCompressionEngine(context, pdfEngine)

        val sourcePdf = File(context.cacheDir, "compressor_test_source.pdf")
        SampleLibraryGenerator.createNotebookBasePdf(
            targetFile = sourcePdf,
            title = "Compression Test Notebook",
            pageCount = 2,
            paperStyle = NotebookPaperStyle.GRID_GRAPH,
            isLandscape = false
        )
        assertTrue(sourcePdf.exists() && sourcePdf.length() > 0L)

        val inputItem = engine.inspectLocalFile(sourcePdf, CompressMediaType.PDF, "Compression Test Notebook")
        assertNotNull(inputItem)

        val result60 = engine.compressMedia(
            item = inputItem!!,
            compressionPercent = 60,
            isExtremeMode = false
        )
        assertNotNull(result60)
        assertTrue(result60!!.outputFile.exists())
        assertTrue(pdfEngine.getPageCount(result60.outputFile) >= 1)

        val resultExtreme = engine.compressMedia(
            item = inputItem,
            compressionPercent = 100,
            isExtremeMode = true
        )
        assertNotNull(resultExtreme)
        assertTrue(resultExtreme!!.outputFile.exists())
        assertTrue(resultExtreme.isExtremeMode)
        assertEquals(100, resultExtreme.appliedPercent)
        assertTrue(pdfEngine.getPageCount(resultExtreme.outputFile) >= 1)
    }

    @Test
    fun `verify photo compression across arbitrary percentages and extreme mode`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = UniversalCompressionEngine(context, PdfEngine(context))

        val photoFile = File(context.cacheDir, "compressor_test_photo.jpg")
        val bmp = Bitmap.createBitmap(960, 1280, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 32) {
            paint.color = Color.rgb((i * 23) % 255, (70 + i * 11) % 255, (140 + i * 7) % 255)
            canvas.drawRect(0f, i * 40f, 960f, (i + 1) * 40f, paint)
        }
        FileOutputStream(photoFile).use { fos ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 100, fos)
        }

        val inputItem = engine.inspectLocalFile(photoFile, CompressMediaType.PHOTO, "Test Photo")
        assertNotNull(inputItem)

        val res45 = engine.compressMedia(inputItem!!, compressionPercent = 45, isExtremeMode = false)
        assertNotNull(res45)
        assertTrue(res45!!.outputFile.exists())
        assertTrue(res45.compressedBytes < res45.originalBytes)

        val resExtreme = engine.compressMedia(inputItem, compressionPercent = 100, isExtremeMode = true)
        assertNotNull(resExtreme)
        assertTrue(resExtreme!!.outputFile.exists())
        assertTrue(resExtreme.compressedBytes <= res45.compressedBytes)

        val decoded = BitmapFactory.decodeFile(resExtreme.outputFile.absolutePath)
        assertNotNull(decoded)
    }

    @Test
    fun `verify gif89a lzw multi-frame compression and extreme mode`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = UniversalCompressionEngine(context, PdfEngine(context))

        val gifFile = File(context.cacheDir, "compressor_test_anim.gif")
        val frames = (0 until 4).map { idx ->
            val b = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            c.drawColor(Color.rgb(25, 35, 65))
            val p = Paint().apply { color = Color.rgb(240, (60 + idx * 45) % 255, 90) }
            c.drawCircle(120f, 120f, 35f + idx * 15f, p)
            b
        }
        FileOutputStream(gifFile).use { fos ->
            Gif89aLzwEncoder.encodeAnimatedGif(frames, delayCentiseconds = 8, colorBits = 7, out = fos)
        }
        assertTrue(gifFile.exists() && gifFile.length() > 64L)

        val inputItem = engine.inspectLocalFile(gifFile, CompressMediaType.GIF, "Test Anim GIF")
        assertNotNull(inputItem)

        val resExtreme = engine.compressMedia(inputItem!!, compressionPercent = 100, isExtremeMode = true)
        assertNotNull(resExtreme)
        assertTrue(resExtreme!!.outputFile.exists())
        assertTrue(resExtreme.compressedBytes < resExtreme.originalBytes)

        // Verify valid GIF89a header signature
        val headerBytes = resExtreme.outputFile.readBytes().take(6).toByteArray()
        assertEquals("GIF89a", String(headerBytes, Charsets.US_ASCII))
    }

    @Test
    fun `verify video compression and extreme mode shrink output stream`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = UniversalCompressionEngine(context, PdfEngine(context))

        val videoFile = File(context.cacheDir, "compressor_test_clip.mp4")
        val payload = ByteArray(180 * 1024) { idx -> ((idx * 19 + 7) and 0xFF).toByte() }
        videoFile.writeBytes(payload)

        val inputItem = engine.inspectLocalFile(videoFile, CompressMediaType.VIDEO, "Test Video Clip")
        assertNotNull(inputItem)

        val res50 = engine.compressMedia(inputItem!!, compressionPercent = 50, isExtremeMode = false)
        assertNotNull(res50)
        assertTrue(res50!!.outputFile.exists())
        assertTrue(res50.compressedBytes < res50.originalBytes)

        val resExtreme = engine.compressMedia(inputItem, compressionPercent = 100, isExtremeMode = true)
        assertNotNull(resExtreme)
        assertTrue(resExtreme!!.outputFile.exists())
        assertTrue(resExtreme.compressedBytes < res50.compressedBytes)
    }

    @Test
    fun `verify 500 plus scanner batch limit and camscanner full hd auto bw deblur engine`() {
        assertTrue(
            "Scanner batch capacity must support 500+ pages",
            com.example.converter.DocumentConverters.MAX_SCANNER_BATCH_PAGES >= 500
        )

        // Create a shadowed document (left half bright 225, right half shadowed 145) with blurry low-contrast ink strokes
        val w = 320
        val h = 240
        val raw = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val bgLum = if (x < w / 2) 225 else 148
                raw.setPixel(x, y, Color.rgb(bgLum, bgLum, bgLum))
            }
        }
        // Draw simulated blurry faint text strokes (only 38..48 luminance units darker than local shadowed background)
        // with soft blurred halo edges
        val strokeY = h / 2
        for (x in 40 until w - 40) {
            val bgLum = if (x < w / 2) 225 else 148
            // Core of blurry stroke
            val coreLum = (bgLum - 46).coerceAtLeast(30)
            // Halo of blurry stroke
            val halo1Lum = (bgLum - 26).coerceAtLeast(30)
            val halo2Lum = (bgLum - 12).coerceAtLeast(30)

            raw.setPixel(x, strokeY, Color.rgb(coreLum, coreLum, coreLum))
            raw.setPixel(x, strokeY - 1, Color.rgb(halo1Lum, halo1Lum, halo1Lum))
            raw.setPixel(x, strokeY + 1, Color.rgb(halo1Lum, halo1Lum, halo1Lum))
            raw.setPixel(x, strokeY - 2, Color.rgb(halo2Lum, halo2Lum, halo2Lum))
            raw.setPixel(x, strokeY + 2, Color.rgb(halo2Lum, halo2Lum, halo2Lum))
        }

        val page = com.example.converter.EditableImagePage(
            rawBitmap = raw,
            filterMode = com.example.converter.ScannerFilterMode.BLACK_AND_WHITE,
            autoEdgeCrop = false,
            deblur = 1.0f,
            sharpen = 0.85f
        )
        val processed = com.example.converter.DocumentConverters.renderProcessedBitmap(page)

        // 1. Both bright and shadowed paper background regions must become pure studio white (255)
        val brightBgOut = Color.red(processed.getPixel(80, 40))
        val shadowedBgOut = Color.red(processed.getPixel(240, 40))
        assertEquals(255, brightBgOut)
        assertEquals(255, shadowedBgOut)

        // 2. Blurry stroke cores in both bright and shadowed halves must be reconstructed into deep black ink
        val brightStrokeOut = Color.red(processed.getPixel(80, strokeY))
        val shadowedStrokeOut = Color.red(processed.getPixel(240, strokeY))
        assertTrue("Expected deep black ink on bright half but got $brightStrokeOut", brightStrokeOut <= 35)
        assertTrue("Expected deep black ink on shadowed half but got $shadowedStrokeOut", shadowedStrokeOut <= 35)

        // 3. Verify CamScanner Multi-Cue 4-Corner Auto-Crop on a Textbook Page over a WHITE-COTTON Floral Bedsheet
        //    (50% bright white cotton gaps between pink/red roses and green leaves, adjacent left book page across
        //    a vertical spine at x=0.18, right page-stack shadow at x=0.85, top edge at y=0.14, bottom shadow at y=0.68,
        //    and a solid black "ভেক্টর ক্যালকুলাস" header box inside the top of the page).
        val sceneW = 360
        val sceneH = 480
        val floralScene = Bitmap.createBitmap(sceneW, sceneH, Bitmap.Config.ARGB_8888)
        for (y in 0 until sceneH) {
            for (x in 0 until sceneW) {
                // Realistic white-cotton floral bedsheet: white cotton cloth with scattered red/pink flowers and green leaves
                val gx = x / 10
                val gy = y / 10
                val pattern = (gx * 3 + gy * 5) % 4
                val floralColor = when (pattern) {
                    0 -> Color.rgb(215, 65, 88)   // Red/pink rose petal
                    1 -> Color.rgb(238, 236, 232) // White cotton bedsheet background gap!
                    2 -> Color.rgb(92, 148, 82)   // Green leaf
                    else -> Color.rgb(235, 232, 226) // White cotton bedsheet background gap!
                }
                floralScene.setPixel(x, y, floralColor)
            }
        }
        val pageTop = (sceneH * 0.14f).toInt()
        val pageBot = (sceneH * 0.68f).toInt()
        val spineX = (sceneW * 0.18f).toInt()
        val pageRight = (sceneW * 0.85f).toInt()
        for (y in pageTop..pageBot) {
            // Left adjacent book page (x in 0.02..0.17)
            for (x in (sceneW * 0.02f).toInt() until spineX - 2) {
                floralScene.setPixel(x, y, Color.rgb(224, 222, 218))
            }
            // Dark book spine crease at x = 0.18
            for (x in (spineX - 2)..(spineX + 2)) {
                floralScene.setPixel(x, y, Color.rgb(65, 62, 60))
            }
            // Main right-hand textbook page (x in 0.18..0.85)
            for (x in (spineX + 3)..pageRight) {
                floralScene.setPixel(x, y, Color.rgb(236, 236, 234))
            }
            // Right-hand page stack edge shadow at x = 0.85..0.87
            for (x in (pageRight + 1)..(pageRight + 5).coerceAtMost(sceneW - 1)) {
                floralScene.setPixel(x, y, Color.rgb(90, 86, 82))
            }
        }
        // Top and bottom physical page border shadows
        for (x in spineX..pageRight) {
            for (dy in -2..1) {
                floralScene.setPixel(x, (pageTop + dy).coerceIn(0, sceneH - 1), Color.rgb(88, 84, 80))
                floralScene.setPixel(x, (pageBot + dy).coerceIn(0, sceneH - 1), Color.rgb(72, 68, 64))
            }
        }
        // Draw solid black header box ("ভেক্টর ক্যালকুলাস" banner) inside the main page below small page number line
        for (x in (spineX + 55)..(pageRight - 55)) {
            if (x % 3 != 0) floralScene.setPixel(x, pageTop + 14, Color.rgb(40, 40, 42))
        }
        for (y in (pageTop + 26)..(pageTop + 48)) {
            for (x in (spineX + 20)..(pageRight - 20)) {
                floralScene.setPixel(x, y, Color.rgb(22, 24, 26))
            }
        }
        // Draw printed horizontal text lines & equations across the textbook page
        for (lineIdx in 0 until 12) {
            val ly = pageTop + 66 + lineIdx * 14
            if (ly < pageBot - 18) {
                for (x in (spineX + 22)..(pageRight - 24)) {
                    if ((x + lineIdx * 7) % 4 != 0) {
                        floralScene.setPixel(x, ly, Color.rgb(32, 34, 36))
                        floralScene.setPixel(x, ly + 1, Color.rgb(48, 50, 52))
                    }
                }
            }
        }

        val detectedQuad = com.example.converter.DocumentConverters.detectDocumentQuad(floralScene)
        // Must crop out the left book spine (tlX >= 0.14), white-cotton floral right border (trX <= 0.90),
        // top floral border (tlY >= 0.10 && tlY <= 0.20, NOT mistaking the black header banner for top edge),
        // and bottom white-cotton floral bedsheet (brY <= 0.74)!
        assertTrue("Expected tlX to stop at book spine (>= 0.14) but got ${detectedQuad.tlX}", detectedQuad.tlX >= 0.14f)
        assertTrue("Expected trX to crop white-cotton floral right border (<= 0.90) but got ${detectedQuad.trX}", detectedQuad.trX <= 0.90f)
        assertTrue("Expected tlY to capture top above header banner (0.09..0.20) but got ${detectedQuad.tlY}", detectedQuad.tlY in 0.09f..0.20f)
        assertTrue("Expected brY to crop bottom white-cotton floral bedsheet (<= 0.74) but got ${detectedQuad.brY}", detectedQuad.brY <= 0.74f)

        val warped = com.example.converter.DocumentConverters.warpPerspectiveQuad(floralScene, detectedQuad)
        assertTrue(warped.width >= 150 && warped.height >= 150)

        // 4. Verify CamScanner Book Mode 2-Page Auto-Splitter (L->R and R->L)
        val (leftPage, rightPage) = com.example.converter.DocumentConverters.splitBookSpreadIntoTwoPages(raw, rightToLeft = false)
        assertTrue(leftPage.width in 100..220 && rightPage.width in 100..220)
        assertEquals(h, leftPage.height)
        assertEquals(h, rightPage.height)

        // 5. Verify CamScanner ID Card Front + Back 1:1 A4 Sheet Combiner
        val a4IdSheet = com.example.converter.DocumentConverters.mergeIdCardFrontAndBackOnA4(leftPage, rightPage)
        assertEquals(1400, a4IdSheet.width)
        assertEquals(1980, a4IdSheet.height)

        // 6. Verify CamScanner Anti-Counterfeit Watermark & All Signature Filters
        for (filter in listOf(
            com.example.converter.ScannerFilterMode.AUTO_ENHANCE_HD,
            com.example.converter.ScannerFilterMode.SUPER_CLEAR,
            com.example.converter.ScannerFilterMode.WHITEBOARD,
            com.example.converter.ScannerFilterMode.ECO_TONER
        )) {
            val outBmp = com.example.converter.DocumentConverters.renderProcessedBitmap(
                page.copy(
                    filterMode = filter,
                    stampOption = com.example.converter.DocumentStampOption.APPROVED
                )
            )
            assertEquals(w, outBmp.width)
            assertEquals(h, outBmp.height)
        }

        // 7. Verify 120Hz Curvature-Damped Kalman Tip Predictor, Curve-Preserving Simplifier & Zero-Allocation Bitmap Pool
        val p0 = com.example.core.database.NormalizedPoint(0.20f, 0.20f, 0.9f)
        val p1 = com.example.core.database.NormalizedPoint(0.22f, 0.20f, 0.9f)
        val p2Straight = com.example.core.database.NormalizedPoint(0.24f, 0.20f, 0.9f)
        val predictedStraight = com.example.editor.NaturalHandwritingEngine.predictCurvatureDampedTip(
            currPt = p2Straight,
            prevPt = p1,
            prevPrevPt = p0,
            dtMs = 8L
        )
        assertNotNull("Expected forward lookahead tip on straight trajectory", predictedStraight)
        assertTrue(predictedStraight!!.x > p2Straight.x)

        // Sharp 90-degree corner turn should damp lookahead to null to prevent corner overshoot
        val p2SharpCorner = com.example.core.database.NormalizedPoint(0.22f, 0.23f, 0.9f)
        val predictedCorner = com.example.editor.NaturalHandwritingEngine.predictCurvatureDampedTip(
            currPt = p2SharpCorner,
            prevPt = p1,
            prevPrevPt = p0,
            dtMs = 8L
        )
        org.junit.Assert.assertNull("Expected lookahead damping at sharp 90-degree corner", predictedCorner)

        // Verify applyDeterministicStrokeTaper preserves 100% exact vertex count & (x, y) coordinates so ink NEVER jumps on touch release!
        val denseCollinear = (0..120).map { idx ->
            com.example.core.database.NormalizedPoint(0.10f + idx * 0.005f, 0.30f, 0.8f)
        }
        val taperedExact = com.example.editor.NaturalHandwritingEngine.applyDeterministicStrokeTaper(
            points = denseCollinear,
            tool = com.example.core.database.AnnotationToolType.PEN
        )
        assertEquals(
            "Expected vertex-preserving taper to keep exact live vertex count (121) so stroke never shifts on lift",
            denseCollinear.size,
            taperedExact.size
        )
        assertEquals(denseCollinear[60].x, taperedExact[60].x, 0.00001f)
        assertEquals(denseCollinear[60].y, taperedExact[60].y, 0.00001f)

        val simplified = com.example.editor.NaturalHandwritingEngine.simplifyStrokePreservingCurves(denseCollinear)
        assertTrue(
            "Expected standalone curve-preserving simplifier to decimate collinear vertices (< 40), got ${simplified.size}",
            simplified.size < 40
        )

        // 8. Verify 3D Book Zoomed Mode: 1-Finger Hold + 2nd-Finger Swipe within 4 Seconds (4000ms) Page Turn Detector
        val nextDir = com.example.editor.detectHoldOneFingerAndSecondFingerSwipeDirection(
            secondFingerDelayMs = 2400L,
            anchorMovedPx = 10f,
            swipeDx = -95f,
            swipeDy = 12f
        )
        assertEquals("Expected left swipe (-95px) within 4s to trigger Next Page (+1)", 1, nextDir)

        val prevDir = com.example.editor.detectHoldOneFingerAndSecondFingerSwipeDirection(
            secondFingerDelayMs = 3850L,
            anchorMovedPx = 14f,
            swipeDx = 110f,
            swipeDy = -15f
        )
        assertEquals("Expected right swipe (+110px) within 4s to trigger Previous Page (-1)", -1, prevDir)

        val expiredDir = com.example.editor.detectHoldOneFingerAndSecondFingerSwipeDirection(
            secondFingerDelayMs = 4500L,
            anchorMovedPx = 8f,
            swipeDx = -120f,
            swipeDy = 5f
        )
        assertEquals("Expected swipe after 4s (4500ms) not to trigger hold-swipe page turn (0)", 0, expiredDir)

        val pinchMovingAnchorDir = com.example.editor.detectHoldOneFingerAndSecondFingerSwipeDirection(
            secondFingerDelayMs = 1200L,
            anchorMovedPx = 65f,
            swipeDx = -120f,
            swipeDy = 5f
        )
        assertEquals("Expected moving 1st finger (65px > 46px slop) to be treated as pinch/pan (0)", 0, pinchMovingAnchorDir)

        // 9. Verify Enhanced Optical AF Sharpness Detector & STRICT Focus-Box-Only Capture Cropping
        // Create a 300x400 capture image: bright RED outside region + pure WHITE interior inside [0.25..0.75, 0.25..0.75]
        val capW = 300
        val capH = 400
        val strictTestBmp = Bitmap.createBitmap(capW, capH, Bitmap.Config.ARGB_8888)
        for (y in 0 until capH) {
            for (x in 0 until capW) {
                val inside = x in (capW / 4)..(capW * 3 / 4) && y in (capH / 4)..(capH * 3 / 4)
                val color = if (inside) {
                    // Add sharp alternating ink bars inside the focus box to test Laplacian sharpness
                    if (y % 6 == 0 && x in (capW / 3)..(capW * 2 / 3)) Color.rgb(18, 18, 22) else Color.rgb(248, 248, 248)
                } else {
                    Color.rgb(235, 25, 35) // Bright RED outside the focus box!
                }
                strictTestBmp.setPixel(x, y, color)
            }
        }
        val focusBoxQuad = com.example.converter.PerspectiveQuad(
            tlX = 0.26f, tlY = 0.26f,
            trX = 0.74f, trY = 0.26f,
            brX = 0.74f, brY = 0.74f,
            blX = 0.26f, blY = 0.74f
        )
        val sharpScore = com.example.converter.DocumentConverters.computeFocusSharpnessScore(strictTestBmp, focusBoxQuad)
        val flatWhiteBmp = Bitmap.createBitmap(168, 224, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        val flatScore = com.example.converter.DocumentConverters.computeFocusSharpnessScore(flatWhiteBmp, focusBoxQuad)
        assertTrue("Expected sharp text inside Focus Box ($sharpScore) > blurry/flat ($flatScore)", sharpScore > flatScore + 0.15f)

        val strictlyCropped = com.example.converter.DocumentConverters.cropStrictlyToFocusBox(
            capturedBitmap = strictTestBmp,
            previewQuad = focusBoxQuad,
            previewWidth = 300,
            previewHeight = 400
        )
        // Verify ZERO bright red outside pixels leaked into the 4 corners or center of the strictly cropped bitmap!
        val checkCoords = listOf(
            4 to 4,
            (strictlyCropped.width - 5) to 4,
            4 to (strictlyCropped.height - 5),
            (strictlyCropped.width - 5) to (strictlyCropped.height - 5),
            (strictlyCropped.width / 2) to (strictlyCropped.height / 2)
        )
        checkCoords.forEach { (cx, cy) ->
            val px = strictlyCropped.getPixel(cx.coerceIn(0, strictlyCropped.width - 1), cy.coerceIn(0, strictlyCropped.height - 1))
            val isOutsideRed = Color.red(px) > 180 && Color.green(px) < 80 && Color.blue(px) < 80
            assertTrue("Detected leaked outside red pixel at ($cx, $cy) in strict focus-box crop!", !isOutsideRed)
        }

        // Verify SilentPerformanceBoosterEngine zero-allocation Bitmap pool reuse
        com.example.core.performance.SilentPerformanceBoosterEngine.clearBitmapPool()
        val pooled1 = com.example.core.performance.SilentPerformanceBoosterEngine.acquirePooledBitmap(128, 128)
        com.example.core.performance.SilentPerformanceBoosterEngine.releasePooledBitmap(pooled1)
        val pooled2 = com.example.core.performance.SilentPerformanceBoosterEngine.acquirePooledBitmap(128, 128)
        assertTrue("Expected pooled bitmap instance reuse", pooled1 === pooled2)

        // 10. Verify Margin-Guard Paper Detector, Acne/Speckle Cleaner, Warm-Cast Color Accuracy & 200% Text Sharpness
        val detectionRes = com.example.converter.DocumentConverters.detectPaperWithMarginGuard(floralScene, marginGuard = true)
        assertTrue("Expected confident paper detection >= 0.45", detectionRes.confidence >= 0.45f)
        assertTrue("Expected Margin-Guard to verify safe text margins", detectionRes.marginSafe)

        // Create a warm yellow-lit document (R=242, G=224, B=176) with isolated 1px dark paper acne dot & solid stroke
        val warmW = 240
        val warmH = 160
        val warmBmp = Bitmap.createBitmap(warmW, warmH, Bitmap.Config.ARGB_8888)
        for (y in 0 until warmH) {
            for (x in 0 until warmW) {
                warmBmp.setPixel(x, y, Color.rgb(242, 224, 176))
            }
        }
        // Isolated 1px dark paper acne/dust dot at (50, 40)
        warmBmp.setPixel(50, 40, Color.rgb(90, 82, 65))
        // Solid printed stroke line across y = 100
        for (x in 30 until 210) {
            warmBmp.setPixel(x, 100, Color.rgb(35, 32, 28))
            warmBmp.setPixel(x, 101, Color.rgb(38, 35, 30))
        }
        val studioClean = com.example.converter.DocumentConverters.renderProcessedBitmap(
            com.example.converter.EditableImagePage(
                rawBitmap = warmBmp,
                filterMode = com.example.converter.ScannerFilterMode.AUTO_ENHANCE_HD,
                autoEdgeCrop = false,
                marginGuard = true,
                dewarpCurvedPage = true,
                acneRemover = true,
                whiteSmoother = true,
                colorAccuracy = true,
                ultraSharpText = true
            )
        )
        // Warm paper background and healed isolated acne dot must both render pure neutral white (#FFFFFF)
        val warmBgPixel = studioClean.getPixel(120, 30)
        assertEquals(255, Color.red(warmBgPixel))
        assertEquals(255, Color.green(warmBgPixel))
        assertEquals(255, Color.blue(warmBgPixel))
        val healedAcnePixel = studioClean.getPixel(50, 40)
        assertTrue("Expected isolated paper acne dot healed >= 235, got ${Color.red(healedAcnePixel)}", Color.red(healedAcnePixel) >= 235)
        // Printed text line must remain razor-sharp black
        val sharpInkPixel = studioClean.getPixel(120, 100)
        assertTrue("Expected crisp dark text stroke <= 35, got ${Color.red(sharpInkPixel)}", Color.red(sharpInkPixel) <= 35)
    }
}
