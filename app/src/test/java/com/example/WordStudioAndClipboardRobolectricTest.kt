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
import kotlinx.coroutines.flow.firstOrNull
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

    @Test
    fun `pasted text uses horizontal 2-point box and image snapshot preserves aspect ratio without cropping`() {
        val longText = "Newton's second law states F = ma across inertial frames — নিউটনের দ্বিতীয় সূত্র।"
        val pastedText = FolioClipboardTransform.buildPastedTextAnnotation(
            text = longText,
            targetDocId = 12L,
            targetPageIndex = 1,
            targetCenterNorm = NormalizedPoint(0.85f, 0.88f)
        )
        val textPts = pastedText.getPoints()
        assertEquals(2, textPts.size)
        val textWidth = textPts[1].x - textPts[0].x
        val textHeight = textPts[1].y - textPts[0].y
        assertTrue("Expected wide horizontal text box, got width=$textWidth", textWidth >= 0.48f)
        assertTrue("Expected valid text box height, got height=$textHeight", textHeight in 0.04f..0.45f)
        assertTrue("Clamped inside right page edge", textPts[1].x <= 0.99f)
        assertEquals(longText, TextEditPayload.extractPlainText(pastedText.textContent))

        // Snapshot taken at 2:1 pixel aspect on a portrait page, pasted onto a landscape page near corner
        val imgClip = FolioClipboardItem.ImageSnippetClip(
            id = "snap_aspect",
            label = "Snap (P.1)",
            imagePath = "/tmp/snap_aspect.png",
            widthNorm = 0.45f,
            heightNorm = 0.32f,
            aspectRatio = 2.0f,
            pageAspectRatio = 0.707f
        )
        val targetAspect = 1.414f
        val pastedImg = FolioClipboardTransform.buildPastedImageAnnotation(
            clip = imgClip,
            targetDocId = 12L,
            targetPageIndex = 2,
            targetCenterNorm = NormalizedPoint(0.96f, 0.96f),
            clampToPage = true,
            targetPageAspectRatio = targetAspect
        )
        val imgPts = pastedImg.getPoints()
        assertEquals(2, imgPts.size)
        assertTrue(imgPts[0].x >= 0.005f && imgPts[1].x <= 0.995f)
        assertTrue(imgPts[0].y >= 0.005f && imgPts[1].y <= 0.995f)
        val normW = imgPts[1].x - imgPts[0].x
        val normH = imgPts[1].y - imgPts[0].y
        val renderedPixelAspect = (normW * targetAspect) / normH
        assertEquals(2.0f, renderedPixelAspect, 0.12f)
    }

    @Test
    fun `double spread snapshot captures across spine and clearSystemClipboard wipes Android clipboard`() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val pdfEngine = PdfEngine(app)

        val twoPagePdf = File(app.cacheDir, "test_spread_snapshot.pdf")
        SampleLibraryGenerator.createNotebookBasePdf(
            targetFile = twoPagePdf,
            title = "Spread Snapshot Test",
            pageCount = 2,
            paperStyle = com.example.core.database.NotebookPaperStyle.GRID_GRAPH,
            isLandscape = false
        )
        assertTrue(pdfEngine.getPageAspectRatio(twoPagePdf.absolutePath, 0) in 0.5f..1.5f)

        val spreadSnap = pdfEngine.captureDoubleSpreadRegionSnapshot(
            filePath = twoPagePdf.absolutePath,
            leftPageIndex = 0,
            rightPageIndex = 1,
            spreadLeftNorm = 0.25f,
            spreadTopNorm = 0.20f,
            spreadRightNorm = 0.75f,
            spreadBottomNorm = 0.55f,
            leftAnnotations = emptyList(),
            rightAnnotations = emptyList()
        )
        assertNotNull(spreadSnap)
        assertTrue(spreadSnap!!.exists() && spreadSnap.length() > 100L)

        // Verify system clipboard clearing via FolioViewModel
        val cm = app.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        cm.setPrimaryClip(android.content.ClipData.newPlainText("Unwanted", "Sensitive unwanted clip"))
        assertTrue(cm.hasPrimaryClip())

        val vm = com.example.viewmodel.FolioViewModel(app)
        vm.clearSystemClipboard(app, alsoClearAppClips = true)

        val remainingText = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString().orEmpty()
        assertFalse(cm.hasPrimaryClip() && remainingText.isNotBlank())
        assertTrue(vm.clipboardHistory.value.isEmpty())
        assertEquals(null, vm.activeClipboardItem.value)

        // Verify split pane controls with real documents in Room DB
        val dao = com.example.core.database.AppDatabase.getInstance(app).folioDao()
        val secondPdf = File(app.cacheDir, "test_split_second.pdf")
        SampleLibraryGenerator.createNotebookBasePdf(
            targetFile = secondPdf,
            title = "Second Split PDF",
            pageCount = 2,
            paperStyle = com.example.core.database.NotebookPaperStyle.BLANK_WHITE,
            isLandscape = false
        )
        val doc1Id = dao.insertDocument(
            com.example.core.database.DocumentEntity(
                title = "Doc One",
                filePath = twoPagePdf.absolutePath,
                pageCount = 2
            )
        )
        val doc2Id = dao.insertDocument(
            com.example.core.database.DocumentEntity(
                title = "Doc Two",
                filePath = secondPdf.absolutePath,
                pageCount = 2
            )
        )
        vm.openDocument(doc1Id)
        val doc1Deadline = System.currentTimeMillis() + 5000L
        while (vm.activeDocumentId.value != doc1Id && System.currentTimeMillis() < doc1Deadline) {
            kotlinx.coroutines.delay(40L)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        vm.openSecondaryDocumentForSplit(doc2Id)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val deadline = System.currentTimeMillis() + 5000L
        while (!vm.isSplitPdfMode.value && System.currentTimeMillis() < deadline) {
            kotlinx.coroutines.delay(40L)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }

        assertTrue(vm.isSplitPdfMode.value)
        assertEquals(com.example.viewmodel.SplitPdfPane.SECONDARY, vm.activeSplitPane.value)
        vm.swapSplitPanes()
        assertEquals(doc2Id, vm.activeDocumentId.value)
        assertEquals(doc1Id, vm.secondaryDocumentId.value)
        vm.closeSplitPdfMode()
        assertFalse(vm.isSplitPdfMode.value)
        assertEquals(com.example.viewmodel.SplitPdfPane.PRIMARY, vm.activeSplitPane.value)

        // Verify Recent History stores and observes 500+ records without truncating at 100
        val baseTs = System.currentTimeMillis()
        for (i in 1..520) {
            dao.insertHistory(
                com.example.core.database.HistoryEntity(
                    documentId = doc1Id,
                    documentTitle = "Recent Session #$i",
                    pageIndex = 0,
                    totalPages = 2,
                    actionLabel = "Opened",
                    timestamp = baseTs + i
                )
            )
        }
        val observedHistory = dao.observeHistory().firstOrNull() ?: emptyList()
        assertTrue("Expected >= 520 recent records, got ${observedHistory.size}", observedHistory.size >= 520)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    @Test
    fun `pencil grades dedicated pen tools sticky note wire binding stamp shapes and Note tab work properly`() {
        // 1. Pencil grades scale darkness & width monotonically from 2H to 12B
        val h2 = com.example.core.database.PencilGrade.H2
        val b6 = com.example.core.database.PencilGrade.B6
        val b8 = com.example.core.database.PencilGrade.B8
        val b12 = com.example.core.database.PencilGrade.B12
        assertTrue(b12.alphaMult > b8.alphaMult && b8.alphaMult > b6.alphaMult && b6.alphaMult > h2.alphaMult)
        assertTrue(b12.widthMult > h2.widthMult)
        assertTrue(b12.grainDensity > h2.grainDensity)

        // 2. Dedicated Pen family tools
        val penTools = listOf(
            AnnotationToolType.PINPOINT_PEN,
            AnnotationToolType.BALLPOINT_PEN,
            AnnotationToolType.GEL_PEN,
            AnnotationToolType.ROLLERBALL_PEN,
            AnnotationToolType.PEN,
            AnnotationToolType.FOUNTAIN_PEN,
            AnnotationToolType.BRUSH_PEN
        )
        assertTrue(penTools.all { it.isPenFamilyTool && it.isFreehandInkTool })
        assertFalse(AnnotationToolType.STICKY_NOTE.isFreehandInkTool)

        // 3. Compact StickyNotePayload & wire gate binding round-trip
        val tinyBox = com.example.core.database.StickyNotePayload(text = "hhiiii").computeBoxSizeNorm(1.0f)
        assertTrue("Compact short sticky note should stay small, got w=${tinyBox.first}, h=${tinyBox.second}", tinyBox.first <= 0.16f && tinyBox.second <= 0.12f)

        val wiredSticky = com.example.core.database.StickyNotePayload(
            text = "Key Formula",
            bgColorArgb = 0xFF0F172A.toInt(),
            textColorArgb = 0xFFFFFFFF.toInt(),
            shape = com.example.core.database.StickyNoteShape.CALLOUT,
            hasConnector = true,
            anchorXNorm = 0.24f,
            anchorYNorm = 0.58f,
            boundLinePreview = "E = 4pi^2 p n^2"
        )
        val encodedSticky = wiredSticky.encode()
        val decodedSticky = com.example.core.database.StickyNotePayload.decode(encodedSticky)
        assertEquals("Key Formula", decodedSticky.text)
        assertEquals(0xFF0F172A.toInt(), decodedSticky.bgColorArgb)
        assertEquals(0xFFFFFFFF.toInt(), decodedSticky.textColorArgb)
        assertEquals(com.example.core.database.StickyNoteShape.CALLOUT, decodedSticky.shape)
        assertTrue(decodedSticky.hasConnector)
        assertEquals(0.24f, decodedSticky.anchorXNorm, 0.001f)
        assertEquals(0.58f, decodedSticky.anchorYNorm, 0.001f)
        assertEquals("E = 4pi^2 p n^2", decodedSticky.boundLinePreview)

        // 4. StampPayload frameShape round-trip
        val stamp = com.example.core.database.StampPayload(
            label = "REVIEWED",
            subLabel = "04 Dec 2026",
            frameShape = com.example.core.database.StampFrameShape.PILL
        )
        val decodedStamp = com.example.core.database.StampPayload.decode(stamp.encode())
        assertEquals("REVIEWED", decodedStamp.label)
        assertEquals("04 Dec 2026", decodedStamp.subLabel)
        assertEquals(com.example.core.database.StampFrameShape.PILL, decodedStamp.frameShape)

        // 5. Bottom navigation uses Note tab in place of Word tab
        val sections = com.example.viewmodel.DashboardSection.entries
        assertTrue(sections.any { it == com.example.viewmodel.DashboardSection.NOTES && it.title == "Note" })
    }

    @Test
    fun `rich docx executive banner kpi cards proportional table and json pdf export preserve design fidelity`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val richDoc = WordDocumentData(
            title = "HomAir Executive Report",
            paragraphs = listOf(
                WordParagraph(
                    text = "1. EXECUTIVE OVERVIEW & ECOSYSTEM ARCHITECTURE",
                    style = WordParagraphStyle.H1,
                    bgColorArgb = 0xFF0F172A.toInt(),
                    borderLeftColorArgb = 0xFFEA580C.toInt(),
                    spans = listOf(
                        WordTextSpan(0, 44, isBold = true, colorArgb = 0xFFFFFFFF.toInt(), fontSizeSp = 13f)
                    )
                ),
                WordParagraph(isHorizontalRule = true, borderColorArgb = 0xFFCBD5E1.toInt()),
                WordParagraph(
                    richTableRows = listOf(
                        listOf(
                            com.example.word.WordTableCell(
                                text = "4 PLATFORMS\nMobile, TV, Web",
                                spans = listOf(
                                    WordTextSpan(0, 11, isBold = true, colorArgb = 0xFFFFFFFF.toInt(), fontSizeSp = 12f),
                                    WordTextSpan(12, 27, colorArgb = 0xFFFFFFFF.toInt(), fontSizeSp = 9f)
                                ),
                                bgColorArgb = 0xFFEA580C.toInt(),
                                alignment = WordTextAlign.CENTER,
                                isHeader = true
                            ),
                            com.example.word.WordTableCell(
                                text = "LOW-RAM READY\nExoPlayer Engine",
                                spans = listOf(
                                    WordTextSpan(0, 13, isBold = true, colorArgb = 0xFFFFFFFF.toInt(), fontSizeSp = 12f),
                                    WordTextSpan(14, 30, colorArgb = 0xFFCBD5E1.toInt(), fontSizeSp = 9f)
                                ),
                                bgColorArgb = 0xFF0F172A.toInt(),
                                alignment = WordTextAlign.CENTER,
                                isHeader = true
                            ),
                            com.example.word.WordTableCell(
                                text = "100% COMPLIANT\nPlay Policy Safe",
                                spans = listOf(
                                    WordTextSpan(0, 14, isBold = true, colorArgb = 0xFF0F172A.toInt(), fontSizeSp = 12f)
                                ),
                                bgColorArgb = 0xFFF1F5F9.toInt(),
                                alignment = WordTextAlign.CENTER,
                                isHeader = true
                            )
                        )
                    ),
                    tableColumnWeights = listOf(1f, 1f, 1f),
                    tableBorderColorArgb = 0
                ),
                WordParagraph(
                    richTableRows = listOf(
                        listOf(
                            com.example.word.WordTableCell("Product Line", bgColorArgb = 0xFFEA580C.toInt(), isHeader = true),
                            com.example.word.WordTableCell("Core Experience & Differentiation", bgColorArgb = 0xFFEA580C.toInt(), isHeader = true)
                        ),
                        listOf(
                            com.example.word.WordTableCell("HomAir Mobile"),
                            com.example.word.WordTableCell("Dynamic seasonal themes & adaptive low-RAM playback.")
                        )
                    ),
                    tableColumnWeights = listOf(1f, 2.8f)
                )
            )
        )

        // JSON round-trip preserves rich banners, KPI cards & proportional weights
        val jsonFile = File(context.cacheDir, "rich_report_roundtrip.foliodoc")
        assertTrue(WordDocEngine.saveWordDocJson(jsonFile, richDoc))
        val jsonLoaded = WordDocEngine.loadWordDocJson(jsonFile)!!
        assertEquals(0xFF0F172A.toInt(), jsonLoaded.paragraphs[0].bgColorArgb)
        assertEquals(0xFFEA580C.toInt(), jsonLoaded.paragraphs[0].borderLeftColorArgb)
        assertEquals(0, jsonLoaded.paragraphs[2].tableBorderColorArgb)
        assertEquals(0xFFEA580C.toInt(), jsonLoaded.paragraphs[2].richTableRows!![0][0].bgColorArgb)
        assertEquals(WordTextAlign.CENTER, jsonLoaded.paragraphs[2].richTableRows!![0][0].alignment)
        assertEquals(2.8f, jsonLoaded.paragraphs[3].tableColumnWeights!![1], 0.05f)

        // DOCX export & re-import preserves banners, KPI cell colors, center alignments, and proportional tblGrid
        val baos = ByteArrayOutputStream()
        WordDocEngine.exportToDocxStream(richDoc, baos)
        val reimported = WordDocEngine.parseDocxBytes(context, baos.toByteArray(), "HomAir Report")!!
        val banner = reimported.paragraphs.first { it.text.contains("EXECUTIVE OVERVIEW") }
        assertEquals(0xFF0F172A.toInt(), banner.bgColorArgb)
        assertEquals(0xFFEA580C.toInt(), banner.borderLeftColorArgb)

        val kpiPara = reimported.paragraphs.first { (it.richTableRows?.firstOrNull()?.size ?: 0) == 3 }
        assertEquals(0xFFEA580C.toInt(), kpiPara.richTableRows!![0][0].bgColorArgb)
        assertEquals(0xFF0F172A.toInt(), kpiPara.richTableRows!![0][1].bgColorArgb)
        assertEquals(0xFFF1F5F9.toInt(), kpiPara.richTableRows!![0][2].bgColorArgb)
        assertEquals(WordTextAlign.CENTER, kpiPara.richTableRows!![0][0].alignment)
        assertTrue(kpiPara.richTableRows!![0][0].text.contains("Mobile, TV, Web"))

        val matrixPara = reimported.paragraphs.last { it.richTableRows != null }
        val w = matrixPara.tableColumnWeights!!
        assertTrue("Second column should be much wider than first: $w", w[1] > w[0] * 2.0f)

        // Vector PDF export renders rich doc without failing
        val outPdf = File(context.cacheDir, "rich_homair_report.pdf")
        val exported = WordDocEngine.exportToPdfFile(context, reimported, outPdf)
        assertNotNull(exported)
        assertTrue(exported!!.exists() && exported.length() > 1000L)
        jsonFile.delete()
        outPdf.delete()
        Unit
    }
}


