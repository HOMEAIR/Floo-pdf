package com.example.pdf.engine

import android.content.Context
import com.example.core.database.AnnotationEntity
import com.example.core.database.AnnotationToolType
import com.example.core.database.BookmarkEntity
import com.example.core.database.DocumentCategory
import com.example.core.database.DocumentEntity
import com.example.core.database.FolioDao
import com.example.core.database.NotebookPaperStyle
import com.example.core.database.NormalizedPoint
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDDocumentInformation
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageFitWidthDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

object SampleLibraryGenerator {

    suspend fun ensureSeeded(context: Context, dao: FolioDao) = withContext(Dispatchers.IO) {
        PDFBoxResourceLoader.init(context.applicationContext)
        if (dao.getDocumentCount() > 0) return@withContext

        val docsDir = File(context.filesDir, "documents").apply { mkdirs() }

        // 1. "The Art of Bookbinding & Typography" (8-page editorial monograph)
        val book1File = File(docsDir, "Art_of_Bookbinding_and_Typography.pdf")
        createEditorialBookPdf(
            targetFile = book1File,
            title = "The Art of Bookbinding & Typography",
            author = "Atelier Folio Press",
            accentRgb = floatArrayOf(0.917f, 0.345f, 0.047f), // #EA580C
            chapters = listOf(
                ChapterSpec(
                    "I. The Anatomy of a Physical Book",
                    listOf(
                        "A finely bound volume is more than a vessel for words; it is an instrument of tactile contemplation. When the reader lifts a cover of full-grain Morocco leather or linen buckram, the weight, grain, and warmth immediately prepare the mind for deep focus.",
                        "At the center lies the spine—the structural axis around which signatures of folded cream paper are sewn with waxed linen thread. As a page turns, light travels across the natural curvature of the paper cylinder, casting a soft gradient shadow into the gutter.",
                        "Key Elements of Classical Binding:",
                        "1. The Signatures: Gatherings of four to eight folded sheets sewn together.",
                        "2. The Kettle Stitch: The locking knot that binds each signature at head and tail.",
                        "3. The Fore-Edge & Deckle: The trimmed or naturally feathery margin opposite the spine.",
                        "4. The Endpapers: Marbled or heavy laid sheets anchoring the text block to the boards."
                    )
                ),
                ChapterSpec(
                    "II. Proportions & The Golden Canon",
                    listOf(
                        "Centuries before digital layouts, Renaissance typographers such as Aldus Manutius and Jan Tschichold codified the harmonious division of the page. Using a 2:3 page ratio and nine-part diagonal grid, margins breathe naturally around the text block.",
                        "Notice how the inner margin near the central spine is half the width of the outer fore-edge margin, while the bottom foot margin is generous enough for the reader's thumbs to rest without obscuring a single line of type.",
                        "Golden Ratio Page Geometry:",
                        "- Inner Gutter Margin: 1 unit of proportional measure",
                        "- Top Head Margin: 1.5 units of proportional measure",
                        "- Outer Fore-Edge Margin: 2 units of proportional measure",
                        "- Bottom Foot Margin: 3 units of proportional measure"
                    )
                ),
                ChapterSpec(
                    "III. Serif Typography & Ink Contrast",
                    listOf(
                        "High-contrast transitional and modern serifs—inspired by Giambattista Bodoni and Claude Garamond—guide the human eye effortlessly along horizontal baselines. Paired with warm ivory or vanilla paper rather than harsh blue-white light, ocular fatigue vanishes.",
                        "When annotating a manuscript in the margins, a pressure-sensitive fountain pen or soft graphite pencil leaves a personal dialogue between reader and author that endures across readings."
                    )
                ),
                ChapterSpec(
                    "IV. Physics of the Turning Leaf",
                    listOf(
                        "When a page is lifted from its bottom-right corner, paper obeys the mathematics of developable surfaces. Because paper resists stretching, it bends along a single straight generator line—the fold axis—forming a conical or cylindrical arc.",
                        "Try dragging any corner of this book in Folio PDF's Physical Book Mode: observe the live perpendicular bisector fold, the translucent backside reflection of the paper, and the dynamic cast shadow falling onto the underlying leaf."
                    )
                )
            )
        )

        val doc1Id = dao.insertDocument(
            DocumentEntity(
                title = "The Art of Bookbinding & Typography",
                filePath = book1File.absolutePath,
                folderName = "Design & Typography",
                pageCount = 8,
                currentPage = 0,
                lastOpenedAt = System.currentTimeMillis(),
                createdAt = System.currentTimeMillis() - 86400_000L * 4,
                fileSizeBytes = book1File.length(),
                isStarred = true,
                category = DocumentCategory.PDF.name,
                coverColorHex = 0xFFEA580C
            )
        )

        // Add bookmarks and sample highlight on doc1
        dao.insertBookmark(
            BookmarkEntity(
                documentId = doc1Id,
                pageIndex = 1,
                title = "Chapter I: The Anatomy of a Physical Book",
                noteSnippet = "Signatures, kettle stitch, and spine curvature"
            )
        )
        dao.insertBookmark(
            BookmarkEntity(
                documentId = doc1Id,
                pageIndex = 3,
                title = "Chapter II: The Golden Canon of Page Construction",
                noteSnippet = "Tschichold's 2:3 ratio and margin proportions"
            )
        )
        dao.insertAnnotation(
            AnnotationEntity(
                documentId = doc1Id,
                pageIndex = 1,
                toolType = AnnotationToolType.HIGHLIGHTER.name,
                colorArgb = 0xFFFACC15.toInt(),
                strokeWidth = 18f,
                opacity = 0.42f,
                pointsEncoded = NormalizedPoint.encodeList(
                    listOf(
                        NormalizedPoint(0.14f, 0.34f, 1f),
                        NormalizedPoint(0.84f, 0.34f, 1f)
                    )
                ),
                textContent = "Tactile contemplation & spine curvature"
            )
        )

        // 2. "Architectural Minimalism: Form & Light" (6-page monograph)
        val book2File = File(docsDir, "Architectural_Minimalism_Form_and_Light.pdf")
        createEditorialBookPdf(
            targetFile = book2File,
            title = "Architectural Minimalism: Form & Light",
            author = "K.V. Lindqvist Studio",
            accentRgb = floatArrayOf(0.15f, 0.14f, 0.13f),
            chapters = listOf(
                ChapterSpec(
                    "I. Material Honesty in Modern Spaces",
                    listOf(
                        "True minimalism is never the absence of character; it is the elimination of distraction so that light, shadow, and raw material speak clearly. Travertine stone, brushed brass, warm cedar, and unbleached linen age with quiet dignity.",
                        "In architectural drawings, every line weight carries semantic meaning: heavy section cuts anchor the structure, while delicate projection lines trace the path of afternoon sunlight through clerestory windows."
                    )
                ),
                ChapterSpec(
                    "II. Spatial Rhythm & Negative Space",
                    listOf(
                        "Just as silence gives structure to music, unencumbered floor area and calm wall planes give purpose to an interior. A single cantilevered reading table beside a tall casement window invites hours of uninterrupted study.",
                        "Principles of Spatial Clarity:",
                        "- Align circulation paths with natural daylight axes.",
                        "- Conceal secondary mechanical utilities behind flush timber joinery.",
                        "- Maintain a cohesive warm palette anchored by natural terracotta and stone."
                    )
                ),
                ChapterSpec(
                    "III. Acoustic & Visual Serenity",
                    listOf(
                        "Soft surfaces absorb high-frequency glare—both optical and acoustic. By pairing matte lime plaster walls with natural wool textiles and warm paper lighting, the workspace becomes a sanctuary for creative synthesis."
                    )
                )
            )
        )

        dao.insertDocument(
            DocumentEntity(
                title = "Architectural Minimalism: Form & Light",
                filePath = book2File.absolutePath,
                folderName = "Architecture",
                pageCount = 6,
                currentPage = 2,
                lastOpenedAt = System.currentTimeMillis() - 3600_000L * 3,
                createdAt = System.currentTimeMillis() - 86400_000L * 2,
                fileSizeBytes = book2File.length(),
                isStarred = true,
                category = DocumentCategory.PDF.name,
                coverColorHex = 0xFF27221D
            )
        )

        // 3. "Field Notes & Botanical Sketches" (4-page Interactive Digital Notebook)
        val book3File = File(docsDir, "Field_Notes_and_Sketches.pdf")
        createNotebookBasePdf(
            targetFile = book3File,
            title = "Field Notes & Botanical Sketches",
            pageCount = 4,
            paperStyle = NotebookPaperStyle.DOTTED_MATRIX,
            isLandscape = false
        )

        val notebookId = dao.insertDocument(
            DocumentEntity(
                title = "Field Notes & Botanical Sketches",
                filePath = book3File.absolutePath,
                folderName = "Notebooks",
                pageCount = 4,
                currentPage = 0,
                lastOpenedAt = System.currentTimeMillis() - 7200_000L,
                createdAt = System.currentTimeMillis() - 86400_000L,
                fileSizeBytes = book3File.length(),
                isStarred = false,
                category = DocumentCategory.NOTEBOOK.name,
                paperStyle = NotebookPaperStyle.DOTTED_MATRIX.name,
                coverColorHex = 0xFFD95D1E
            )
        )

        // Seed a handwritten sketch & note on the notebook's first page
        dao.insertAnnotation(
            AnnotationEntity(
                documentId = notebookId,
                pageIndex = 0,
                toolType = AnnotationToolType.TEXT.name,
                colorArgb = 0xFF1C1917.toInt(),
                strokeWidth = 18f,
                opacity = 1f,
                pointsEncoded = NormalizedPoint(0.12f, 0.14f, 1f).encode(),
                textContent = "Folio Field Journal — Study Notes & Sketches"
            )
        )
        dao.insertAnnotation(
            AnnotationEntity(
                documentId = notebookId,
                pageIndex = 0,
                toolType = AnnotationToolType.PEN.name,
                colorArgb = 0xFFEA580C.toInt(),
                strokeWidth = 4.5f,
                opacity = 1f,
                pointsEncoded = NormalizedPoint.encodeList(
                    listOf(
                        NormalizedPoint(0.12f, 0.19f, 0.8f),
                        NormalizedPoint(0.32f, 0.188f, 1.0f),
                        NormalizedPoint(0.55f, 0.192f, 0.9f),
                        NormalizedPoint(0.75f, 0.19f, 0.7f)
                    )
                )
            )
        )
    }

