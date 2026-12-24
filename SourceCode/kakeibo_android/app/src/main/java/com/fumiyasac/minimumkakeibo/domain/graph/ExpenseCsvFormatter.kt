package com.fumiyasac.minimumkakeibo.domain.graph

import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerCategories
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerKind
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod

/**
 * 月別支出 CSV のフォーマッタ（UTF-8 BOM + CRLF）。
 *
 * 仕様:
 * - 選択月の「支出」だけを対象（収入は含めない）
 * - 列は `日付,カテゴリ,金額,メモ`（ヘッダ無し）
 * - 日付昇順→明細 ID 昇順
 * - 金額は通貨記号・桁区切りなしの整数文字列
 * - カテゴリとメモはカンマ・改行・二重引用符を含む場合のみ `"..."` で囲み、`"` は `""` に二重化
 * - 行末は CRLF、ファイル先頭に UTF-8 BOM
 */
object ExpenseCsvFormatter {

    private val BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

    fun render(entries: List<LedgerEntry>, period: MonthPeriod): ByteArray {
        val expenses = entries
            .filter { period.contains(it.date) && it.kind == LedgerKind.EXPENSE }
            .sortedWith(compareBy({ it.date }, { it.id }))
        val sb = StringBuilder()
        for (entry in expenses) {
            val category = LedgerCategories.find(entry.categoryId)?.label ?: ""
            sb.append(entry.date.toString())
            sb.append(',')
            sb.append(escape(category))
            sb.append(',')
            sb.append(entry.amount.toString())
            sb.append(',')
            sb.append(escape(entry.memo))
            sb.append("\r\n")
        }
        val body = sb.toString().toByteArray(Charsets.UTF_8)
        return BOM + body
    }

    fun escape(raw: String): String {
        val needsQuote = raw.contains(',') || raw.contains('\n') || raw.contains('"') || raw.contains('\r')
        if (!needsQuote) return raw
        return "\"" + raw.replace("\"", "\"\"") + "\""
    }

    fun filename(period: MonthPeriod): String =
        "expenses-%04d-%02d.csv".format(period.year, period.month)
}
