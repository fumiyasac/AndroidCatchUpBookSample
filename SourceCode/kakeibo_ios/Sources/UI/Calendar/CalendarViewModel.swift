import Foundation
import Observation

enum CalendarUiState: Equatable {
    case loading
    case loaded(days: [DayLedger])
    case failed(String)

    var days: [DayLedger] {
        if case .loaded(let d) = self { return d }
        return []
    }
}

/// 月別家計簿カレンダー画面の ViewModel。
/// 日→明細リストの束ねは CalendarAggregator に閉じ、グリッド42マスの組み立ては View 側で行う。
@MainActor
@Observable
final class CalendarViewModel {
    private let repository: any LedgerRepository

    private(set) var period: MonthPeriod
    private(set) var state: CalendarUiState = .loading

    /// マス表示でも日別明細でも共通に参照する「日→集計」のインデックス。
    private(set) var byDate: [YearMonthDay: DayLedger] = [:]

    init(repository: any LedgerRepository, initialPeriod: MonthPeriod) {
        self.repository = repository
        self.period = initialPeriod
    }

    func selectMonth(year: Int, month: Int) {
        period = MonthPeriod(year: year, month: month)
        reload()
    }

    func moveToPreviousMonth() {
        let (y, m) = period.month == 1 ? (period.year - 1, 12) : (period.year, period.month - 1)
        selectMonth(year: y, month: m)
    }

    func moveToNextMonth() {
        let (y, m) = period.month == 12 ? (period.year + 1, 1) : (period.year, period.month + 1)
        selectMonth(year: y, month: m)
    }

    func reload() {
        do {
            let entries = try repository.loadMonth(period)
            let days = CalendarAggregator.byDay(entries: entries, for: period)
            byDate = Dictionary(uniqueKeysWithValues: days.map { ($0.date, $0) })
            state = .loaded(days: days)
        } catch {
            state = .failed(error.localizedDescription)
        }
    }

    /// 日別明細シートに渡す。該当日に明細が無ければ空の DayLedger を返す。
    func dayLedger(for date: YearMonthDay) -> DayLedger {
        byDate[date] ?? DayLedger(date: date, incomeTotal: 0, expenseTotal: 0, entries: [])
    }

    func save(_ entry: LedgerEntry) {
        do {
            try repository.upsert(entry)
            reload()
        } catch {
            state = .failed(error.localizedDescription)
        }
    }

    func delete(id: String) {
        do {
            try repository.delete(id: id)
            reload()
        } catch {
            state = .failed(error.localizedDescription)
        }
    }
}
