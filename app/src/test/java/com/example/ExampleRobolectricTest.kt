package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.converter.DocumentConverters
import com.example.converter.PdfPageSizeOption
import com.example.core.database.NotebookPaperStyle
import com.example.core.database.NormalizedPoint
import com.example.core.database.ReaderColorFilterMode
import com.example.core.database.TextEditAlignment
import com.example.core.database.TextEditFontFamily
import com.example.core.database.TextEditPayload
import com.example.pdf.engine.PdfEngine
import com.example.pdf.engine.SampleLibraryGenerator
import com.example.ui.theme.FolioThemeMode
import com.example.ui.theme.getColorSchemeForMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import android.graphics.Bitmap
import android.graphics.Color
import androidx.room.Room
import com.example.core.database.AppDatabase
import com.example.core.database.DocumentCategory
import com.example.core.database.DocumentEntity
import com.example.core.database.FolioSessionCache
import com.example.editor.AssetKind
import com.example.editor.AssetRefineConfig
import com.example.editor.BgRemovalMode
import com.example.editor.TransparentAssetProcessor
import com.example.viewmodel.AppScreen
import com.example.viewmodel.DashboardSection
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `verify app name and annotation coordinate serialization`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Folio PDF", appName)

        val points = listOf(
            NormalizedPoint(0.25f, 0.50f, 0.85f),
            NormalizedPoint(0.75f, 0.90f, 1.0f)
        )
        val encoded = NormalizedPoint.encodeList(points)
        val decoded = NormalizedPoint.decodeList(encoded)
        assertEquals(2, decoded.size)
        assertEquals(0.25f, decoded[0].x, 0.001f)
        assertEquals(0.90f, decoded[1].y, 0.001f)
    }

    @Test
    fun `verify v2 bangla text edit payload and eye relaxation theme palettes`() {
        val payload = TextEditPayload(
            editedText = "বাংলা পিডিএফ এডিটর — পরীক্ষা ১২৩।",
            fontFamily = TextEditFontFamily.BENGALI_SERIF,
            isBold = true,
            isItalic = true,
            bgColorArgb = 0xFFFFF8EC.toInt(),
            alignment = TextEditAlignment.CENTER,
            isUnderline = true,
            isStrikethrough = false,
            letterSpacingEm = 0.04f,
            lineSpacingMult = 1.25f,
            offsetXNorm = 0.01f,
            offsetYNorm = -0.02f,
            widthExpandNorm = 0.08f,
            bgFeatherPad = 1.4f
        )
        val encoded = payload.encode()
        val decoded = TextEditPayload.decode(encoded)
        assertEquals(payload.editedText, decoded.editedText)
        assertEquals(TextEditFontFamily.BENGALI_SERIF, decoded.fontFamily)
        assertEquals(TextEditAlignment.CENTER, decoded.alignment)
        assertTrue(decoded.isUnderline)
        assertEquals(0.01f, decoded.offsetXNorm, 0.0001f)

        // Verify Eye Relaxation app & book theme entries resolve cleanly
        listOf(
            FolioThemeMode.EYE_RELAX_SAGE,
            FolioThemeMode.EYE_RELAX_AMBER,
            FolioThemeMode.EYE_RELAX_TWILIGHT
        ).forEach { mode ->
            val scheme = getColorSchemeForMode(mode)
            assertNotNull(scheme.background)
        }
        assertTrue(ReaderColorFilterMode.entries.contains(ReaderColorFilterMode.EYE_RELAX_AMBER))
        assertTrue(ReaderColorFilterMode.entries.contains(ReaderColorFilterMode.EYE_RELAX_MINT))
        assertTrue(ReaderColorFilterMode.entries.contains(ReaderColorFilterMode.EYE_RELAX_TWILIGHT))
    }

    @Test
    fun `verify pdf creation text search merge and password protection`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pdfEngine = PdfEngine(context)

        // 1. Convert structured document text to PDF (Note: Robolectric PdfDocument shadow outputs valid PDF stream)
        val createdPdf = DocumentConverters.convertDocumentTextToPdf(
            context = context,
            title = "Test Monograph",
            author = "Folio Architect",
            bodyText = "# I. Digital Bookbinding\n\nThis paragraph tests real PDF text creation inside Folio PDF.\n\n# II. Vector Annotations\n\nSecond section content.",
            fontStyle = DocumentConverters.DocFontStyle.CLASSIC_SERIF,
            fontSizePt = 12f,
            pageSizeOption = PdfPageSizeOption.A4,
            includePageNumbers = true
        )
        assertNotNull(createdPdf)
        assertTrue(createdPdf!!.exists())

        // 2. Verify full-text search on createdPdf and merge with notebook PDF
        val searchHits = pdfEngine.searchInPdf(createdPdf.absolutePath, "Bookbinding")
        assertTrue(searchHits.isNotEmpty())
        assertEquals(0, searchHits.first().pageIndex)

        val notebookFile = File(context.cacheDir, "test_notebook.pdf")
        SampleLibraryGenerator.createNotebookBasePdf(
            targetFile = notebookFile,
            title = "Test Notebook",
            pageCount = 3,
            paperStyle = NotebookPaperStyle.GRID_GRAPH,
            isLandscape = false
        )
        assertTrue(notebookFile.exists())

        val mergedFile = pdfEngine.mergePdfs(listOf(createdPdf, notebookFile), "Merged_Test")
        assertNotNull(mergedFile)
        assertTrue(mergedFile!!.exists())
        assertEquals(4, pdfEngine.getPageCount(mergedFile))

        // 3. Verify password protection & unlocking
        val protectedFile = pdfEngine.protectPdfWithPassword(
            sourceFile = mergedFile,
            userPassword = "secret123",
            overwriteOriginal = false
        )
        assertNotNull(protectedFile)
        assertTrue(pdfEngine.isPdfPasswordProtected(protectedFile!!))

        val unlockedFile = pdfEngine.unlockPdfToTempOrInPlace(
            file = protectedFile,
            password = "secret123",
            overwriteInPlace = false
        )
        assertNotNull(unlockedFile)
        assertTrue(!pdfEngine.isPdfPasswordProtected(unlockedFile!!))
    }

    @Test
    fun `verify persistent session cache default list view and transparent bg remover`() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        // 1. Default layout is List View and session cache persists exact state across restarts
        val cache = FolioSessionCache(context)
        val initialSettings = cache.readInitialSettings()
        assertFalse(initialSettings.isGridView)

        cache.saveSession(
            screen = AppScreen.READER_EDITOR,
            activeDocumentId = 42L,
            pageIndex = 7,
            dashboardSection = DashboardSection.ALL_PDFS,
            selectedFolder = "Exams",
            isFullScreenLocked = true,
            docToPdfTitle = "Draft Title",
            docToPdfBody = "Draft Body"
        )
        val restored = cache.readSessionSnapshot()
        assertEquals(AppScreen.READER_EDITOR, restored.screen)
        assertEquals(42L, restored.activeDocumentId)
        assertEquals(7, restored.pageIndex)
        assertTrue(restored.isFullScreenLocked)
        assertTrue(restored.hasPriorSession)

        // 2. Smart Paper BG Remover turns white paper transparent while keeping red stamp ink opaque & auto-trimming margins
        val src = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.WHITE)
        for (y in 25..55) {
            for (x in 35..85) {
                src.setPixel(x, y, Color.rgb(210, 24, 32))
            }
        }
        val processed = TransparentAssetProcessor.processTransparentAsset(
            source = src,
            config = AssetRefineConfig(
                bgMode = BgRemovalMode.SMART_PAPER,
                threshold = 0.50f,
                edgeSoftness = 0.22f,
                autoTrimMargins = true
            ),
            applyAutoTrim = false
        )
        // Corner paper pixel must be completely transparent
        assertEquals(0, Color.alpha(processed.getPixel(2, 2)))
        // Center red stamp ink pixel must stay strongly opaque
        assertTrue(Color.alpha(processed.getPixel(60, 40)) > 210)

        // Auto-trim must tightly crop outer transparent margin
        val trimmed = TransparentAssetProcessor.autoTrimTransparentBounds(processed)
        assertTrue(trimmed.width < src.width)
        assertTrue(trimmed.height < src.height)

        val savedPng = TransparentAssetProcessor.saveTransparentAssetPng(
            context = context,
            bitmap = trimmed,
            kind = AssetKind.STAMP,
            customName = "Official Seal"
        )
        assertTrue(savedPng.exists() && savedPng.length() > 0L)
        TransparentAssetProcessor.deleteCustomAssetFile(savedPng.absolutePath)
    }

    @Test
    fun `verify no demo pdfs are seeded and legacy demo pdfs are removed while user pdfs stay intact`(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.folioDao()

            // Fresh launch must not seed any demo PDFs into Home/Recent
            SampleLibraryGenerator.ensureSeeded(context, dao)
            assertEquals(0, dao.getDocumentCount())

            // Simulate previously seeded demo PDFs + one genuine user PDF
            val docsDir = File(context.filesDir, "documents").apply { mkdirs() }
            val demoNames = listOf(
                "Art_of_Bookbinding_and_Typography.pdf",
                "Architectural_Minimalism_Form_and_Light.pdf",
                "Field_Notes_and_Sketches.pdf"
            )
            demoNames.forEach { name ->
                val demoFile = File(docsDir, name).apply { writeText("%PDF-1.4 demo") }
                dao.insertDocument(
                    DocumentEntity(
                        title = name.removeSuffix(".pdf"),
                        filePath = demoFile.absolutePath,
                        category = DocumentCategory.PDF.name
                    )
                )
            }
            val userFile = File(docsDir, "My_Study_Notes_User.pdf").apply { writeText("%PDF-1.4 user") }
            val userDocId = dao.insertDocument(
                DocumentEntity(
                    title = "My Study Notes",
                    filePath = userFile.absolutePath,
                    category = DocumentCategory.PDF.name
                )
            )
            assertEquals(4, dao.getDocumentCount())

            SampleLibraryGenerator.removeSeededDemoDocuments(context, dao)

            assertEquals(1, dao.getDocumentCount())
            assertNotNull(dao.getDocumentById(userDocId))
            assertTrue(userFile.exists())
            demoNames.forEach { name ->
                val f = File(docsDir, name)
                assertFalse(f.exists())
                assertNull(dao.getDocumentByPath(f.absolutePath))
            }
            userFile.delete()
        } finally {
            db.close()
        }
    }
}
