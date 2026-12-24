import Foundation
import SwiftData
import SwiftUI

/// 明細の永続化アクセスを抽象化する protocol。
/// 4 層 MVVM の **Repository** 層。ViewModel はこの protocol にしか依存しない。
/// 永続化モデル（`LedgerEntryModel`）やフレームワーク型を ViewModel に見せない「翻訳者」の役割を担う。
@MainActor
protocol LedgerRepository: AnyObject {
    /// 全明細を日付昇順→ID昇順で取得。画面からは使わず、単体テストで使う。
    func loadAll() throws -> [LedgerEntry]

    /// 指定月の明細を日付昇順→ID昇順で取得。
    func loadMonth(_ period: MonthPeriod) throws -> [LedgerEntry]

    /// 新規登録または上書き更新（id 一致なら更新）。
    func upsert(_ entry: LedgerEntry) throws

    /// 削除。
    func delete(id: String) throws
}

extension Notification.Name {
    /// 明細 (`LedgerEntry`) が追加・更新・削除されたことを示す通知。
    /// 各タブの View / ViewModel はこの通知を購読して自分の月を reload することで、
    /// TOP で編集した結果がカレンダー・グラフにも即時反映される。
    static let ledgerDidChange = Notification.Name("com.fumiyasac.minimumkakeibo.ledgerDidChange")
}

/// SwiftData を使った本番実装。`LedgerLocalDataSource` に I/O を委譲し、
/// 永続化モデル→ドメイン Entity の変換と、変更通知（`ledgerDidChange`）の送信をここで行う。
@MainActor
final class SwiftDataLedgerRepository: LedgerRepository {
    private let dataSource: LedgerLocalDataSource

    init(dataSource: LedgerLocalDataSource) {
        self.dataSource = dataSource
    }

    /// `ModelContainer` から DataSource ごと生成するショートカット（App init で使う）。
    convenience init(container: ModelContainer) {
        self.init(dataSource: LedgerLocalDataSource(container: container))
    }

    func loadAll() throws -> [LedgerEntry] {
        try dataSource.fetchAll().map { $0.toDomain() }
    }

    func loadMonth(_ period: MonthPeriod) throws -> [LedgerEntry] {
        try dataSource.fetchMonth(period).map { $0.toDomain() }
    }

    func upsert(_ entry: LedgerEntry) throws {
        try dataSource.upsert(from: entry)
        NotificationCenter.default.post(name: .ledgerDidChange, object: self)
    }

    func delete(id: String) throws {
        try dataSource.delete(id: id)
        NotificationCenter.default.post(name: .ledgerDidChange, object: self)
    }
}

/// オンメモリ実装。単体テスト用の Fake Repository。
/// 実際の DB を使わない代わりに、Repository 層そのものを差し替える形で ViewModel をテストする。
@MainActor
final class InMemoryLedgerRepository: LedgerRepository {
    private var storage: [String: LedgerEntry] = [:]

    init(seed: [LedgerEntry] = []) {
        for e in seed { storage[e.id] = e }
    }

    func loadAll() throws -> [LedgerEntry] {
        storage.values.sorted { lhs, rhs in
            if lhs.date != rhs.date { return lhs.date < rhs.date }
            return lhs.id < rhs.id
        }
    }

    func loadMonth(_ period: MonthPeriod) throws -> [LedgerEntry] {
        try loadAll().filter { period.contains($0.date) }
    }

    func upsert(_ entry: LedgerEntry) throws {
        storage[entry.id] = entry
        NotificationCenter.default.post(name: .ledgerDidChange, object: self)
    }

    func delete(id: String) throws {
        storage.removeValue(forKey: id)
        NotificationCenter.default.post(name: .ledgerDidChange, object: self)
    }
}

/// SwiftUI の Environment 経由で View に渡す。View が ViewModel を生成するときに引き渡す。
private struct LedgerRepositoryKey: EnvironmentKey {
    @MainActor static var defaultValue: (any LedgerRepository)? { nil }
}

extension EnvironmentValues {
    var ledgerRepository: (any LedgerRepository)? {
        get { self[LedgerRepositoryKey.self] }
        set { self[LedgerRepositoryKey.self] = newValue }
    }
}
