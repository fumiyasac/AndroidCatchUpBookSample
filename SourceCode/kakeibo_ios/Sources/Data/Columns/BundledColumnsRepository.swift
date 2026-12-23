import Foundation

/// アプリにバンドルされた `mock-columns.json` を唯一のソースにする ColumnsRepository。
/// 実機で kakeibo_backend に到達できない場面で [`FallbackColumnsRepository`] の
/// 2 番手として呼ばれる。HTTP 側と形を揃えて `ColumnsSorter.sortedForDisplay` を通してから返す。
final class BundledColumnsRepository: ColumnsRepository {
    private let data: [SavingColumn]

    init(bundle: Bundle = .main) {
        guard let url = bundle.url(forResource: "mock-columns", withExtension: "json"),
              let bytes = try? Data(contentsOf: url),
              let parsed = try? JSONDecoder().decode([SavingColumn].self, from: bytes) else {
            self.data = []
            return
        }
        self.data = parsed
    }

    func fetchColumns() async throws -> [SavingColumn] {
        ColumnsSorter.sortedForDisplay(data)
    }

    func fetchColumn(id: String) async throws -> SavingColumn {
        guard let column = data.first(where: { $0.id == id }) else {
            throw ColumnsRepositoryError.notFound
        }
        return column
    }
}
