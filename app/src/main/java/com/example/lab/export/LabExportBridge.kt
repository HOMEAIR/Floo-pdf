package com.example.lab.export

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.lab.models.LabExperimentReport
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Bridge connecting the Science & ICT Practical Lab simulation results
 * to Folio PDF's document library, PDF reports, and Study Notes.
 */
object LabExportBridge {

    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    /**
     * Generates a multi-section A4 Lab Report PDF containing title header,
     * summary, key telemetry cards, governing equations, vector XY graph, and telemetry table.
     */
    suspend fun generateLabReportPdf(
        context: Context,
        report: LabExperimentReport,
        targetDirectory: File? = null
    ): File? = withContext(Dispatchers.IO) {
        val docsDir = targetDirectory ?: File(context.filesDir, "documents").apply { mkdirs() }
        if (!docsDir.exists()) docsDir.mkdirs()

        val safeName = report.title
            .replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
            .trim()
            .take(44)
            .ifBlank { "Lab_Report" }
        val outFile = File(docsDir, "${safeName}_${System.currentTimeMillis() % 100000}.pdf")

        val nativeOk = try {
            val pdfDoc = PdfDocument()
            try {
                val page1Info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()
                val page1 = pdfDoc.startPage(page1Info)
                val yAfterPage1 = drawReportHeaderAndCharts(page1.canvas, report)
                pdfDoc.finishPage(page1)

                if (report.tableRows.isNotEmpty() && yAfterPage1 > PAGE_HEIGHT - 190f) {
                    val page2Info = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 2).create()
                    val page2 = pdfDoc.startPage(page2Info)
                    drawTelemetryTableOnCanvas(page2.canvas, report, MARGIN + 8f)
                    pdfDoc.finishPage(page2)
                }

                FileOutputStream(outFile).use { fos ->
                    pdfDoc.writeTo(fos)
                }
                outFile.exists() && outFile.length() > 64L
            } finally {
                runCatching { pdfDoc.close() }
            }
        } catch (_: Throwable) {
            false
        }

