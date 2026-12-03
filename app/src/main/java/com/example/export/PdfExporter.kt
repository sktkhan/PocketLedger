package com.example.export

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.CurrencyCatalog
import com.example.DateFormatters
import com.example.data.local.LedgerDirection
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.repository.LedgerEntryWithRunningBalance
import com.example.data.repository.PartySummary
import java.io.OutputStream

object PdfExporter {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f
    private const val FOOTER_Y = 810f

    private val emeraldDark = Color.rgb(6, 95, 70)
    private val emeraldSoft = Color.rgb(236, 253, 245)
    private val textPrimary = Color.rgb(17, 24, 39)
    private val textMuted = Color.rgb(107, 114, 128)
    private val dividerColor = Color.rgb(229, 231, 235)
    private val incomeGreen = Color.rgb(5, 150, 105)
    private val expenseRed = Color.rgb(220, 38, 38)

    fun writeMonthlyStatementPdf(
        outputStream: OutputStream,
        monthLabel: String,
        transactions: List<TransactionEntity>,
        currencyCode: String
    ) {
        val document = PdfDocument()
        val totalIncome = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val totalExpense = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val netBalance = totalIncome - totalExpense

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(209, 250, 229)
            textSize = 11f
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 10f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 9.5f
        }
        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        // Header banner
        fillPaint.color = emeraldDark
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 86f, fillPaint)
        canvas.drawText("PocketLedger — Monthly Statement", MARGIN, 38f, titlePaint)
        canvas.drawText(
            "$monthLabel  •  Generated ${DateFormatters.formatDateTime(System.currentTimeMillis())}",
            MARGIN,
            60f,
            subtitlePaint
        )

        // Summary box
        var y = 106f
        fillPaint.color = emeraldSoft
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f, 10f, 10f, fillPaint)

        val colWidth = (PAGE_WIDTH - 2 * MARGIN) / 3f
        drawMetric(canvas, MARGIN + 14f, y + 24f, "Income", CurrencyCatalog.format(totalIncome, currencyCode), incomeGreen, mutedPaint, headingPaint)
        drawMetric(canvas, MARGIN + colWidth + 14f, y + 24f, "Expense", CurrencyCatalog.format(totalExpense, currencyCode), expenseRed, mutedPaint, headingPaint)
        drawMetric(
            canvas,
            MARGIN + colWidth * 2 + 14f,
            y + 24f,
            "Net Balance",
            CurrencyCatalog.format(netBalance, currencyCode, includeSign = true),
            if (netBalance >= 0) incomeGreen else expenseRed,
            mutedPaint,
            headingPaint
        )

        y += 90f
        canvas.drawText("Transactions (${transactions.size})", MARGIN, y, headingPaint)
        y += 14f
        drawTransactionHeader(canvas, y, mutedPaint, linePaint)
        y += 18f

        if (transactions.isEmpty()) {
            canvas.drawText("No transactions recorded for $monthLabel.", MARGIN, y + 12f, mutedPaint)
        } else {
            for (tx in transactions) {
                if (y > FOOTER_Y - 36f) {
                    drawFooter(canvas, pageNumber, mutedPaint)
                    document.finishPage(page)
                    pageNumber += 1
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = 48f
                    drawTransactionHeader(canvas, y, mutedPaint, linePaint)
                    y += 18f
                }

                canvas.drawText(DateFormatters.formatDateShort(tx.timestamp), MARGIN, y, bodyPaint)
                canvas.drawText(tx.category.take(18), MARGIN + 72f, y, bodyPaint)
                val notePreview = tx.note.ifBlank { if (tx.type == TransactionType.INCOME) "Income" else "Expense" }
                canvas.drawText(notePreview.take(36), MARGIN + 185f, y, mutedPaint)

                amountPaint.color = if (tx.type == TransactionType.INCOME) incomeGreen else expenseRed
                val formatted = CurrencyCatalog.format(
                    if (tx.type == TransactionType.INCOME) tx.amount else -tx.amount,
                    currencyCode,
                    includeSign = true
                )
                canvas.drawText(formatted, PAGE_WIDTH - MARGIN, y, amountPaint)
                y += 8f
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
                y += 16f
            }
        }

        drawFooter(canvas, pageNumber, mutedPaint)
        document.finishPage(page)

        outputStream.use { document.writeTo(it) }
        document.close()
    }

    fun writePartyStatementPdf(
        outputStream: OutputStream,
        summary: PartySummary,
        entries: List<LedgerEntryWithRunningBalance>,
        currencyCode: String
    ) {
        val document = PdfDocument()
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(209, 250, 229)
            textSize = 11f
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textPrimary
            textSize = 10f
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 9.5f
        }
        val amountPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            strokeWidth = 1f
        }

        var pageNumber = 1
        var page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas

        fillPaint.color = emeraldDark
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 92f, fillPaint)
        canvas.drawText("Party Ledger — ${summary.party.name.take(28)}", MARGIN, 38f, titlePaint)
        val phoneInfo = if (summary.party.phoneNote.isNotBlank()) "Phone: ${summary.party.phoneNote}  •  " else ""
        canvas.drawText(
            "${phoneInfo}Generated ${DateFormatters.formatDateTime(System.currentTimeMillis())}",
            MARGIN,
            62f,
            subtitlePaint
        )

        var y = 110f
        fillPaint.color = emeraldSoft
        canvas.drawRoundRect(MARGIN, y, PAGE_WIDTH - MARGIN, y + 66f, 10f, 10f, fillPaint)

        val colWidth = (PAGE_WIDTH - 2 * MARGIN) / 3f
        val statusLabel = when {
            summary.netBalance > 0.005 -> "You Will Get"
            summary.netBalance < -0.005 -> "You Will Give"
            else -> "Settled"
        }
        drawMetric(canvas, MARGIN + 14f, y + 24f, "Gave (+)", CurrencyCatalog.format(summary.totalGave, currencyCode), incomeGreen, mutedPaint, headingPaint)
        drawMetric(canvas, MARGIN + colWidth + 14f, y + 24f, "Received (-)", CurrencyCatalog.format(summary.totalReceived, currencyCode), expenseRed, mutedPaint, headingPaint)
        drawMetric(
            canvas,
            MARGIN + colWidth * 2 + 14f,
            y + 24f,
            statusLabel,
            CurrencyCatalog.format(kotlin.math.abs(summary.netBalance), currencyCode),
            if (summary.netBalance >= 0) incomeGreen else expenseRed,
            mutedPaint,
            headingPaint
        )

        y += 90f
        canvas.drawText("Entry History (${entries.size})", MARGIN, y, headingPaint)
        y += 14f
        drawPartyHeader(canvas, y, mutedPaint, linePaint)
        y += 18f

        val chronological = entries.reversed()
        if (chronological.isEmpty()) {
            canvas.drawText("No ledger entries recorded yet.", MARGIN, y + 12f, mutedPaint)
        } else {
            for (item in chronological) {
                val entry = item.entry
                if (y > FOOTER_Y - 36f) {
                    drawFooter(canvas, pageNumber, mutedPaint)
                    document.finishPage(page)
                    pageNumber += 1
                    page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
                    canvas = page.canvas
                    y = 48f
                    drawPartyHeader(canvas, y, mutedPaint, linePaint)
                    y += 18f
                }

                canvas.drawText(DateFormatters.formatDateShort(entry.timestamp), MARGIN, y, bodyPaint)
                val typeText = if (entry.direction == LedgerDirection.GAVE_CREDIT) "Gave (+)" else "Received (-)"
                canvas.drawText(typeText, MARGIN + 72f, y, bodyPaint)
                canvas.drawText(entry.note.ifBlank { "-" }.take(28), MARGIN + 150f, y, mutedPaint)

                amountPaint.color = if (entry.direction == LedgerDirection.GAVE_CREDIT) incomeGreen else expenseRed
                canvas.drawText(CurrencyCatalog.format(entry.amount, currencyCode), PAGE_WIDTH - MARGIN - 95f, y, amountPaint)

                amountPaint.color = textPrimary
                canvas.drawText(CurrencyCatalog.format(item.runningBalanceAfter, currencyCode, includeSign = true), PAGE_WIDTH - MARGIN, y, amountPaint)

                y += 8f
                canvas.drawLine(MARGIN, y, PAGE_WIDTH - MARGIN, y, linePaint)
                y += 16f
            }
        }

        drawFooter(canvas, pageNumber, mutedPaint)
        document.finishPage(page)

        outputStream.use { document.writeTo(it) }
        document.close()
    }

    fun buildPartyShareText(
        summary: PartySummary,
        entries: List<LedgerEntryWithRunningBalance>,
        currencyCode: String
    ): String {
        val status = when {
            summary.netBalance > 0.005 -> "You Will Get: ${CurrencyCatalog.format(summary.netBalance, currencyCode)}"
            summary.netBalance < -0.005 -> "You Will Give: ${CurrencyCatalog.format(kotlin.math.abs(summary.netBalance), currencyCode)}"
            else -> "Status: Settled (${CurrencyCatalog.format(0.0, currencyCode)})"
        }
        return buildString {
            appendLine("PocketLedger Statement — ${summary.party.name}")
            if (summary.party.phoneNote.isNotBlank()) {
                appendLine("Contact Note: ${summary.party.phoneNote}")
            }
            appendLine(status)
            appendLine("Total Gave (+): ${CurrencyCatalog.format(summary.totalGave, currencyCode)}")
            appendLine("Total Received (-): ${CurrencyCatalog.format(summary.totalReceived, currencyCode)}")
            appendLine()
            if (entries.isNotEmpty()) {
                appendLine("Recent Entries:")
                entries.take(15).forEach { item ->
                    val e = item.entry
                    val dir = if (e.direction == LedgerDirection.GAVE_CREDIT) "Gave (+)" else "Received (-)"
                    val noteSuffix = if (e.note.isNotBlank()) " (${e.note})" else ""
                    appendLine("• ${DateFormatters.formatDateShort(e.timestamp)} | $dir ${CurrencyCatalog.format(e.amount, currencyCode)}$noteSuffix")
                }
            }
            appendLine()
            append("Generated offline with PocketLedger")
        }
    }

    private fun drawMetric(
        canvas: Canvas,
        x: Float,
        y: Float,
        label: String,
        value: String,
        valueColor: Int,
        labelPaint: Paint,
        valuePaintBase: Paint
    ) {
        canvas.drawText(label, x, y, labelPaint)
        val p = Paint(valuePaintBase).apply {
            color = valueColor
            textSize = 13f
        }
        canvas.drawText(value, x, y + 20f, p)
    }

    private fun drawTransactionHeader(canvas: Canvas, y: Float, mutedPaint: Paint, linePaint: Paint) {
        canvas.drawText("DATE", MARGIN, y, mutedPaint)
        canvas.drawText("CATEGORY", MARGIN + 72f, y, mutedPaint)
        canvas.drawText("NOTE", MARGIN + 185f, y, mutedPaint)
        val rightPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("AMOUNT", PAGE_WIDTH - MARGIN, y, rightPaint)
        canvas.drawLine(MARGIN, y + 6f, PAGE_WIDTH - MARGIN, y + 6f, linePaint)
    }

    private fun drawPartyHeader(canvas: Canvas, y: Float, mutedPaint: Paint, linePaint: Paint) {
        canvas.drawText("DATE", MARGIN, y, mutedPaint)
        canvas.drawText("TYPE", MARGIN + 72f, y, mutedPaint)
        canvas.drawText("NOTE", MARGIN + 150f, y, mutedPaint)
        val rightPaint = Paint(mutedPaint).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("AMOUNT", PAGE_WIDTH - MARGIN - 95f, y, rightPaint)
        canvas.drawText("BALANCE", PAGE_WIDTH - MARGIN, y, rightPaint)
        canvas.drawLine(MARGIN, y + 6f, PAGE_WIDTH - MARGIN, y + 6f, linePaint)
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int, mutedPaint: Paint) {
        canvas.drawText("PocketLedger Offline Statement  •  Page $pageNumber", MARGIN, FOOTER_Y, mutedPaint)
    }
}
