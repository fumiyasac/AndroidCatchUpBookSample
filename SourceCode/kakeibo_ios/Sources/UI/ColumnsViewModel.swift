import Foundation
import Observation

enum ColumnsUiState: Equatable {
    case loading
    case loaded([SavingColumn])
    case empty
    case failed(String)
}

/// ミニコラム一覧画面の ViewModel。
/// - ローディング / 0件 / 失敗 / 成功 を区別
/// - 失敗時は再試行（reload）を提供
@MainActor
@Observable
final class ColumnsViewModel {
    private let repository: any ColumnsRepository
    private(set) var state: ColumnsUiState = .loading

    init(repository: any ColumnsRepository) {
        self.repository = repository
    }

    func reload() async {
        state = .loading
        do {
            let fetched = try await repository.fetchColumns()
            let sorted = ColumnsSorter.sortedForDisplay(fetched)
            state = sorted.isEmpty ? .empty : .loaded(sorted)
        } catch {
            state = .failed(error.localizedDescription)
        }
    }
}