        if (nativeOk) {
            outFile
        } else {
            generatePdfBoxVectorReport(context, outFile, report)
        }
    }

    private fun generatePdfBoxVectorReport(
        context: Context,
        outFile: File,
        report: LabExperimentReport
    ): File? {
        return try {
            PDFBoxResourceLoader.init(context.applicationContext)
            PDDocument().use { doc ->
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                val pageW = PDRectangle.A4.width
                val pageH = PDRectangle.A4.height

                fun asciiSafe(s: String): String =
                    s.replace("•", "-")
                        .replace("→", "->")
                        .replace("⊕", "XOR")
                        .replace("¬", "!")
                        .replace("°", " deg")
                        .map { ch -> if (ch.code in 32..126) ch else ' ' }
                        .joinToString("")

                PDPageContentStream(doc, page).use { cs ->
                    // Banner
                    cs.setNonStrokingColor(15f / 255f, 23f / 255f, 42f / 255f)
                    cs.addRect(MARGIN, pageH - MARGIN - 72f, pageW - MARGIN * 2, 72f)
                    cs.fill()

                    cs.beginText()
                    cs.setNonStrokingColor(1f, 1f, 1f)
                    cs.setFont(PDType1Font.HELVETICA_BOLD, 14f)
                    cs.newLineAtOffset(MARGIN + 14f, pageH - MARGIN - 28f)
                    cs.showText(asciiSafe(report.title).take(58))
                    cs.endText()

                    cs.beginText()
                    cs.setNonStrokingColor(203f / 255f, 213f / 255f, 225f / 255f)
                    cs.setFont(PDType1Font.HELVETICA, 9.5f)
                    cs.newLineAtOffset(MARGIN + 14f, pageH - MARGIN - 50f)
                    cs.showText(asciiSafe("${report.discipline.displayName} | ${report.tier.displayName}"))
                    cs.endText()

                    var y = pageH - MARGIN - 96f

                    // Summary wrapped lines
                    cs.setNonStrokingColor(30f / 255f, 41f / 255f, 59f / 255f)
                    val words = asciiSafe(report.summaryParagraph).split(Regex("\\s+"))
                    val lineBuf = StringBuilder()
                    for (word in words) {
                        if (lineBuf.length + word.length + 1 > 86) {
                            cs.beginText()
                            cs.setFont(PDType1Font.HELVETICA, 10f)
                            cs.newLineAtOffset(MARGIN, y)
                            cs.showText(lineBuf.toString())
                            cs.endText()
                            y -= 14f
                            lineBuf.clear()
                        }
                        if (lineBuf.isNotEmpty()) lineBuf.append(' ')
                        lineBuf.append(word)
                    }
                    if (lineBuf.isNotEmpty()) {
                        cs.beginText()
                        cs.setFont(PDType1Font.HELVETICA, 10f)
                        cs.newLineAtOffset(MARGIN, y)
                        cs.showText(lineBuf.toString())
                        cs.endText()
                        y -= 20f
                    }

                    // Key Metrics
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA_BOLD, 10.5f)
                    cs.setNonStrokingColor(15f / 255f, 23f / 255f, 42f / 255f)
                    cs.newLineAtOffset(MARGIN, y)
                    cs.showText("KEY TELEMETRY")
                    cs.endText()
                    y -= 14f
                    report.keyMetrics.forEach { (k, v) ->
                        cs.beginText()
                        cs.setFont(PDType1Font.HELVETICA, 9.2f)
                        cs.setNonStrokingColor(51f / 255f, 65f / 255f, 85f / 255f)
                        cs.newLineAtOffset(MARGIN + 6f, y)
                        cs.showText(asciiSafe("- $k: $v").take(90))
                        cs.endText()
                        y -= 13f
                    }

                    y -= 8f
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA_BOLD, 10.5f)
                    cs.setNonStrokingColor(15f / 255f, 23f / 255f, 42f / 255f)
                    cs.newLineAtOffset(MARGIN, y)
                    cs.showText("GOVERNING EQUATIONS")
                    cs.endText()
                    y -= 14f
                    report.equationsUsed.forEach { eq ->
                        cs.beginText()
                        cs.setFont(PDType1Font.COURIER, 8.8f)
                        cs.setNonStrokingColor(51f / 255f, 65f / 255f, 85f / 255f)
                        cs.newLineAtOffset(MARGIN + 6f, y)
                        cs.showText(asciiSafe(eq).take(84))
                        cs.endText()
                        y -= 12f
                    }

                    // Vector XY Graph
                    if (report.graphSeriesA.size >= 2 && y > 220f) {
                        y -= 12f
                        val plotH = 120f
                        val plotLeft = MARGIN + 20f
                        val plotRight = pageW - MARGIN - 10f
                        val plotBottom = y - plotH
                        cs.setNonStrokingColor(15f / 255f, 23f / 255f, 42f / 255f)
                        cs.addRect(MARGIN, plotBottom, pageW - MARGIN * 2, plotH + 16f)
                        cs.fill()

                        val allPts = report.graphSeriesA + report.graphSeriesB
                        val xMin = allPts.minOf { it.first }
                        val xMax = allPts.maxOf { it.first }.let { if (it <= xMin) xMin + 1f else it }
                        val yMin = min(0f, allPts.minOf { it.second })
                        val yMax = allPts.maxOf { it.second }.let { if (it <= yMin) yMin + 1f else it }

                        cs.setStrokingColor(56f / 255f, 189f / 255f, 248f / 255f)
                        cs.setLineWidth(1.8f)
                        report.graphSeriesA.forEachIndexed { idx, (xv, yv) ->
                            val px = plotLeft + ((xv - xMin) / (xMax - xMin)) * (plotRight - plotLeft)
                            val py = (plotBottom + 14f) + ((yv - yMin) / (yMax - yMin)) * (plotH - 20f)
                            if (idx == 0) cs.moveTo(px, py) else cs.lineTo(px, py)
                        }
                        cs.stroke()
                        y = plotBottom - 18f
                    }

                    // Telemetry table
                    if (report.tableHeaders.isNotEmpty() && y > 90f) {
                        val colW = (pageW - MARGIN * 2) / max(1, report.tableHeaders.size)
                        cs.setNonStrokingColor(15f / 255f, 23f / 255f, 42f / 255f)
                        report.tableHeaders.forEachIndexed { idx, h ->
                            cs.beginText()
                            cs.setFont(PDType1Font.HELVETICA_BOLD, 8.5f)
                            cs.newLineAtOffset(MARGIN + idx * colW, y)
                            cs.showText(asciiSafe(h).take(14))
                            cs.endText()
                        }
                        y -= 13f
                        report.tableRows.forEach { row ->
                            if (y < MARGIN + 10f) return@forEach
                            row.columns.forEachIndexed { idx, cell ->
                                cs.beginText()
                                cs.setFont(PDType1Font.HELVETICA, 8.2f)
                                cs.setNonStrokingColor(51f / 255f, 65f / 255f, 85f / 255f)
                                cs.newLineAtOffset(MARGIN + idx * colW, y)
                                cs.showText(asciiSafe(cell).take(14))
                                cs.endText()
                            }
                            y -= 12f
                        }
                    }
                }
                doc.save(outFile)
            }
            if (outFile.exists() && outFile.length() > 64L) outFile else null
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Generates a report page and appends it seamlessly onto an existing Study Note / Notebook PDF.
     */
    suspend fun appendReportToExistingPdf(
        context: Context,
        targetNotePdf: File,
        report: LabExperimentReport
    ): Boolean = withContext(Dispatchers.IO) {
        if (!targetNotePdf.exists()) return@withContext false
        PDFBoxResourceLoader.init(context.applicationContext)
        val cacheDir = File(context.cacheDir, "lab_export_tmp").apply { mkdirs() }
        val reportTmp = generateLabReportPdf(context, report, targetDirectory = cacheDir) ?: return@withContext false
        val mergedTmp = File(cacheDir, "merged_${System.currentTimeMillis()}.pdf")
        try {
            val merger = PDFMergerUtility()
            merger.addSource(targetNotePdf)
            merger.addSource(reportTmp)
            merger.destinationFileName = mergedTmp.absolutePath
            merger.mergeDocuments(null)
            if (mergedTmp.exists() && mergedTmp.length() > 0L) {
                mergedTmp.copyTo(targetNotePdf, overwrite = true)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        } finally {
            reportTmp.delete()
            mergedTmp.delete()
        }
    }

    private fun drawReportHeaderAndCharts(canvas: Canvas, report: LabExperimentReport): Float {
        val accentInt = (report.discipline.accentHex or 0xFF000000L).toInt()
        val contentWidth = (PAGE_WIDTH - MARGIN * 2).toInt()

        // Background
        canvas.drawColor(Color.WHITE)

        // Header banner
        val bannerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 23, 42) }
        canvas.drawRoundRect(RectF(MARGIN, MARGIN, PAGE_WIDTH - MARGIN, MARGIN + 78f), 12f, 12f, bannerPaint)

        val accentBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentInt }
        canvas.drawRoundRect(RectF(MARGIN, MARGIN, MARGIN + 8f, MARGIN + 78f), 4f, 4f, accentBar)

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(report.title.take(54), MARGIN + 20f, MARGIN + 30f, titlePaint)

        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val subPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            textSize = 9.5f
        }
        canvas.drawText(
            "${report.discipline.displayName}  •  Tier: ${report.tier.displayName}  •  $stamp",
            MARGIN + 20f,
            MARGIN + 52f,
            subPaint
        )

        var y = MARGIN + 96f

        // Summary paragraph
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 10f
        }
        val summaryLayout = StaticLayout.Builder
            .obtain(report.summaryParagraph, 0, report.summaryParagraph.length, bodyPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.15f)
            .build()
        canvas.save()
        canvas.translate(MARGIN, y)
        summaryLayout.draw(canvas)
        canvas.restore()
        y += summaryLayout.height + 14f

        // Key metrics 2-column grid
        val metricBoxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 245, 249) }
        val metricLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(100, 116, 139)
            textSize = 8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metricValPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 9.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val colW = (contentWidth - 10f) / 2f
        val rowsCount = (report.keyMetrics.size + 1) / 2
        for (r in 0 until rowsCount) {
            for (c in 0..1) {
                val idx = r * 2 + c
                if (idx >= report.keyMetrics.size) break
                val (k, v) = report.keyMetrics[idx]
                val left = MARGIN + c * (colW + 10f)
                val top = y + r * 34f
                canvas.drawRoundRect(RectF(left, top, left + colW, top + 28f), 6f, 6f, metricBoxPaint)
                canvas.drawText(k.uppercase(Locale.US).take(26), left + 8f, top + 11f, metricLabelPaint)
                canvas.drawText(v.take(36), left + 8f, top + 23f, metricValPaint)
            }
        }
        y += rowsCount * 34f + 10f

        // Governing Equations Box
        val eqBoxHeight = 20f + report.equationsUsed.size * 13f
        val eqBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(248, 250, 252) }
        val eqBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentInt
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + eqBoxHeight), 8f, 8f, eqBg)
        canvas.drawRoundRect(RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + eqBoxHeight), 8f, 8f, eqBorder)
        val eqHeadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentInt
            textSize = 8.8f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val eqTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 8.4f
            typeface = Typeface.MONOSPACE
        }
        canvas.drawText("GOVERNING EQUATIONS", MARGIN + 10f, y + 14f, eqHeadPaint)
        report.equationsUsed.forEachIndexed { idx, eq ->
            canvas.drawText(eq.take(78), MARGIN + 10f, y + 27f + idx * 13f, eqTextPaint)
        }
        y += eqBoxHeight + 14f

        // Vector Telemetry Graph
        if (report.graphSeriesA.size >= 2) {
            val graphH = 148f
            drawLabGraphOnCanvas(canvas, report, RectF(MARGIN, y, PAGE_WIDTH - MARGIN, y + graphH), accentInt)
            y += graphH + 14f
        }

        // Draw table inline if enough vertical room remains
        if (report.tableRows.isNotEmpty() && y + 170f <= PAGE_HEIGHT - MARGIN) {
            y = drawTelemetryTableOnCanvas(canvas, report, y)
        }

        return y
    }

    private fun drawLabGraphOnCanvas(
        canvas: Canvas,
        report: LabExperimentReport,
        rect: RectF,
        accentInt: Int
    ) {
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(15, 23, 42) }
        canvas.drawRoundRect(rect, 10f, 10f, bg)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(report.graphTitle, rect.left + 12f, rect.top + 16f, titlePaint)

        val plot = RectF(rect.left + 38f, rect.top + 26f, rect.right - 16f, rect.bottom - 24f)
        val axisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(71, 85, 105)
            strokeWidth = 1f
        }
        canvas.drawLine(plot.left, plot.bottom, plot.right, plot.bottom, axisPaint)
        canvas.drawLine(plot.left, plot.top, plot.left, plot.bottom, axisPaint)

        val allPoints = report.graphSeriesA + report.graphSeriesB
        val xMin = allPoints.minOfOrNull { it.first } ?: 0f
        val xMax = (allPoints.maxOfOrNull { it.first } ?: 1f).let { if (it <= xMin) xMin + 1f else it }
        val yMin = min(0f, allPoints.minOfOrNull { it.second } ?: 0f)
        val yMax = (allPoints.maxOfOrNull { it.second } ?: 1f).let { if (it <= yMin) yMin + 1f else it }

        fun plotSeries(series: List<Pair<Float, Float>>, lineColor: Int) {
            if (series.size < 2) return
            val path = Path()
            series.forEachIndexed { idx, (xv, yv) ->
                val px = plot.left + ((xv - xMin) / (xMax - xMin)) * plot.width()
                val py = plot.bottom - ((yv - yMin) / (yMax - yMin)) * plot.height()
                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = lineColor
                style = Paint.Style.STROKE
                strokeWidth = 2.2f
            }
            canvas.drawPath(path, linePaint)
        }

        plotSeries(report.graphSeriesA, accentInt)
        if (report.graphSeriesB.size >= 2) {
            plotSeries(report.graphSeriesB, Color.rgb(245, 158, 11))
        }

        val legendPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(203, 213, 225)
            textSize = 7.8f
        }
        val legend = if (report.graphSeriesB.isNotEmpty()) {
            "${report.graphSeriesALabel} (Primary)  |  ${report.graphSeriesBLabel} (Amber)   •   X: ${report.graphXLabel}"
        } else {
            "${report.graphSeriesALabel}   •   X: ${report.graphXLabel}"
        }
        canvas.drawText(legend, plot.left, rect.bottom - 7f, legendPaint)
        canvas.drawText(String.format(Locale.US, "%.1f", yMax), rect.left + 6f, plot.top + 8f, legendPaint)
        canvas.drawText(String.format(Locale.US, "%.1f", yMin), rect.left + 6f, plot.bottom, legendPaint)
    }

    private fun drawTelemetryTableOnCanvas(
        canvas: Canvas,
        report: LabExperimentReport,
        startY: Float
    ): Float {
        var y = startY
        val colCount = max(1, report.tableHeaders.size)
        val colWidth = (PAGE_WIDTH - MARGIN * 2) / colCount

        val headerBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240) }
        val headerText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 8.3f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val cellText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(51, 65, 85)
            textSize = 8f
        }
        val divider = Paint().apply {
            color = Color.rgb(203, 213, 225)
            strokeWidth = 0.7f
        }

        canvas.drawRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 18f, headerBg)
        report.tableHeaders.forEachIndexed { idx, h ->
            canvas.drawText(h.take(14), MARGIN + idx * colWidth + 4f, y + 12f, headerText)
        }
        y += 20f

        report.tableRows.forEach { row ->
            if (y > PAGE_HEIGHT - MARGIN - 16f) return@forEach
            row.columns.forEachIndexed { idx, cell ->
                canvas.drawText(cell.take(15), MARGIN + idx * colWidth + 4f, y + 11f, cellText)
            }
            y += 15f
            canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, divider)
        }
        return y
    }
}
