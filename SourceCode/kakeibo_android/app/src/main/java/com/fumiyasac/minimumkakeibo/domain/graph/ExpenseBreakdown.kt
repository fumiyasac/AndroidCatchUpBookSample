package com.fumiyasac.minimumkakeibo.domain.graph

import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerCategories
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerKind
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod

/** 支出グラフのカテゴリ単位の集計結果。1 行＝1 カテゴリ。 */
data class CategoryExpense(
    val categoryId: Int,
    val label: String,
    val amount: Long,
    /** 構成比（%）。小数第 1 位に丸めた値。0〜100 の範囲。 */
    val ratioPercent: Double
)

/** 選択月のカテゴリ別支出集計。denominator は選択月の支出合計。 */
data class ExpenseBreakdown(
    val year: Int,
    val month: Int,
    val denominator: Long,
    val items: List<CategoryExpense>
) {
    val isEmpty: Boolean get() = denominator == 0L
}

/**
 * 明細 → ExpenseBreakdown の変換。グラフ・一覧・PDFで同じ結果を使う唯一の入口。
 * - 支出のあるカテゴリだけを返す
 * - 金額降順、同額ならカテゴリ ID 昇順
 * - 構成比は denominator を分母に小数第 1 位へ丸める（`round` は、ちょうど中間の値を偶数側へ丸める）
 */
object ExpenseGraphAggregator {
    fun breakdown(entries: List<LedgerEntry>, period: MonthPeriod): ExpenseBreakdown {
        val expenses = entries.filter { period.contains(it.date) && it.kind == LedgerKind.EXPENSE }
        val denominator = expenses.sumOf { it.amount }
        if (denominator == 0L) {
            return ExpenseBreakdown(period.year, period.month, 0L, emptyList())
        }
        val grouped = expenses.groupBy { it.categoryId }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        val items = grouped.map { (categoryId, amount) ->
            val label = LedgerCategories.find(categoryId)?.label ?: "―"
            val raw = amount.toDouble() / denominator.toDouble() * 100.0
            val rounded = kotlin.math.round(raw * 10.0) / 10.0
            CategoryExpense(categoryId, label, amount, rounded)
        }.sortedWith(compareByDescending<CategoryExpense> { it.amount }.thenBy { it.categoryId })
        return ExpenseBreakdown(period.year, period.month, denominator, items)
    }
}
