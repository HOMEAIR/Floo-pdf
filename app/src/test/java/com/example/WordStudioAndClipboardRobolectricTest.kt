package com.example

import android.content.Context
import android.graphics.Color
import android.graphics.RectF
import androidx.test.core.app.ApplicationProvider
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.NormalizedPoint
import com.example.core.database.TextEditPayload
import com.example.editor.FolioClipboardItem
import com.example.editor.FolioClipboardTransform
import com.example.editor.TransparentAssetProcessor
import com.example.pdf.engine.PdfEngine
import com.example.pdf.engine.SampleLibraryGenerator
import com.example.word.WordDocEngine
import com.example.word.WordDocTemplates
import com.example.word.WordDocumentData
import com.example.word.WordFontOption
import com.example.word.WordListType
import com.example.word.WordMarginPreset
import com.example.word.WordPageSize
import com.example.word.WordPaperTheme
import com.example.word.WordParagraph
import com.example.word.WordParagraphStyle
import com.example.word.WordSpanTransform
import com.example.word.WordTemplateKind
import com.example.word.WordTextAlign
import com.example.word.WordTextSpan
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WordStudioAndClipboardRobolectricTest {

    @Test
    fun `clipboard transform normalizes and translates strokes and image snippets across pages`() {
        val stroke = AnnotationEntity(
            id = 42L,
            documentId = 1L,
            pageIndex = 0,
            toolType = AnnotationToolType.PEN.name,
            colorArgb = Color.BLUE,
            strokeWidth = 4f,
            opacity = 1f,
            pointsEncoded = NormalizedPoint.encodeList(
                listOf(NormalizedPoint(0.10f, 0.20f), NormalizedPoint(0.30f, 0.40f))
            )
        )

        val (normalized, widthNorm, heightNorm) = FolioClipboardTransform.normalizeAnnotationsForClipboard(
            annotations = listOf(stroke),
            fallbackBoundsNorm = RectF(0.1f, 0.2f, 0.3f, 0.4f)
        )
        assertEquals(1, normalized.size)
        assertEquals(0.20f, widthNorm, 0.02f)
        assertEquals(0.20f, heightNorm, 0.02f)

        val clip = FolioClipboardItem.AnnotationsClip(
            id = "clip_1",
            label = "1 item",
            annotations = normalized,
            widthNorm = widthNorm,
            heightNorm = heightNorm
        )
        val pasted = FolioClipboardTransform.buildPastedAnnotations(
            clip = clip,
            targetDocId = 99L,
            targetPageIndex = 4,
            targetCenterNorm = NormalizedPoint(0.65f, 0.70f)
        )
        assertEquals(1, pasted.size)
        assertEquals(99L, pasted[0].documentId)
        assertEquals(4, pasted[0].pageIndex)
        val pts = pasted[0].getPoints()
        assertEquals(0.55f, pts[0].x, 0.03f)
        assertEquals(0.60f, pts[0].y, 0.03f)

        val imgClip = FolioClipboardItem.ImageSnippetClip(
            id = "clip_img",
            label = "Area Capture",
            imagePath = "/tmp/sample_crop.png",
            widthNorm = 0.4f,
            heightNorm = 0.2f,
            aspectRatio = 2.0f
        )
        val pastedImg = FolioClipboardTransform.buildPastedImageAnnotation(
            clip = imgClip,
            targetDocId = 7L,
            targetPageIndex = 2,
            targetCenterNorm = NormalizedPoint(0.5f, 0.5f)
        )
        assertEquals(AnnotationToolType.STAMP.name, pastedImg.toolType)
        assertTrue(TransparentAssetProcessor.isImageEncoded(pastedImg.textContent))
        assertEquals(2, pastedImg.getPoints().size)

        val pastedBnText = FolioClipboardTransform.buildPastedTextAnnotation(
            text = "বাংলা নোট পেস্ট",
            targetDocId = 7L,
            targetPageIndex = 2,
            targetCenterNorm = NormalizedPoint(0.4f, 0.4f)
        )
        assertEquals("বাংলা নোট পেস্ট", TextEditPayload.extractPlainText(pastedBnText.textContent))
    }

    @Test
    fun `word spans apply formatting to range and preserve across text edits`() {
        val text = "Hello Folio Word Studio"
        val styled = WordSpanTransform.applyFormatToRange(
            currentSpans = emptyList(),
            textLength = text.length,
            selStart = 6,
            selEnd = 11,
            transform = {
                it.copy(
                    isBold = true,
                    colorArgb = 0xFF2563EB.toInt(),
                    fontFamily = WordFontOption.LORA
                )
            }
        )
        assertEquals(1, styled.size)
        assertEquals(6, styled[0].start)
        assertEquals(11, styled[0].end)
        assertTrue(styled[0].isBold)

        val step1Text = "Hi Folio Word Studio"
        val step1Adjusted = WordSpanTransform.spansAfterTextEdit(
            oldText = text,
            newText = step1Text,
            oldSpans = styled,
            activeTypingSpan = null
        )
        assertEquals(1, step1Adjusted.size)
        assertEquals("Folio", step1Text.substring(step1Adjusted[0].start, step1Adjusted[0].end))

        val editedText = "Hi Folio Word Studio!"
        val adjusted = WordSpanTransform.spansAfterTextEdit(
            oldText = step1Text,
            newText = editedText,
            oldSpans = step1Adjusted,
            activeTypingSpan = null
        )
        assertEquals(1, adjusted.size)
        assertEquals("Folio", editedText.substring(adjusted[0].start, adjusted[0].end))
        assertTrue(adjusted[0].isBold)
        assertEquals(WordFontOption.LORA, adjusted[0].fontFamily)

        val typedText = "Hi Folio New Word Studio!"
        val afterTyped = WordSpanTransform.spansAfterTextEdit(
            oldText = editedText,
            newText = typedText,
            oldSpans = adjusted,
            activeTypingSpan = WordTextSpan(0, 0, isItalic = true, highlightArgb = 0xFFFEF08A.toInt())
        )
        assertTrue(afterTyped.any { it.isItalic && typedText.substring(it.start, it.end).contains("New") })
    }

    @Test
    fun `word engine json and ooxml docx roundtrip and vector pdf export work end to end`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val original = WordDocumentData(
            title = "Folio Executive Brief & বাংলা পত্র",
            pageSize = WordPageSize.A4,
            paperTheme = WordPaperTheme.WARM_CREAM,
            marginPreset = WordMarginPreset.NORMAL,
            defaultFont = WordFontOption.LORA,
            showPageNumbers = true,
            paragraphs = listOf(
                WordParagraph(
                    text = "Executive Strategy Brief",
                    style = WordParagraphStyle.TITLE,
                    alignment = WordTextAlign.CENTER
                ),
                WordParagraph(
                    text = "Key highlights with bold accent and বাংলা ইউনিকোড.",
                    spans = listOf(
                        WordTextSpan(
                            start = 20,
                            end = 24,
                            isBold = true,
                            isUnderline = true,
                            colorArgb = 0xFFDC2626.toInt(),
                            highlightArgb = 0xFFFEF08A.toInt(),
                            fontSizeSp = 15f
                        )
                    )
                ),
                WordParagraph(
                    text = "Checklist item verified",
                    listType = WordListType.CHECKBOX,
                    checked = true
                ),
                WordParagraph(
                    tableRows = listOf(
                        listOf("Region", "Status", "Target"),
                        listOf("Dhaka", "Active", "100%")
                    )
                )
            )
        )

        // 1. JSON (.foliodoc) round-trip
        val jsonFile = File(context.cacheDir, "test_word_doc.foliodoc")
        assertTrue(WordDocEngine.saveWordDocJson(jsonFile, original))
        val loadedJson = WordDocEngine.loadWordDocJson(jsonFile)
        assertNotNull(loadedJson)
        assertEquals(original.title, loadedJson!!.title)
        assertEquals(WordPaperTheme.WARM_CREAM, loadedJson.paperTheme)
        assertEquals(original.paragraphs.size, loadedJson.paragraphs.size)
        assertEquals(2, loadedJson.paragraphs[3].tableRows?.size)

        // 2. Real OOXML (.docx) ZIP export & XML re-import round-trip
        val baos = ByteArrayOutputStream()
        WordDocEngine.exportToDocxStream(original, baos)
        val docxBytes = baos.toByteArray()
        assertTrue(docxBytes.size > 500)

        val reimported = WordDocEngine.parseDocxBytes(context, docxBytes, "Reimported Docx")
        assertNotNull(reimported)
        assertEquals("Executive Strategy Brief", reimported!!.paragraphs[0].text)
        assertEquals(WordParagraphStyle.TITLE, reimported.paragraphs[0].style)
        assertEquals(WordTextAlign.CENTER, reimported.paragraphs[0].alignment)
        assertTrue(reimported.paragraphs[1].text.contains("বাংলা ইউনিকোড"))
        assertTrue(reimported.paragraphs[1].spans.any { it.isBold && it.isUnderline })
        val importedTable = reimported.paragraphs.firstOrNull { it.tableRows != null }?.tableRows
        assertNotNull(importedTable)
        assertEquals("Dhaka", importedTable!![1][0])

        // 3. Multi-page PDF export from Word Studio doc + PdfEngine crop snapshot test
        val outPdf = File(context.cacheDir, "test_word_export.pdf")
        val pdfFile = WordDocEngine.exportToPdfFile(context, WordDocTemplates.create(WordTemplateKind.REPORT), outPdf)
        assertNotNull(pdfFile)
        assertTrue(pdfFile!!.exists() && pdfFile.length() > 1000L)

        val pdfEngine = PdfEngine(context)
        assertTrue(pdfEngine.getPageCount(pdfFile) >= 1)

        val samplePdf = File(context.cacheDir, "test_notebook_region.pdf")
        SampleLibraryGenerator.createNotebookBasePdf(
            targetFile = samplePdf,
            title = "Region Snapshot",
            pageCount = 1,
            paperStyle = com.example.core.database.NotebookPaperStyle.LINED_RULED,
            isLandscape = false
        )
        val snap = pdfEngine.captureNormalizedRegionSnapshot(
            filePath = samplePdf.absolutePath,
            pageIndex = 0,
            leftNorm = 0.1f,
            topNorm = 0.1f,
            rightNorm = 0.6f,
            bottomNorm = 0.5f,
            pageAnnotations = emptyList()
        )
        assertNotNull(snap)
        assertTrue(snap!!.exists() && snap.length() > 100L)
    }
}
