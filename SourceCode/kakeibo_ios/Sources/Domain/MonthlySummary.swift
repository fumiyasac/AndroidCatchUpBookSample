import Foundation

/// 月別の集計結果。TOP画面の収入合計・支出合計・差額に対応する。
struct MonthlySummary: Hashable, Sendable {
    let year: Int
    let month: Int
    let incomeTotal: Int64
    let expenseTotal: Int64
    let entries: [LedgerEntry]

    var difference: Int64 { incomeTotal - expenseTotal }
    var entryCount: Int { entries.count }

    static func empty(year: Int, month: Int) -> MonthlySummary {
        MonthlySummary(year: year, month: month, incomeTotal: 0, expenseTotal: 0, entries: [])
    }
}

/// 月の範囲（その月の 1 日以上、翌月の 1 日未満）。
struct MonthPeriod: Hashable, Sendable {
    let year: Int
    let month: Int

    var startInclusive: YearMonthDay { YearMonthDay(year: year, month: month, day: 1) }
    var endExclusive: YearMonthDay {
        let (ny, nm) = month == 12 ? (year + 1, 1) : (year, month + 1)
        return YearMonthDay(year: ny, month: nm, day: 1)
    }

    func contains(_ date: YearMonthDay) -> Bool {
        date >= startInclusive && date < endExclusive
    }
}

/// 明細配列からの月次集計。View・CSV・PDFで同じ実装を使う唯一の入口。
enum LedgerAggregator {
    /// 選択月に属する明細だけを抽出し、合計を算出する。
    /// 表示順は「日付昇順、同日なら明細ID昇順」。
    static func summarize(entries: [LedgerEntry], for period: MonthPeriod) -> MonthlySummary {
        let filtered = entries.filter { period.contains($0.date) }
            .sorted { lhs, rhs in
                if lhs.date != rhs.date { return lhs.date < rhs.date }
                return lhs.id < rhs.id
            }
        var income: Int64 = 0
        var expense: Int64 = 0
        for e in filtered {
            switch e.kind {
            case .income:  income += e.amount
            case .expense: expense += e.amount
            }
        }
        return MonthlySummary(
            year: period.year,
            month: period.month,
            incomeTotal: income,
            expenseTotal: expense,
            entries: filtered
        )
    }
}
