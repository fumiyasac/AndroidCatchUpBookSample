package com.fumiyasac.minimumkakeibo.domain.ledger

/** 1日分の集計。カレンダーのマス表示と日別明細シートの両方で使う。 */
data class DayLedger(
    val date: YearMonthDay,
    val incomeTotal: Long,
    val expenseTotal: Long,
    val entries: List<LedgerEntry>
) {
    val isEmpty: Boolean get() = entries.isEmpty()
}

/**
 * 月の明細を「日ごと」に束ねる。カレンダー画面の集計で使う。
 * 明細のある日だけを日付昇順で返す。各日の entries は明細ID昇順に並ぶ。
 */
object CalendarAggregator {

    fun byDay(entries: List<LedgerEntry>, period: MonthPeriod): List<DayLedger> {
        val filtered = entries
            .filter { period.contains(it.date) }
            .sortedWith(compareBy({ it.date }, { it.id }))
        val buckets = linkedMapOf<YearMonthDay, MutableList<LedgerEntry>>()
        for (e in filtered) {
            buckets.getOrPut(e.date) { mutableListOf() }.add(e)
        }
        return buckets.entries
            .sortedBy { it.key }
            .map { (date, list) ->
                var income = 0L
                var expense = 0L
                for (e in list) {
                    when (e.kind) {
                        LedgerKind.INCOME -> income += e.amount
                        LedgerKind.EXPENSE -> expense += e.amount
                    }
                }
                DayLedger(date, income, expense, list.toList())
            }
    }

    /** 特定日の集計を返す（明細が無ければ 0 件の DayLedger）。 */
    fun day(entries: List<LedgerEntry>, date: YearMonthDay): DayLedger {
        val same = entries.filter { it.date == date }.sortedBy { it.id }
        var income = 0L
        var expense = 0L
        for (e in same) {
            when (e.kind) {
                LedgerKind.INCOME -> income += e.amount
                LedgerKind.EXPENSE -> expense += e.amount
            }
        }
        return DayLedger(date, income, expense, same)
    }
}
