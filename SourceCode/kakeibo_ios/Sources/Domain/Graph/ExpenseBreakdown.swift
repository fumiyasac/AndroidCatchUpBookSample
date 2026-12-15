import Foundation

/// 支出グラフのカテゴリ単位の集計結果。1 行＝1 カテゴリ。
struct CategoryExpense: Hashable, Sendable {
    let categoryId: Int
    let label: String
    let amount: Int64
    /// 構成比（%）。小数第 1 位に四捨五入した値。0〜100 の範囲。
    let ratioPercent: Double
}

/// 選択月のカテゴリ別支出集計。denominator は選択月の支出合計。
struct ExpenseBreakdown: Hashable, Sendable {
    let year: Int
    let month: Int
    let denominator: Int64
    let items: [CategoryExpense]

    var isEmpty: Bool { denominator == 0 }
}

/// 明細 → ExpenseBreakdown の変換。グラフ・一覧・PDFで同じ結果を使う唯一の入口。
/// - 支出のあるカテゴリだけを返す
/// - 金額降順、同額ならカテゴリ ID 昇順
/// - 構成比は denominator を分母に小数第 1 位で四捨五入
enum ExpenseGraphAggregator {
    static func breakdown(entries: [LedgerEntry], for period: MonthPeriod) -> ExpenseBreakdown {
        let expenses = entries.filter { period.contains($0.date) && $0.kind == .expense }
        let denominator = expenses.reduce(Int64(0)) { $0 + $1.amount }
        if denominator == 0 {
            return ExpenseBreakdown(year: period.year, month: period.month, denominator: 0, items: [])
        }
        let groups = Dictionary(grouping: expenses, by: { $0.categoryId })
            .mapValues { entries in entries.reduce(Int64(0)) { $0 + $1.amount } }
        let items = groups.map { (categoryId, amount) -> CategoryExpense in
            let label = LedgerCategories.find(id: categoryId)?.label ?? "―"
            let ratio = (Double(amount) / Double(denominator)) * 100.0
            let rounded = (ratio * 10.0).rounded() / 10.0
            return CategoryExpense(categoryId: categoryId, label: label, amount: amount, ratioPercent: rounded)
        }
        .sorted { lhs, rhs in
            if lhs.amount != rhs.amount { return lhs.amount > rhs.amount }
            return lhs.categoryId < rhs.categoryId
        }
        return ExpenseBreakdown(
            year: period.year,
            month: period.month,
            denominator: denominator,
            items: items
        )
    }
}
