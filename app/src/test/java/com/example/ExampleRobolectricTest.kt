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
}
