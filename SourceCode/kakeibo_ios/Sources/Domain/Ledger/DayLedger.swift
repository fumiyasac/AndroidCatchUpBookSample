import Foundation

/// 1日分の集計。カレンダーのマス表示と日別明細シートの両方で使う。
struct DayLedger: Hashable, Sendable {
    let date: YearMonthDay
    let incomeTotal: Int64
    let expenseTotal: Int64
    let entries: [LedgerEntry]

    var isEmpty: Bool { entries.isEmpty }
}

/// 月の明細を「日ごと」に束ねる。View・CSV・PDF・テストで同じ実装を使う唯一の入口。
/// 日付昇順。各日の entries は日付昇順→明細ID昇順で TOP と同じ並びになる。
enum CalendarAggregator {
    static func byDay(entries: [LedgerEntry], for period: MonthPeriod) -> [DayLedger] {
        let filtered = entries.filter { period.contains($0.date) }
            .sorted { lhs, rhs in
                if lhs.date != rhs.date { return lhs.date < rhs.date }
                return lhs.id < rhs.id
            }
        var buckets: [YearMonthDay: [LedgerEntry]] = [:]
        for e in filtered {
            buckets[e.date, default: []].append(e)
        }
        return buckets.keys.sorted().map { date in
            let entries = buckets[date] ?? []
            var income: Int64 = 0
            var expense: Int64 = 0
            for e in entries {
                switch e.kind {
                case .income:  income += e.amount
                case .expense: expense += e.amount
                }
            }
            return DayLedger(date: date, incomeTotal: income, expenseTotal: expense, entries: entries)
        }
    }

    /// 特定日の集計を返す（明細が無ければ 0 件の DayLedger）。
    static func day(entries: [LedgerEntry], on date: YearMonthDay) -> DayLedger {
        let same = entries.filter { $0.date == date }.sorted { $0.id < $1.id }
        var income: Int64 = 0
        var expense: Int64 = 0
        for e in same {
            switch e.kind {
            case .income:  income += e.amount
            case .expense: expense += e.amount
            }
        }
        return DayLedger(date: date, incomeTotal: income, expenseTotal: expense, entries: same)
    }
}
