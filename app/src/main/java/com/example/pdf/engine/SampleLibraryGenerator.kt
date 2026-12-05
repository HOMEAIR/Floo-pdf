package com.example.pdf.engine

import android.content.Context
import com.example.core.database.FolioDao
import com.example.core.database.NotebookPaperStyle
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

object SampleLibraryGenerator {

    private val LEGACY_DEMO_FILENAMES = listOf(
        "Art_of_Bookbinding_and_Typography.pdf",
        "Architectural_Minimalism_Form_and_Light.pdf",
        "Field_Notes_and_Sketches.pdf"
    )

    suspend fun ensureSeeded(context: Context, dao: FolioDao) {
        removeSeededDemoDocuments(context, dao)
    }

    suspend fun removeSeededDemoDocuments(context: Context, dao: FolioDao) = withContext(Dispatchers.IO) {
        PDFBoxResourceLoader.init(context.applicationContext)
        val docsDir = File(context.filesDir, "documents")
        for (filename in LEGACY_DEMO_FILENAMES) {
            val file = File(docsDir, filename)
            val candidatePaths = buildSet {
                add(file.absolutePath)
                runCatching { file.canonicalPath }.getOrNull()?.let { add(it) }
            }
            for (path in candidatePaths) {
                val doc = dao.getDocumentByPath(path)
                if (doc != null) {
                    dao.deleteAllAnnotationsForDocument(doc.id)
                    dao.deleteAllBookmarksForDocument(doc.id)
                    dao.deleteHistoryForDocument(doc.id)
                    dao.deleteDocumentById(doc.id)
                }
            }
            if (file.exists()) {
                runCatching { file.delete() }
            }
        }
    }

    fun createNotebookBasePdf(
        targetFile: File,
        title: String,
        pageCount: Int,
        paperStyle: NotebookPaperStyle,
        isLandscape: Boolean,
        pageSize: PDRectangle = PDRectangle.A4
    ) {
        val doc = PDDocument()
        try {
            doc.documentInformation = PDDocumentInformation().apply {
                this.title = title
                this.creator = "Folio Digital Notebook"
                this.creationDate = Calendar.getInstance()
            }
            val rect = if (isLandscape) {
                PDRectangle(pageSize.height, pageSize.width)
            } else {
                pageSize
            }
            for (i in 0 until pageCount.coerceAtLeast(1)) {
                val page = PDPage(rect)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { cs ->
                    drawPaperTemplateOnStream(cs, rect.width, rect.height, paperStyle, i + 1)
                }
            }
            doc.save(targetFile)
        } finally {
            doc.close()
        }
    }

    fun drawPaperTemplateOnStream(
        cs: PDPageContentStream,
        w: Float,
        h: Float,
        paperStyle: NotebookPaperStyle,
        pageNumber: Int
    ) {
        // Paper background fill
        when (paperStyle) {
            NotebookPaperStyle.BLANK_WHITE, NotebookPaperStyle.GRID_GRAPH -> {
                cs.setNonStrokingColor(1f, 1f, 1f)
            }
            NotebookPaperStyle.CREAM_PAPER, NotebookPaperStyle.LINED_RULED, NotebookPaperStyle.DOTTED_MATRIX -> {
                cs.setNonStrokingColor(0.992f, 0.976f, 0.941f)
            }
        }
        cs.addRect(0f, 0f, w, h)
        cs.fill()

        when (paperStyle) {
            NotebookPaperStyle.BLANK_WHITE, NotebookPaperStyle.CREAM_PAPER -> {
                // Subtle corner watermark page number
            }
            NotebookPaperStyle.LINED_RULED -> {
                cs.setStrokingColor(0.84f, 0.81f, 0.76f)
                cs.setLineWidth(0.75f)
                var y = h - 72f
                while (y > 54f) {
                    cs.moveTo(42f, y)
                    cs.lineTo(w - 42f, y)
                    y -= 26f
                }
                cs.stroke()

                // Left vertical red/orange margin line
                cs.setStrokingColor(0.91f, 0.45f, 0.25f)
                cs.setLineWidth(0.9f)
                cs.moveTo(76f, 54f)
                cs.lineTo(76f, h - 54f)
                cs.stroke()
            }
            NotebookPaperStyle.GRID_GRAPH -> {
                cs.setStrokingColor(0.88f, 0.90f, 0.93f)
                cs.setLineWidth(0.6f)
                val step = 22f
                var x = 40f
                while (x <= w - 40f) {
                    cs.moveTo(x, 48f)
                    cs.lineTo(x, h - 48f)
                    x += step
                }
                var y = 48f
                while (y <= h - 48f) {
                    cs.moveTo(40f, y)
                    cs.lineTo(w - 40f, y)
                    y += step
                }
                cs.stroke()
            }
            NotebookPaperStyle.DOTTED_MATRIX -> {
                cs.setNonStrokingColor(0.76f, 0.71f, 0.64f)
                val step = 22f
                var x = 44f
                while (x <= w - 44f) {
                    var y = 52f
                    while (y <= h - 52f) {
                        cs.addRect(x - 0.9f, y - 0.9f, 1.8f, 1.8f)
                        y += step
                    }
                    x += step
                }
                cs.fill()
            }
        }

        // Subtle footer page index
        cs.beginText()
        cs.setFont(PDType1Font.COURIER, 9f)
        cs.setNonStrokingColor(0.58f, 0.54f, 0.49f)
        cs.newLineAtOffset(w - 64f, 26f)
        cs.showText("P.$pageNumber")
        cs.endText()
    }
}
