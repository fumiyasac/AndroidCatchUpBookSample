import Foundation

/// コラム API への**生の HTTP アクセスだけ**を担う DataSource。
/// エンドポイントの組み立て・レスポンスの decode・HTTP ステータスの判定に閉じ、
/// 並び替えなどの表示ルールは上位の Repository に委ねる。
final class ColumnsHttpDataSource: Sendable {
    let baseURL: URL
    let session: URLSession
    private let decoder: JSONDecoder

    /// backend が立っていない実機でもフォールバックが素早く走るよう、
    /// 既定で短めのタイムアウトを持たせる。
    static func makeDefaultSession(timeout: TimeInterval = 3) -> URLSession {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = timeout
        config.timeoutIntervalForResource = timeout
        config.waitsForConnectivity = false
        return URLSession(configuration: config)
    }

    init(
        baseURL: URL = URL(string: "http://127.0.0.1:3000")!,
        session: URLSession? = nil
    ) {
        self.baseURL = baseURL
        self.session = session ?? Self.makeDefaultSession()
        self.decoder = JSONDecoder()
    }

    func fetchAll() async throws -> [SavingColumn] {
        let url = baseURL.appendingPathComponent("columns")
        let (data, response) = try await session.data(from: url)
        try ensureOk(response: response)
        return try decoder.decode([SavingColumn].self, from: data)
    }

    func fetchOne(id: String) async throws -> SavingColumn {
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