    private data class ChapterSpec(
        val heading: String,
        val paragraphs: List<String>
    )

    private fun createEditorialBookPdf(
        targetFile: File,
        title: String,
        author: String,
        accentRgb: FloatArray,
        chapters: List<ChapterSpec>
    ) {
        val doc = PDDocument()
        try {
            val info = PDDocumentInformation().apply {
                this.title = title
                this.author = author
                this.creator = "Folio PDF Studio"
                this.creationDate = Calendar.getInstance()
            }
            doc.documentInformation = info

            val outline = PDDocumentOutline()
            doc.documentCatalog.documentOutline = outline

            // Page 1: Cover Page
            val coverPage = PDPage(PDRectangle.A4)
            doc.addPage(coverPage)
            PDPageContentStream(doc, coverPage).use { cs ->
                val w = PDRectangle.A4.width
                val h = PDRectangle.A4.height

                // Warm Cream Paper fill
                cs.setNonStrokingColor(0.99f, 0.98f, 0.96f)
                cs.addRect(0f, 0f, w, h)
                cs.fill()

                // Left bookbinding spine band
                cs.setNonStrokingColor(accentRgb[0], accentRgb[1], accentRgb[2])
                cs.addRect(0f, 0f, 44f, h)
                cs.fill()

                // Editorial frame border
                cs.setStrokingColor(accentRgb[0], accentRgb[1], accentRgb[2])
                cs.setLineWidth(1.5f)
                cs.addRect(76f, 64f, w - 124f, h - 128f)
                cs.stroke()

                // Minimalist architectural emblem
                cs.setNonStrokingColor(accentRgb[0], accentRgb[1], accentRgb[2])
                cs.addRect(108f, h - 160f, 48f, 4f)
                cs.fill()

                // Title lines
                cs.beginText()
                cs.setFont(PDType1Font.TIMES_BOLD, 26f)
                cs.setNonStrokingColor(0.11f, 0.10f, 0.09f)
                cs.newLineAtOffset(108f, h - 220f)
                val titleWords = title.split(" ")
                val line1 = titleWords.take((titleWords.size + 1) / 2).joinToString(" ")
                val line2 = titleWords.drop((titleWords.size + 1) / 2).joinToString(" ")
                cs.showText(line1)
                if (line2.isNotBlank()) {
                    cs.newLineAtOffset(0f, -34f)
                    cs.showText(line2)
                }
                cs.endText()

                // Author & Edition
                cs.beginText()
                cs.setFont(PDType1Font.HELVETICA_BOLD, 11f)
                cs.setNonStrokingColor(accentRgb[0], accentRgb[1], accentRgb[2])
                cs.newLineAtOffset(108f, h - 300f)
                cs.showText(author.uppercase())
                cs.endText()

                // Geometric Cover Illustration (Golden Ratio Spiral Rectangles)
                cs.setStrokingColor(0.22f, 0.20f, 0.18f)
                cs.setLineWidth(1.1f)
                val boxX = 110f
                val boxY = 160f
                val boxW = 340f
                val boxH = 220f
                cs.addRect(boxX, boxY, boxW, boxH)
                cs.addRect(boxX, boxY, boxH, boxH)
                cs.addRect(boxX + boxH, boxY + (boxH - 120f), 120f, 120f)
                cs.stroke()

                cs.setNonStrokingColor(accentRgb[0], accentRgb[1], accentRgb[2])
                cs.addRect(boxX + boxH + 24f, boxY + 24f, 72f, 48f)
                cs.fill()

                cs.beginText()
                cs.setFont(PDType1Font.TIMES_ITALIC, 11f)
                cs.setNonStrokingColor(0.45f, 0.42f, 0.39f)
                cs.newLineAtOffset(108f, 106f)
                cs.showText("Folio Collector's Edition  •  Interactive Physical Book & Annotation Ready")
                cs.endText()
            }

            // Subsequent Chapter Pages (2 pages per chapter)
            var pageNumber = 2
            chapters.forEachIndexed { idx, chapter ->
                // Left/First page of chapter: Text & Typography
                val textPage = PDPage(PDRectangle.A4)
                doc.addPage(textPage)

                val outlineItem = PDOutlineItem().apply {
                    this.title = chapter.heading
                    val dest = PDPageFitWidthDestination().apply { page = textPage }
                    this.destination = dest
                }
                outline.addLast(outlineItem)

                PDPageContentStream(doc, textPage).use { cs ->
                    drawEditorialPageContent(
                        cs = cs,
                        bookTitle = title,
                        chapterHeading = chapter.heading,
                        paragraphs = chapter.paragraphs,
                        pageNum = pageNumber,
                        accentRgb = accentRgb,
                        includeDiagram = false,
                        chapterIndex = idx
                    )
                }
                pageNumber++

                // Second page of chapter: Illustrated Plate & Study Notes
                val platePage = PDPage(PDRectangle.A4)
                doc.addPage(platePage)
                PDPageContentStream(doc, platePage).use { cs ->
                    drawEditorialPageContent(
                        cs = cs,
                        bookTitle = title,
                        chapterHeading = "${chapter.heading} — Architectural Plate ${idx + 1}",
                        paragraphs = listOf(
                            "Figure ${idx + 1}.1: Proportional harmonic diagram illustrating structural balance, line contrast, and spatial margins across the open spread.",
                            "Reader's Margin Note Area: Use the Pencil, Fountain Pen, or Highlighter tools in Folio PDF to sketch directly beside the diagram below, add sticky notes, or bookmark this plate for reference."
                        ),
                        pageNum = pageNumber,
                        accentRgb = accentRgb,
                        includeDiagram = true,
                        chapterIndex = idx
                    )
                }
                pageNumber++
            }

            // Final Colophon Page
            val colophonPage = PDPage(PDRectangle.A4)
            doc.addPage(colophonPage)
            PDPageContentStream(doc, colophonPage).use { cs ->
                drawEditorialPageContent(
                    cs = cs,
                    bookTitle = title,
                    chapterHeading = "Colophon & Typographic Notes",
                    paragraphs = listOf(
                        "This volume was typeset and bound digitally within Folio PDF Studio. All pages support real-time 3D cylindrical page curling, full-text search, text-to-speech narration, and pressure-sensitive vector annotation.",
                        "When annotations are flattened or exported, every stroke is preserved directly in standard PDF coordinates."
                    ),
                    pageNum = pageNumber,
                    accentRgb = accentRgb,
                    includeDiagram = false,
                    chapterIndex = chapters.size
                )
            }

            doc.save(targetFile)
        } finally {
            doc.close()
        }
    }

