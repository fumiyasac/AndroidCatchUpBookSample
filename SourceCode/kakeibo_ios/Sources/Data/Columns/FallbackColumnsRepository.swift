import Foundation

/// 本命 ([`HttpColumnsRepository`]) を試し、失敗したら予備 ([`BundledColumnsRepository`]) に
/// 無音で切り替えるデコレータ。
///
/// 書籍サンプルの `ColumnsListView` は **UiState.failed** を表示しないで済むようになり、
/// backend が落ちている実機でも `mock-columns.json` の内容が描画される。
///
/// `.failed` に遷移するのは、本命も予備も両方失敗した場合（例: バンドルの mock-columns.json が壊れている等）だけ。
final class FallbackColumnsRepository: ColumnsRepository {
    private let primary: any ColumnsRepository
    private let fallback: any ColumnsRepository

    init(primary: any ColumnsRepository, fallback: any ColumnsRepository) {
        self.primary = primary
        self.fallback = fallback
    }

    func fetchColumns() async throws -> [SavingColumn] {
        do {
            return try await primary.fetchColumns()
        } catch {
            return try await fallback.fetchColumns()
        }
    }

    func fetchColumn(id: String) async throws -> SavingColumn {
        do {
            return try await primary.fetchColumn(id: id)
        } catch {
            return try await fallback.fetchColumn(id: id)
        }
    }
}
