import Foundation
import Observation

enum ExpenseGraphUiState: Equatable {
    case loading
    case loaded(breakdown: ExpenseBreakdown, entries: [LedgerEntry])
    case failed(String)

    var breakdown: ExpenseBreakdown? {
        if case .loaded(let b, _) = self { return b }
        return nil
    }

    var entries: [LedgerEntry] {
        if case .loaded(_, let e) = self { return e }
        return []
    }
}

/// 月別支出グラフ画面の ViewModel。
/// 集計は ExpenseGraphAggregator、CSV は ExpenseCsvFormatter に閉じる。
/// View はここで用意した breakdown/entries を描画・出力するだけで、集計ロジックを持たない。
@MainActor
@Observable
final class ExpenseGraphViewModel {
    private let repository: any LedgerRepository

    private(set) var period: MonthPeriod
    private(set) var state: ExpenseGraphUiState = .loading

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
            let breakdown = ExpenseGraphAggregator.breakdown(entries: entries, for: period)
            state = .loaded(breakdown: breakdown, entries: entries)
        } catch {
            state = .failed(error.localizedDescription)
        }
    }

    /// 選択月のCSVデータ（UTF-8 BOM + CRLF）を返す。保存先は View が fileExporter で選ばせる。
    func csvData() -> Data {
        ExpenseCsvFormatter.render(entries: state.entries, for: period)
    }

    /// 選択月のPDFデータを返す。View から print controller に渡して印刷する。
    func pdfData() -> Data {
        ExpensePdfRenderer.render(
            breakdown: state.breakdown ?? ExpenseBreakdown(year: period.year, month: period.month, denominator: 0, items: []),
            entries: state.entries.filter { $0.kind == .expense }
        )
    }

    var csvFilename: String { ExpenseCsvFormatter.filename(for: period) }
    var pdfFilename: String { String(format: "expenses-%04d-%02d.pdf", period.year, period.month) }
}
