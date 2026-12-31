package com.example.domain

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.example.data.EntryType
import com.example.data.Transaction
import com.example.data.entryType
import com.example.viewmodel.CategoryBudgetRow
import com.example.viewmodel.FinTrackViewModel
import java.io.ByteArrayOutputStream
import java.util.Locale

enum class ReportTimeline(val label: String) {
    THIS_MONTH("Selected month"),
    LAST_3_MONTHS("Last 3 months"),
    LAST_6_MONTHS("Last 6 months"),
    INDIAN_FY("Indian FY (Apr–Mar)"),
    ALL_TIME("All time")
}

data class PdfReportConfig(
    val timeline: ReportTimeline = ReportTimeline.THIS_MONTH,
    val includeSummary: Boolean = true,
    val includeCategories: Boolean = true,
    val includeBudgets: Boolean = true,
    val includeEntries: Boolean = true
)

object PlumbPdfReportGenerator {

    fun generatePdfBytes(
        title: String,
        periodLabel: String,
        currencySymbol: String,
        transactions: List<Transaction>,
        budgetRows: List<CategoryBudgetRow>,
        config: PdfReportConfig
    ): ByteArray {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 42f
        val contentWidth = pageWidth - margin * 2

        val brandColor = Color.parseColor("#0B5C57")
        val inkColor = Color.parseColor("#14282A")
        val mutedColor = Color.parseColor("#4A5F61")
        val lineColor = Color.parseColor("#D3DDDA")
        val goodColor = Color.parseColor("#1B6B43")
        val badColor = Color.parseColor("#A93A28")

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 20f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = brandColor
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = inkColor
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 9f
        }
        val linePaint = Paint().apply {
            color = lineColor
            strokeWidth = 1f
        }
        val barBgPaint = Paint().apply { color = Color.parseColor("#E3EFEC") }
        val barFillPaint = Paint().apply { color = brandColor }

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin + 12f

        fun newPageIfNeeded(requiredHeight: Float) {
            if (y + requiredHeight > pageHeight - margin - 24f) {
                canvas.drawText("Plumb Personal Finance Report · Page $pageNum", margin, pageHeight - 24f, mutedPaint)
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin + 12f
            }
        }

        fun money(v: Double): String = "$currencySymbol${FinTrackViewModel.formatAmount(v)}"

        // Header
        canvas.drawText(title, margin, y, titlePaint)
        y += 18f
        canvas.drawText("Period: $periodLabel · Generated ${IndiaFinanceEngine.todayIsoDate()}", margin, y, mutedPaint)
        y += 12f
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 20f

        val expenses = transactions.filter { it.entryType() == EntryType.EXPENSE }
        val incomes = transactions.filter { it.entryType() == EntryType.INCOME }
        val transfers = transactions.filter { it.entryType() == EntryType.TRANSFER }
        val totalSpent = expenses.sumOf { it.amount }
        val totalIncome = incomes.sumOf { it.amount }
        val totalTransfer = transfers.sumOf { it.amount }
        val net = totalIncome - totalSpent
        val taxTotal = expenses.filter { it.taxDeductible || !it.taxTag.isNullOrBlank() }.sumOf { it.amount }
        val pendingClaims = expenses.filter { it.reimbStatus == "pending" }.sumOf { it.amount }

        // 1. Summary Section
        if (config.includeSummary) {
            newPageIfNeeded(95f)
            canvas.drawText("Financial Summary", margin, y, sectionPaint)
            y += 16f
            val colW = contentWidth / 3f
            val cards = listOf(
                Triple("Income", money(totalIncome), goodColor),
                Triple("Spent", money(totalSpent), inkColor),
                Triple("Net", (if (net >= 0) "+" else "−") + money(kotlin.math.abs(net)), if (net >= 0) goodColor else badColor)
            )
            cards.forEachIndexed { idx, (lbl, valStr, col) ->
                val x = margin + idx * colW
                canvas.drawText(lbl, x, y, mutedPaint)
                val p = Paint(boldPaint).apply { textSize = 13f; color = col }
                canvas.drawText(valStr, x, y + 16f, p)
            }
            y += 34f
            canvas.drawText(
                "Entries: ${transactions.size} · Transfers: ${money(totalTransfer)} · Tax-tagged: ${money(taxTotal)} · Pending claims: ${money(pendingClaims)}",
                margin,
                y,
                mutedPaint
            )
            y += 16f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 20f
        }

