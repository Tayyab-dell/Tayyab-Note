package com.example.engine

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.CellAlign
import com.example.data.CellCoord
import com.example.data.CellEntity
import com.example.data.NotebookEntity
import com.example.data.SheetEntity
import com.example.data.SheetType
import com.example.data.parseColumnWidths
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class PdfOrientation {
    AUTO,
    PORTRAIT,
    LANDSCAPE,
}

data class PdfExportOptions(
    val orientation: PdfOrientation = PdfOrientation.AUTO,
    val includeGridlinesAndTints: Boolean = true,
    val includeHeaderFooter: Boolean = true,
)

data class SheetExportPayload(
    val sheet: SheetEntity,
    val cells: List<CellEntity>,
)

object PdfExporter {
    // A4 in PostScript points (1/72 inch)
    private const val A4_SHORT = 595
    private const val A4_LONG = 842
    private const val MARGIN = 32f
    private const val HEADER_HEIGHT = 46f
    private const val FOOTER_HEIGHT = 24f

    private val pdfTintColors = intArrayOf(
        Color.TRANSPARENT,
        Color.parseColor("#DCF2E7"),
        Color.parseColor("#FCF0CF"),
        Color.parseColor("#FBE1DB"),
        Color.parseColor("#DCEBF9"),
        Color.parseColor("#E9E2F8"),
    )

    private val emeraldColor = Color.parseColor("#106E49")
    private val headerBgColor = Color.parseColor("#EFECE4")
    private val gridBorderColor = Color.parseColor("#CFCAC0")
    private val inkColor = Color.parseColor("#1C2320")
    private val mutedInkColor = Color.parseColor("#5B6661")
    private val accentRuleColor = Color.parseColor("#C84B31")

    fun safeFileName(base: String, extension: String): String {
        val cleaned = base.trim()
            .replace(Regex("[^A-Za-z0-9_\\- ]+"), "")
            .replace(Regex("\\s+"), "_")
            .take(40)
            .ifEmpty { "SheetNote" }
        return "$cleaned.$extension"
    }

