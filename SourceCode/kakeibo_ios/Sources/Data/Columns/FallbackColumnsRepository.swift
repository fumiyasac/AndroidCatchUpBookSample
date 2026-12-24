import Foundation

/// 本命（`HttpColumnsRepository`）を試し、失敗したら予備（`BundledColumnsRepository`）へ
/// 切り替えるデコレータ。切り替えたことは、呼び出し元には伝えない。
///
/// サーバーに接続できない場合も、同梱した `mock-columns.json` の記事を一覧に表示できる。
/// 失敗の理由は区別しない。タスクの取り消しによるエラーでも、予備へ切り替える。
///
/// 予備は、読み込みに失敗すると空の配列を返す。そのため標準の構成では、両方失敗しても `.failed` ではなく `.empty` になる。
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
