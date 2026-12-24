import Foundation

/// アプリに同梱した `mock-columns.json` を読み込む ColumnsRepository。読み込めない場合は空の配列を返す。
/// サーバーに接続できないとき、`FallbackColumnsRepository` の予備として呼ばれる。
/// HTTP 側と同じく、`ColumnsSorter.sortedForDisplay` で並べ替えてから返す。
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
