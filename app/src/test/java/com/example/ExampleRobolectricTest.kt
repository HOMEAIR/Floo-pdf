package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.converter.DocumentConverters
import com.example.converter.PdfPageSizeOption
import com.example.core.database.NotebookPaperStyle
import com.example.core.database.NormalizedPoint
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
    fun `verify pdf creation text search merge and password protection`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val pdfEngine = PdfEngine(context)

        // 1. Convert structured document text to PDF
        val createdPdf = DocumentConverters.convertDocumentTextToPdf(
            context = context,
            title = "Test Monograph",
            author = "Folio Architect",
            bodyText = "# I. Digital Bookbinding\n\nThis paragraph tests real PDF text extraction and search indexing inside Folio PDF.\n\n# II. Vector Annotations\n\nSecond section content.",
            fontStyle = DocumentConverters.DocFontStyle.SERIF,
            fontSizePt = 12f,
            pageSizeOption = PdfPageSizeOption.A4,
            includePageNumbers = true
        )
        assertNotNull(createdPdf)
        assertTrue(createdPdf!!.exists())

        // 2. Verify full-text search and page extraction
        val searchHits = pdfEngine.searchInPdf(createdPdf.absolutePath, "Bookbinding")
        assertTrue(searchHits.isNotEmpty())
        assertEquals(0, searchHits.first().pageIndex)

        // 3. Create a notebook PDF and merge the two PDFs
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

        // 4. Verify password protection & unlocking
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