    private fun drawEditorialPageContent(
        cs: PDPageContentStream,
        bookTitle: String,
        chapterHeading: String,
        paragraphs: List<String>,
        pageNum: Int,
        accentRgb: FloatArray,
        includeDiagram: Boolean,
        chapterIndex: Int
    ) {
        val w = PDRectangle.A4.width
        val h = PDRectangle.A4.height

        // Warm Ivory Paper Background
        cs.setNonStrokingColor(0.992f, 0.985f, 0.968f)
        cs.addRect(0f, 0f, w, h)
        cs.fill()

        // Running Header
        cs.beginText()
        cs.setFont(PDType1Font.HELVETICA, 9f)
        cs.setNonStrokingColor(0.52f, 0.49f, 0.46f)
        cs.newLineAtOffset(64f, h - 46f)
        cs.showText(bookTitle.uppercase())
        cs.endText()

        // Thin Hairline Divider
        cs.setStrokingColor(0.86f, 0.83f, 0.78f)
        cs.setLineWidth(0.75f)
        cs.moveTo(64f, h - 56f)
        cs.lineTo(w - 64f, h - 56f)
        cs.stroke()

        // Accent Chapter Bar
        cs.setNonStrokingColor(accentRgb[0], accentRgb[1], accentRgb[2])
        cs.addRect(64f, h - 98f, 36f, 3f)
        cs.fill()

        // Chapter Heading
        cs.beginText()
        cs.setFont(PDType1Font.TIMES_BOLD, 19f)
        cs.setNonStrokingColor(0.11f, 0.10f, 0.09f)
        cs.newLineAtOffset(64f, h - 124f)
        cs.showText(chapterHeading)
        cs.endText()

        // Body Paragraphs with word wrapping
        var cursorY = h - 166f
        val maxLineChars = 72

        for (para in paragraphs) {
            val lines = wrapText(para, maxLineChars)
            for (line in lines) {
                if (cursorY < 120f) break
                cs.beginText()
                cs.setFont(PDType1Font.TIMES_ROMAN, 12.5f)
                cs.setNonStrokingColor(0.16f, 0.15f, 0.14f)
                cs.newLineAtOffset(64f, cursorY)
                cs.showText(line)
                cs.endText()
                cursorY -= 19f
            }
            cursorY -= 14f
        }

        if (includeDiagram) {
            val diagTop = (cursorY - 16f).coerceAtMost(430f)
            val diagBottom = 130f
            val diagH = (diagTop - diagBottom).coerceAtLeast(140f)
            val diagW = w - 128f

            // Diagram frame
            cs.setNonStrokingColor(0.97f, 0.95f, 0.92f)
            cs.addRect(64f, diagBottom, diagW, diagH)
            cs.fill()

            cs.setStrokingColor(0.75f, 0.70f, 0.64f)
            cs.setLineWidth(1f)
            cs.addRect(64f, diagBottom, diagW, diagH)
            cs.stroke()

            // Architectural grid lines & geometric plates inside diagram
            cs.setStrokingColor(accentRgb[0], accentRgb[1], accentRgb[2])
            cs.setLineWidth(1.4f)
            val pad = 28f
            cs.addRect(64f + pad, diagBottom + pad, (diagW - pad * 2) * 0.45f, diagH - pad * 2)
            cs.addRect(
                64f + pad + (diagW - pad * 2) * 0.52f,
                diagBottom + pad,
                (diagW - pad * 2) * 0.48f,
                (diagH - pad * 2) * 0.62f
            )
            cs.stroke()

            // Diagonal construction lines
            cs.setStrokingColor(0.45f, 0.42f, 0.39f)
            cs.setLineWidth(0.7f)
            cs.moveTo(64f + pad, diagBottom + pad)
            cs.lineTo(64f + diagW - pad, diagBottom + diagH - pad)
            cs.moveTo(64f + pad, diagBottom + diagH - pad)
            cs.lineTo(64f + pad + (diagW - pad * 2) * 0.45f, diagBottom + pad)
            cs.stroke()

            cs.beginText()
            cs.setFont(PDType1Font.COURIER, 9.5f)
            cs.setNonStrokingColor(0.35f, 0.32f, 0.29f)
            cs.newLineAtOffset(80f, diagBottom + 12f)
            cs.showText("PLATE 0${chapterIndex + 1}  //  SCALE 1:50  //  PROPORTIONAL HARMONIC GRID")
            cs.endText()
        }

        // Running Footer & Page Number
        cs.setStrokingColor(0.86f, 0.83f, 0.78f)
        cs.setLineWidth(0.75f)
        cs.moveTo(64f, 62f)
        cs.lineTo(w - 64f, 62f)
        cs.stroke()

        cs.beginText()
        cs.setFont(PDType1Font.COURIER_BOLD, 10f)
        cs.setNonStrokingColor(0.32f, 0.30f, 0.28f)
        cs.newLineAtOffset(w / 2f - 18f, 42f)
        cs.showText("— $pageNum —")
        cs.endText()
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

    private fun wrapText(text: String, maxChars: Int): List<String> {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            if (current.length + word.length + 1 > maxChars && current.isNotEmpty()) {
                lines.add(current.toString())
                current = StringBuilder(word)
            } else {
                if (current.isNotEmpty()) current.append(" ")
                current.append(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }
}
