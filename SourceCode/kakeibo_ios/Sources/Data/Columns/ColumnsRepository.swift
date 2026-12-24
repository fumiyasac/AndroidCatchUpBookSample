import Foundation
import SwiftUI

/// コラム Repository の抽象。
/// 4 層 MVVM の Repository 層：ViewModel はこの protocol にのみ依存し、
/// テストでは Fake Repository に差し替える。
protocol ColumnsRepository: Sendable {
    func fetchColumns() async throws -> [SavingColumn]
    func fetchColumn(id: String) async throws -> SavingColumn
}

/// 本番実装。`ColumnsHttpDataSource`（HTTP 層）から受け取った `SavingColumn` の一覧を、
/// `ColumnsSorter` で並べ替えて返す。
/// `SavingColumn` は DTO とドメイン型を兼ねるため、型の変換は行わない。
final class HttpColumnsRepository: ColumnsRepository {
    private let dataSource: ColumnsHttpDataSource

    init(dataSource: ColumnsHttpDataSource) {
        self.dataSource = dataSource
    }

    /// ベース URL だけ渡したい時のショートカット（App init で使う）。
    convenience init(baseURL: URL) {
        self.init(dataSource: ColumnsHttpDataSource(baseURL: baseURL))
    }

    func fetchColumns() async throws -> [SavingColumn] {
        let fetched = try await dataSource.fetchAll()
        return ColumnsSorter.sortedForDisplay(fetched)
    }

    func fetchColumn(id: String) async throws -> SavingColumn {
        try await dataSource.fetchOne(id: id)
    }
}

/// SwiftUI の Environment 経由で View に渡す。View が ViewModel を生成するときに引き渡す。
private struct ColumnsRepositoryKey: EnvironmentKey {
    @MainActor static var defaultValue: (any ColumnsRepository)? { nil }
}

extension EnvironmentValues {
    var columnsRepository: (any ColumnsRepository)? {
        get { self[ColumnsRepositoryKey.self] }
        set { self[ColumnsRepositoryKey.self] = newValue }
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

/// 単体テスト用の差し替え実装（Repository 層で差し替える）。
struct FakeColumnsRepository: ColumnsRepository {
    let fetchAll: @Sendable () async throws -> [SavingColumn]
    let fetchOne: @Sendable (String) async throws -> SavingColumn

    func fetchColumns() async throws -> [SavingColumn] { try await fetchAll() }
    func fetchColumn(id: String) async throws -> SavingColumn { try await fetchOne(id) }
}