        // 2. Category Breakdown
        if (config.includeCategories && expenses.isNotEmpty()) {
            newPageIfNeeded(60f)
            canvas.drawText("Spending by Category", margin, y, sectionPaint)
            y += 16f
            val cats = expenses.groupBy { it.category }
                .map { (cat, list) -> cat to list.sumOf { it.amount } }
                .sortedByDescending { it.second }
                .take(10)
            cats.forEach { (cat, sum) ->
                newPageIfNeeded(24f)
                val pct = if (totalSpent > 0.0) (sum / totalSpent).toFloat().coerceIn(0f, 1f) else 0f
                canvas.drawText(cat, margin, y, boldPaint)
                val valStr = "${money(sum)} (${String.format(Locale.US, "%.0f", pct * 100)}%)"
                canvas.drawText(valStr, pageWidth - margin - bodyPaint.measureText(valStr), y, bodyPaint)
                y += 5f
                canvas.drawRect(margin, y, margin + contentWidth, y + 5f, barBgPaint)
                canvas.drawRect(margin, y, margin + contentWidth * pct, y + 5f, barFillPaint)
                y += 16f
            }
            y += 8f
        }

        // 3. Budget vs Actual
        if (config.includeBudgets && budgetRows.any { (it.limitAmount ?: 0.0) > 0.0 }) {
            newPageIfNeeded(50f)
            canvas.drawText("Budget vs Actual", margin, y, sectionPaint)
            y += 16f
            budgetRows.filter { (it.limitAmount ?: 0.0) > 0.0 }.forEach { row ->
                newPageIfNeeded(18f)
                val limit = row.limitAmount ?: 0.0
                val status = if (row.spent > limit) "OVER" else "OK"
                canvas.drawText(row.category, margin, y, bodyPaint)
                canvas.drawText("${money(row.spent)} / ${money(limit)}", margin + 190f, y, bodyPaint)
                val stPaint = Paint(boldPaint).apply { color = if (row.spent > limit) badColor else goodColor }
                canvas.drawText(status, pageWidth - margin - 40f, y, stPaint)
                y += 15f
            }
            y += 10f
        }

        // 4. Ledger Table
        if (config.includeEntries) {
            newPageIfNeeded(46f)
            canvas.drawText("Ledger Entries (${transactions.size})", margin, y, sectionPaint)
            y += 16f
            canvas.drawText("Date", margin, y, boldPaint)
            canvas.drawText("Merchant", margin + 88f, y, boldPaint)
            canvas.drawText("Category", margin + 275f, y, boldPaint)
            canvas.drawText("Amount", pageWidth - margin - 65f, y, boldPaint)
            y += 6f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 14f

            transactions.sortedByDescending { it.occurredAtMillis }.take(180).forEach { txn ->
                newPageIfNeeded(16f)
                val sign = when (txn.entryType()) {
                    EntryType.INCOME -> "+"
                    EntryType.EXPENSE -> "−"
                    EntryType.TRANSFER -> ""
                }
                canvas.drawText(txn.dateLabel.take(14), margin, y, mutedPaint)
                canvas.drawText(txn.merchant.take(30), margin + 88f, y, bodyPaint)
                val tagSuffix = txn.taxTag?.takeIf { it.isNotBlank() }?.let { " [$it]" } ?: ""
                canvas.drawText((txn.category + tagSuffix).take(20), margin + 275f, y, mutedPaint)
                val amtStr = "$sign${money(txn.amount)}"
                canvas.drawText(amtStr, pageWidth - margin - bodyPaint.measureText(amtStr), y, boldPaint)
                y += 15f
            }
        }

        canvas.drawText("Plumb Personal Finance Report · Page $pageNum", margin, pageHeight - 24f, mutedPaint)
        doc.finishPage(page)

        val baos = ByteArrayOutputStream()
        doc.writeTo(baos)
        doc.close()
        return baos.toByteArray()
    }
}
