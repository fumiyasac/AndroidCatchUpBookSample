import Foundation

/// コラムAPI のクライアント抽象。ViewModel はこの protocol に依存し、テストでは Fake を差し替える。
protocol ColumnsRepository: Sendable {
    func fetchColumns() async throws -> [SavingColumn]
    func fetchColumn(id: String) async throws -> SavingColumn
}

/// URLSession を使った本番実装。
/// - iOS Simulator から kakeibo_backend に当てるベースURL（ `http://127.0.0.1:3000` ）が既定。
/// - 実機からは開発機の LAN IP に差し替えること。
final class HttpColumnsRepository: ColumnsRepository {
    private let baseURL: URL
    private let session: URLSession
    private let decoder: JSONDecoder

    init(
        baseURL: URL = URL(string: "http://127.0.0.1:3000")!,
        session: URLSession = .shared
    ) {
        self.baseURL = baseURL
        self.session = session
        self.decoder = JSONDecoder()
    }

    func fetchColumns() async throws -> [SavingColumn] {
        let url = baseURL.appendingPathComponent("columns")
        let (data, response) = try await session.data(from: url)
        try ensureOk(response: response)
        return try decoder.decode([SavingColumn].self, from: data)
    }

    func fetchColumn(id: String) async throws -> SavingColumn {
        let url = baseURL.appendingPathComponent("columns").appendingPathComponent(id)
        let (data, response) = try await session.data(from: url)
        try ensureOk(response: response)
        return try decoder.decode(SavingColumn.self, from: data)
    }

    private func ensureOk(response: URLResponse) throws {
        guard let http = response as? HTTPURLResponse else {
            throw ColumnsRepositoryError.transport
        }
        switch http.statusCode {
        case 200..<300: return
        case 404:       throw ColumnsRepositoryError.notFound
        default:        throw ColumnsRepositoryError.httpStatus(http.statusCode)
        }
    }
}

enum ColumnsRepositoryError: Error, LocalizedError {
    case notFound
    case httpStatus(Int)
    case transport

    var errorDescription: String? {
        switch self {
        case .notFound:         return "記事が見つかりませんでした。"
        case .httpStatus(let s): return "APIがエラーを返しました（HTTP \(s)）。"
        case .transport:        return "通信に失敗しました。接続先を確認してください。"
        }
    }
}

/// テスト・プレビュー用の差し替え実装。
struct FakeColumnsRepository: ColumnsRepository {
    let fetchAll: @Sendable () async throws -> [SavingColumn]
    let fetchOne: @Sendable (String) async throws -> SavingColumn

    func fetchColumns() async throws -> [SavingColumn] { try await fetchAll() }
    func fetchColumn(id: String) async throws -> SavingColumn { try await fetchOne(id) }
}
