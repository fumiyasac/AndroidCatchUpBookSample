import Foundation
import SwiftData

/// SwiftData に対する**生の I/O だけ**を担う DataSource。
/// 取得では永続化モデル（`LedgerEntryModel`）を返し、ドメイン型 `LedgerEntry` への変換は上の Repository に委ねる。
/// 4 層 MVVM（View / ViewModel / Repository / DataSource）における最下層。
@MainActor
final class LedgerLocalDataSource {
    private let modelContext: ModelContext

    init(container: ModelContainer) {
        self.modelContext = ModelContext(container)
    }

    init(context: ModelContext) {
        self.modelContext = context
    }

    /// 全明細を日付昇順→ID昇順で取得（永続化モデルのまま）。
    func fetchAll() throws -> [LedgerEntryModel] {
        let descriptor = FetchDescriptor<LedgerEntryModel>(
            sortBy: [SortDescriptor(\.transactionDate, order: .forward),
                     SortDescriptor(\.id, order: .forward)]
        )
        return try modelContext.fetch(descriptor)
    }

    /// 指定月の明細を日付昇順→ID昇順で取得（永続化モデルのまま）。
    func fetchMonth(_ period: MonthPeriod) throws -> [LedgerEntryModel] {
        let start = period.startInclusive.toDate()
        let end = period.endExclusive.toDate()
        let descriptor = FetchDescriptor<LedgerEntryModel>(
            predicate: #Predicate { model in
                model.transactionDate >= start && model.transactionDate < end
            },
            sortBy: [SortDescriptor(\.transactionDate, order: .forward),
                     SortDescriptor(\.id, order: .forward)]
        )
        return try modelContext.fetch(descriptor)
    }

    /// ドメイン Entity を受け取って、新規なら insert、既存なら上書きする。
    /// ドメイン→永続化モデルの詰め替えは `LedgerEntryModel` の変換メソッドに委譲する。
    func upsert(from entry: LedgerEntry) throws {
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

    /// 指定 ID の明細を削除。存在しなければ何もしない。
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