    fun buildPdfToFile(
        context: Context,
        title: String,
        subtitle: String,
        payloads: List<SheetExportPayload>,
        options: PdfExportOptions,
    ): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, safeFileName(title, "pdf"))
        FileOutputStream(file).use { out ->
            writePdfToStream(title, subtitle, payloads, options, out)
        }
        return file
    }

    fun writePdfToUri(
        context: Context,
        uri: Uri,
        title: String,
        subtitle: String,
        payloads: List<SheetExportPayload>,
        options: PdfExportOptions,
    ) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            writePdfToStream(title, subtitle, payloads, options, out)
        } ?: error("Unable to open destination file")
    }

    fun writeCsvToUri(
        context: Context,
        uri: Uri,
        payload: SheetExportPayload,
    ) {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            val csv = buildCsvString(payload.sheet, payload.cells)
            out.write(csv.toByteArray(Charsets.UTF_8))
        } ?: error("Unable to open CSV destination")
    }

    fun buildCsvString(sheet: SheetEntity, cells: List<CellEntity>): String {
        val rawMap = cells.associate { CellCoord(it.rowIndex, it.colIndex) to it.rawValue }
        val evaluated = FormulaEngine.evaluateAll(rawMap)
        val maxRow = (cells.maxOfOrNull { it.rowIndex } ?: 0).coerceAtLeast(0)
        val maxCol = (cells.maxOfOrNull { it.colIndex } ?: 0).coerceAtLeast(0)
        val sb = StringBuilder()
        for (r in 0..maxRow) {
            val rowValues = (0..maxCol).map { c ->
                val coord = CellCoord(r, c)
                val v = evaluated[coord]?.toDisplayString() ?: ""
                if (v.contains(",") || v.contains("\"") || v.contains("\n")) {
                    "\"${v.replace("\"", "\"\"")}\""
                } else v
            }
            sb.append(rowValues.joinToString(",")).append("\n")
        }
        return sb.toString()
    }

    fun sharePdf(context: Context, file: File, subject: String): Boolean {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share PDF")
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun printPdf(context: Context, file: File, jobName: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes?,
                cancellationSignal: CancellationSignal?,
                callback: LayoutResultCallback?,
                extras: android.os.Bundle?,
            ) {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder(file.name)
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback?.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>?,
                destination: ParcelFileDescriptor?,
                cancellationSignal: CancellationSignal?,
                callback: WriteResultCallback?,
            ) {
                if (destination == null) {
                    callback?.onWriteFailed("Missing output descriptor")
                    return
                }
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output ->
                            input.copyTo(output)
                        }
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) {
                    callback?.onWriteFailed(e.message)
                }
            }
        }
        printManager.print(jobName, adapter, null)
    }

    fun writePdfToStream(
        title: String,
        subtitle: String,
        payloads: List<SheetExportPayload>,
        options: PdfExportOptions,
        outputStream: OutputStream,
    ) {
        val pdf = PdfDocument()
        val dateText = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date())
        var pageNumber = 0

        try {
            if (payloads.isEmpty()) {
                pageNumber++
                val pageInfo = PdfDocument.PageInfo.Builder(A4_SHORT, A4_LONG, pageNumber).create()
                val page = pdf.startPage(pageInfo)
                drawHeaderFooter(page.canvas, A4_SHORT, A4_LONG, title, subtitle, dateText, pageNumber, options)
                val emptyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = mutedInkColor
                    textSize = 12f
                }
                page.canvas.drawText("This notebook has no content yet.", MARGIN, MARGIN + 80f, emptyPaint)
                pdf.finishPage(page)
            } else {
                for (payload in payloads) {
                    if (payload.sheet.type == SheetType.NOTE) {
                        pageNumber = renderNotePages(
                            pdf = pdf,
                            notebookTitle = title,
                            sheet = payload.sheet,
                            dateText = dateText,
                            startPageNumber = pageNumber,
                            options = options,
                        )
                    } else {
                        pageNumber = renderSheetPages(
                            pdf = pdf,
                            notebookTitle = title,
                            sheet = payload.sheet,
                            cells = payload.cells,
                            dateText = dateText,
                            startPageNumber = pageNumber,
                            options = options,
                        )
                    }
                }
            }
            pdf.writeTo(outputStream)
        } finally {
            pdf.close()
        }
    }

    private fun renderSheetPages(
        pdf: PdfDocument,
        notebookTitle: String,
        sheet: SheetEntity,
        cells: List<CellEntity>,
        dateText: String,
        startPageNumber: Int,
        options: PdfExportOptions,
    ): Int {
        val rawMap = cells.associate { CellCoord(it.rowIndex, it.colIndex) to it.rawValue }
        val cellMap = cells.associateBy { CellCoord(it.rowIndex, it.colIndex) }
        val evaluated = FormulaEngine.evaluateAll(rawMap)

        val usedRows = (cells.filter { it.rawValue.isNotBlank() || it.bgTint != 0 }
            .maxOfOrNull { it.rowIndex } ?: 0).coerceAtLeast(0)
        val usedCols = (cells.filter { it.rawValue.isNotBlank() || it.bgTint != 0 }
            .maxOfOrNull { it.colIndex } ?: 3).coerceAtLeast(3)

        val totalRows = (usedRows + 1).coerceAtLeast(1)
        val totalCols = (usedCols + 1).coerceAtLeast(1)

        val isLandscape = when (options.orientation) {
            PdfOrientation.LANDSCAPE -> true
            PdfOrientation.PORTRAIT -> false
            PdfOrientation.AUTO -> totalCols > 5
        }
        val pageWidth = if (isLandscape) A4_LONG else A4_SHORT
        val pageHeight = if (isLandscape) A4_SHORT else A4_LONG

        val headerSpace = if (options.includeHeaderFooter) HEADER_HEIGHT else 0f
        val footerSpace = if (options.includeHeaderFooter) FOOTER_HEIGHT else 0f
        val usableWidth = pageWidth - MARGIN * 2f
        val usableHeight = pageHeight - MARGIN * 2f - headerSpace - footerSpace

        val rowNumColWidth = 28f
        val savedWidths = parseColumnWidths(sheet.columnWidthsRaw)
        val rawColWidths = (0 until totalCols).map { c -> savedWidths[c] ?: 96f }
        val colHeaderHeight = 22f
        val rowHeight = 22f

        // Group columns into horizontal page chunks or shrink neatly if slightly wider
        val totalRawWidth = rawColWidths.sum()
        val dataAreaWidth = usableWidth - rowNumColWidth
        val colChunks: List<Pair<List<Int>, List<Float>>> = if (totalRawWidth <= dataAreaWidth * 1.45f) {
            val scale = minOf(1.15f, dataAreaWidth / totalRawWidth)
            listOf((0 until totalCols).toList() to rawColWidths.map { it * scale })
        } else {
            val chunks = mutableListOf<Pair<List<Int>, List<Float>>>()
            val curIndices = mutableListOf<Int>()
            val curWidths = mutableListOf<Float>()
            var acc = 0f
            for (c in 0 until totalCols) {
                val w = rawColWidths[c].coerceAtMost(dataAreaWidth)
                if (curIndices.isNotEmpty() && acc + w > dataAreaWidth) {
                    chunks.add(curIndices.toList() to curWidths.toList())
                    curIndices.clear()
                    curWidths.clear()
                    acc = 0f
                }
                curIndices.add(c)
                curWidths.add(w)
                acc += w
            }
            if (curIndices.isNotEmpty()) {
                chunks.add(curIndices.toList() to curWidths.toList())
            }
            chunks
        }

        val rowsPerPage = ((usableHeight - colHeaderHeight) / rowHeight).toInt().coerceAtLeast(1)
        var pageNum = startPageNumber

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gridBorderColor
            strokeWidth = 0.65f
            style = Paint.Style.STROKE
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val headerTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldColor
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val cellTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 9f
        }

        val rowChunks = (0 until totalRows).toList().chunked(rowsPerPage)
        for ((colChunkIdx, colChunk) in colChunks.withIndex()) {
            val (colIndices, colWidths) = colChunk
            for (rowIndices in rowChunks) {
                pageNum++
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                val page = pdf.startPage(pageInfo)
                val canvas = page.canvas

                val sheetSubtitle = buildString {
                    append(sheet.title)
                    if (colChunks.size > 1) append("  •  Cols ${colChunkIdx + 1}/${colChunks.size}")
                }
                drawHeaderFooter(
                    canvas = canvas,
                    pageWidth = pageWidth,
                    pageHeight = pageHeight,
                    title = notebookTitle,
                    subtitle = sheetSubtitle,
                    dateText = dateText,
                    pageNumber = pageNum,
                    options = options,
                )

                val startY = MARGIN + headerSpace
                val startX = MARGIN

                // Corner cell
                fillPaint.color = headerBgColor
                canvas.drawRect(startX, startY, startX + rowNumColWidth, startY + colHeaderHeight, fillPaint)
                if (options.includeGridlinesAndTints) {
                    canvas.drawRect(startX, startY, startX + rowNumColWidth, startY + colHeaderHeight, borderPaint)
                }

                // Column header row
                var cx = startX + rowNumColWidth
                colIndices.forEachIndexed { idx, col ->
                    val w = colWidths[idx]
                    fillPaint.color = headerBgColor
                    canvas.drawRect(cx, startY, cx + w, startY + colHeaderHeight, fillPaint)
                    if (options.includeGridlinesAndTints) {
                        canvas.drawRect(cx, startY, cx + w, startY + colHeaderHeight, borderPaint)
                    }
                    val label = CellCoord.colToLetter(col)
                    val baseline = startY + colHeaderHeight / 2f - (headerTextPaint.descent() + headerTextPaint.ascent()) / 2f
                    canvas.drawText(label, cx + w / 2f, baseline, headerTextPaint)
                    cx += w
                }

                // Data rows
                var ry = startY + colHeaderHeight
                for (row in rowIndices) {
                    // Row number header
                    fillPaint.color = headerBgColor
                    canvas.drawRect(startX, ry, startX + rowNumColWidth, ry + rowHeight, fillPaint)
                    if (options.includeGridlinesAndTints) {
                        canvas.drawRect(startX, ry, startX + rowNumColWidth, ry + rowHeight, borderPaint)
                    }
                    val rBaseline = ry + rowHeight / 2f - (headerTextPaint.descent() + headerTextPaint.ascent()) / 2f
                    headerTextPaint.color = mutedInkColor
                    canvas.drawText((row + 1).toString(), startX + rowNumColWidth / 2f, rBaseline, headerTextPaint)
                    headerTextPaint.color = emeraldColor

                    // Data cells
                    var cellX = startX + rowNumColWidth
                    colIndices.forEachIndexed { idx, col ->
                        val w = colWidths[idx]
                        val coord = CellCoord(row, col)
                        val entity = cellMap[coord]
                        val eval = evaluated[coord]
                        val display = eval?.toDisplayString() ?: ""

                        if (options.includeGridlinesAndTints && entity != null && entity.bgTint in 1 until pdfTintColors.size) {
                            fillPaint.color = pdfTintColors[entity.bgTint]
                            canvas.drawRect(cellX, ry, cellX + w, ry + rowHeight, fillPaint)
                        }
                        if (options.includeGridlinesAndTints) {
                            canvas.drawRect(cellX, ry, cellX + w, ry + rowHeight, borderPaint)
                        }

                        if (display.isNotEmpty()) {
                            cellTextPaint.typeface = if (entity?.isBold == true) {
                                Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                            } else {
                                Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                            }
                            cellTextPaint.color = if (eval is FormulaEngine.EvalValue.ErrorVal) {
                                accentRuleColor
                            } else {
                                inkColor
                            }
                            val maxTextWidth = (w - 8f).coerceAtLeast(10f)
                            val clipped = ellipsizeText(display, cellTextPaint, maxTextWidth)
                            val textWidth = cellTextPaint.measureText(clipped)
                            val align = entity?.align ?: if (eval is FormulaEngine.EvalValue.NumberVal) CellAlign.RIGHT else CellAlign.LEFT
                            val tx = when (align) {
                                CellAlign.RIGHT -> cellX + w - 4f - textWidth
                                CellAlign.CENTER -> cellX + (w - textWidth) / 2f
                                else -> cellX + 4f
                            }
                            val ty = ry + rowHeight / 2f - (cellTextPaint.descent() + cellTextPaint.ascent()) / 2f
                            canvas.drawText(clipped, tx, ty, cellTextPaint)
                        }
                        cellX += w
                    }
                    ry += rowHeight
                }

                pdf.finishPage(page)
            }
        }
        return pageNum
    }

    private fun renderNotePages(
        pdf: PdfDocument,
        notebookTitle: String,
        sheet: SheetEntity,
        dateText: String,
        startPageNumber: Int,
        options: PdfExportOptions,
    ): Int {
        val pageWidth = A4_SHORT
        val pageHeight = A4_LONG
        val headerSpace = if (options.includeHeaderFooter) HEADER_HEIGHT else 0f
        val footerSpace = if (options.includeHeaderFooter) FOOTER_HEIGHT else 0f
        val contentWidth = (pageWidth - MARGIN * 2f).toInt()
        val usableHeight = pageHeight - MARGIN * 2f - headerSpace - footerSpace

        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 11.5f
        }
        val textToRender = sheet.noteContent.ifBlank { "(Empty note)" }
        val layout = StaticLayout.Builder
            .obtain(textToRender, 0, textToRender.length, bodyPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.25f)
            .build()

        var pageNum = startPageNumber
        var lineIndex = 0
        while (lineIndex < layout.lineCount) {
            pageNum++
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            drawHeaderFooter(
                canvas = canvas,
                pageWidth = pageWidth,
                pageHeight = pageHeight,
                title = notebookTitle,
                subtitle = "${sheet.title}  •  Note",
                dateText = dateText,
                pageNumber = pageNum,
                options = options,
            )

            val startY = MARGIN + headerSpace + 4f
            val firstLineTop = layout.getLineTop(lineIndex)
            var lastLine = lineIndex
            while (lastLine < layout.lineCount &&
                layout.getLineBottom(lastLine) - firstLineTop <= usableHeight - 8f
            ) {
                lastLine++
            }
            if (lastLine == lineIndex) lastLine++

            canvas.save()
            canvas.translate(MARGIN, startY)
            canvas.clipRect(0f, 0f, contentWidth.toFloat(), usableHeight)
            canvas.translate(0f, -firstLineTop.toFloat())
            layout.draw(canvas)
            canvas.restore()

            pdf.finishPage(page)
            lineIndex = lastLine
        }
        return pageNum
    }

    private fun drawHeaderFooter(
        canvas: Canvas,
        pageWidth: Int,
        pageHeight: Int,
        title: String,
        subtitle: String,
        dateText: String,
        pageNumber: Int,
        options: PdfExportOptions,
    ) {
        if (!options.includeHeaderFooter) return

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldColor
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInkColor
            textSize = 8.5f
        }
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = emeraldColor
            strokeWidth = 1.4f
        }

        // Small terracotta pill accent next to title
        val pillRect = RectF(MARGIN, MARGIN + 2f, MARGIN + 4f, MARGIN + 20f)
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentRuleColor }
        canvas.drawRoundRect(pillRect, 2f, 2f, pillPaint)

        canvas.drawText(title, MARGIN + 10f, MARGIN + 16f, titlePaint)
        canvas.drawText(subtitle, MARGIN + 10f, MARGIN + 31f, subtitlePaint)

        val dateWidth = metaPaint.measureText(dateText)
        canvas.drawText(dateText, pageWidth - MARGIN - dateWidth, MARGIN + 16f, metaPaint)

        val lineY = MARGIN + 38f
        canvas.drawLine(MARGIN, lineY, pageWidth - MARGIN, lineY, rulePaint)

        // Footer
        val footerLineY = pageHeight - MARGIN - 16f
        val footerRule = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = gridBorderColor
            strokeWidth = 0.6f
        }
        canvas.drawLine(MARGIN, footerLineY, pageWidth - MARGIN, footerLineY, footerRule)
        canvas.drawText("Created offline with SheetNote", MARGIN, pageHeight - MARGIN - 4f, metaPaint)
        val pgText = "Page $pageNumber"
        val pgWidth = metaPaint.measureText(pgText)
        canvas.drawText(pgText, pageWidth - MARGIN - pgWidth, pageHeight - MARGIN - 4f, metaPaint)
    }

    private fun ellipsizeText(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        val ellipsis = "…"
        val ellWidth = paint.measureText(ellipsis)
        var end = text.length
        while (end > 0 && paint.measureText(text, 0, end) + ellWidth > maxWidth) {
            end--
        }
        return if (end <= 0) "" else text.substring(0, end) + ellipsis
    }
}
