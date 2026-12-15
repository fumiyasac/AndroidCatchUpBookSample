import Foundation
import Observation

/// 画面状態。空状態・読込中・表示を区別する UI State 型。
enum MonthlyLedgerUiState: Equatable {
    case loading
    case loaded(MonthlySummary)
    case failed(String)

    var summary: MonthlySummary? {
        if case .loaded(let s) = self { return s }
        return nil
    }
}

/// 収入＆支出 TOP 画面の ViewModel。
/// DB・HTTP の呼び出しや集計は Repository / LedgerAggregator に閉じ、View からは呼ばない。
@MainActor
@Observable
final class MonthlyLedgerViewModel {
    private let repository: any LedgerRepository

    private(set) var period: MonthPeriod
    private(set) var state: MonthlyLedgerUiState = .loading

    init(repository: any LedgerRepository, initialPeriod: MonthPeriod) {
        self.repository = repository
        self.period = initialPeriod
    }

    /// 選択月を変える。TOP・カレンダー・グラフで共有する年月の更新口。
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

    /// 選択月の合計と明細を読み直す。保存・削除直後にも呼ぶ。
    func reload() {
        do {
            let entries = try repository.loadMonth(period)
            let summary = LedgerAggregator.summarize(entries: entries, for: period)
            state = .loaded(summary)
        } catch {
            state = .failed(error.localizedDescription)
        }
    }

    /// 明細を保存（追加または編集）。保存後に合計と一覧を再描画する。
    func save(_ entry: LedgerEntry) {
        do {
            try repository.upsert(entry)
            reload()
        } catch {
            state = .failed(error.localizedDescription)
        }
    }

    /// 明細を削除。
    func delete(id: String) {
        do {
            try repository.delete(id: id)
            reload()
        } catch {
            state = .failed(error.localizedDescription)
        }
    }
}
