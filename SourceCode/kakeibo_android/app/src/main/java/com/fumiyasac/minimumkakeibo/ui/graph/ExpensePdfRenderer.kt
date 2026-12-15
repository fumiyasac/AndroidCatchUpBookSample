package com.fumiyasac.minimumkakeibo.ui.graph

import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.fumiyasac.minimumkakeibo.domain.graph.ExpenseBreakdown
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerCategories
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import java.text.NumberFormat
import java.util.Locale

/**
 * 月別支出 PDF の組版。A4 縦（595 × 842 pt 相当）。
 * iOS 側 ExpensePdfRenderer と同じ明細順（日付昇順→明細ID昇順）・列構成で作る。
 */
object ExpensePdfRenderer {
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842
    private const val MARGIN = 36f

    fun render(snapshot: PrintableSnapshot): ByteArray {
        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 20f; isFakeBoldText = true }
        val subheaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 14f; isFakeBoldText = true }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f }

        val colDate = 70f
        val colCategory = 80f
        val colAmount = 80f
        val memoStartX = MARGIN + colDate + colCategory + colAmount + 12f
        val memoWidth = PAGE_WIDTH - MARGIN - memoStartX

        val pdf = PdfDocument()
        var pageNumber = 1
        var isFirstPage = true
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        var canvas = page.canvas
        var y = MARGIN

        fun drawHeaderIfNeeded(breakdown: ExpenseBreakdown) {
            if (isFirstPage) {
                canvas.drawText("%d年%d月の支出".format(breakdown.year, breakdown.month), MARGIN, y + 20f, headerPaint)
                y += 28f
                canvas.drawText("支出合計: " + formatYen(breakdown.denominator), MARGIN, y + 14f, subheaderPaint)
                y += 28f
                isFirstPage = false
            }
            // 列見出し
            canvas.drawText("日付", MARGIN, y + 14f, subheaderPaint)
            canvas.drawText("カテゴリ", MARGIN + colDate, y + 14f, subheaderPaint)
            canvas.drawText("金額", MARGIN + colDate + colCategory, y + 14f, subheaderPaint)
            canvas.drawText("メモ", memoStartX, y + 14f, subheaderPaint)
            y += 20f
        }

        fun startNewPage() {
            pdf.finishPage(page)
            pageNumber += 1
            page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
            canvas = page.canvas
            y = MARGIN
            drawHeaderIfNeeded(snapshot.breakdown)
        }

        drawHeaderIfNeeded(snapshot.breakdown)

        for (entry in snapshot.entries) {
            val category = LedgerCategories.find(entry.categoryId)?.label ?: "―"
            val amount = formatYen(entry.amount)
            val memoLayout = StaticLayout.Builder
                .obtain(entry.memo, 0, entry.memo.length, bodyPaint, memoWidth.toInt())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .build()
            val rowHeight = maxOf(16f, memoLayout.height.toFloat() + 6f)
            if (y + rowHeight > PAGE_HEIGHT - MARGIN) {
                startNewPage()
            }
            canvas.drawText(entry.date.toString(), MARGIN, y + 12f, bodyPaint)
            canvas.drawText(category, MARGIN + colDate, y + 12f, bodyPaint)
            canvas.drawText(amount, MARGIN + colDate + colCategory, y + 12f, bodyPaint)
            canvas.save()
            canvas.translate(memoStartX, y)
            memoLayout.draw(canvas)
            canvas.restore()
            y += rowHeight + 2f
        }

        if (snapshot.entries.isEmpty()) {
            canvas.drawText("この月の支出明細はありません。", MARGIN, y + 12f, bodyPaint)
        }

        pdf.finishPage(page)

        val out = java.io.ByteArrayOutputStream()
        pdf.writeTo(out)
        pdf.close()
        return out.toByteArray()
    }

    private fun formatYen(amount: Long): String =
        NumberFormat.getNumberInstance(Locale.JAPAN).format(amount) + "円"
}
