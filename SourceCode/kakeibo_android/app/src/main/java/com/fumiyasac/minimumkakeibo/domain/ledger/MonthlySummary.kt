package com.fumiyasac.minimumkakeibo.domain.ledger

/** 月別の集計結果。TOP画面の収入合計・支出合計・差額に対応する。 */
data class MonthlySummary(
    val year: Int,
    val month: Int,
    val incomeTotal: Long,
    val expenseTotal: Long,
    val entries: List<LedgerEntry>
) {
    val difference: Long get() = incomeTotal - expenseTotal
    val entryCount: Int get() = entries.size

    companion object {
        fun empty(year: Int, month: Int): MonthlySummary =
            MonthlySummary(year, month, 0, 0, emptyList())
    }
}

/** 月の範囲（その月の 1 日以上、翌月の 1 日未満）。 */
data class MonthPeriod(val year: Int, val month: Int) {
    val startInclusive: YearMonthDay get() = YearMonthDay(year, month, 1)
    val endExclusive: YearMonthDay
        get() = if (month == 12) YearMonthDay(year + 1, 1, 1) else YearMonthDay(year, month + 1, 1)

    fun contains(date: YearMonthDay): Boolean =
        date >= startInclusive && date < endExclusive

    fun previous(): MonthPeriod =
        if (month == 1) MonthPeriod(year - 1, 12) else MonthPeriod(year, month - 1)

    fun next(): MonthPeriod =
        if (month == 12) MonthPeriod(year + 1, 1) else MonthPeriod(year, month + 1)
}

/**
 * 明細配列からの月次集計。View・CSV・PDFで同じ実装を使う唯一の入口。
 * 並び順は「日付昇順、同日なら明細ID昇順」。
 */
object LedgerAggregator {
    fun summarize(entries: List<LedgerEntry>, period: MonthPeriod): MonthlySummary {
        val filtered = entries
            .filter { period.contains(it.date) }
            .sortedWith(compareBy({ it.date }, { it.id }))
        var income = 0L
        var expense = 0L
        for (e in filtered) {
            when (e.kind) {
                LedgerKind.INCOME -> income += e.amount
                LedgerKind.EXPENSE -> expense += e.amount
            }
        }
        return MonthlySummary(
            year = period.year,
            month = period.month,
            incomeTotal = income,
            expenseTotal = expense,
            entries = filtered
        )
    }
}
