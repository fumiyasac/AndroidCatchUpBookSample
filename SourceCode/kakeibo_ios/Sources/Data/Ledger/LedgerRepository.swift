import Foundation
import SwiftData
import SwiftUI

/// 明細の永続化アクセスを抽象化する protocol。
/// ViewModel はこの protocol に依存し、テストでは InMemory 実装に差し替える。
@MainActor
protocol LedgerRepository: AnyObject {
    /// 全明細（主に単体テスト・CSV・PDF 用）。
    func loadAll() throws -> [LedgerEntry]

    /// 指定月の明細を日付昇順→ID昇順で取得。
    func loadMonth(_ period: MonthPeriod) throws -> [LedgerEntry]

    /// 新規登録または上書き更新（id 一致なら更新）。
    func upsert(_ entry: LedgerEntry) throws

    /// 削除。
    func delete(id: String) throws
}

/// SwiftData を使った本番実装。
@MainActor
final class SwiftDataLedgerRepository: LedgerRepository {
    private let modelContext: ModelContext

    init(container: ModelContainer) {
        self.modelContext = ModelContext(container)
    }

    init(context: ModelContext) {
        self.modelContext = context
    }

    func loadAll() throws -> [LedgerEntry] {
        let descriptor = FetchDescriptor<LedgerEntryModel>(
            sortBy: [SortDescriptor(\.transactionDate, order: .forward),
                     SortDescriptor(\.id, order: .forward)]
        )
        return try modelContext.fetch(descriptor).map { $0.toDomain() }
    }

    func loadMonth(_ period: MonthPeriod) throws -> [LedgerEntry] {
        let start = period.startInclusive.toDate()
        let end = period.endExclusive.toDate()
        let descriptor = FetchDescriptor<LedgerEntryModel>(
            predicate: #Predicate { model in
                model.transactionDate >= start && model.transactionDate < end
            },
            sortBy: [SortDescriptor(\.transactionDate, order: .forward),
                     SortDescriptor(\.id, order: .forward)]
        )
        return try modelContext.fetch(descriptor).map { $0.toDomain() }
    }

    func upsert(_ entry: LedgerEntry) throws {
        let id = entry.id
        let descriptor = FetchDescriptor<LedgerEntryModel>(
            predicate: #Predicate { $0.id == id }
        )
        if let existing = try modelContext.fetch(descriptor).first {
            existing.apply(entry)
        } else {
            modelContext.insert(LedgerEntryModel.fromDomain(entry))
        }
        try modelContext.save()
    }

    func delete(id: String) throws {
        let targetId = id
        let descriptor = FetchDescriptor<LedgerEntryModel>(
            predicate: #Predicate { $0.id == targetId }
        )
        for model in try modelContext.fetch(descriptor) {
            modelContext.delete(model)
        }
        try modelContext.save()
    }
}

/// オンメモリ実装。単体テストとプレビュー用。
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

    func upsert(_ entry: LedgerEntry) throws { storage[entry.id] = entry }

    func delete(id: String) throws { storage.removeValue(forKey: id) }
}

/// SwiftUI の Environment 経由で ViewModel に注入する。
private struct LedgerRepositoryKey: EnvironmentKey {
    @MainActor static var defaultValue: (any LedgerRepository)? { nil }
}

extension EnvironmentValues {
    var ledgerRepository: (any LedgerRepository)? {
        get { self[LedgerRepositoryKey.self] }
        set { self[LedgerRepositoryKey.self] = newValue }
    }
}
