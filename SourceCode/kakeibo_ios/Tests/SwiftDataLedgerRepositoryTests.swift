import Foundation
import SwiftData
import Testing
@testable import MinimumKakeibo

/// SwiftDataLedgerRepository を in-memory `ModelContainer` と組み合わせて、
/// **DataSource → Repository → ドメイン Entity** の往復が正しく動くかを統合的に検証する。
/// - ViewModel テスト（InMemory 実装）ではカバーできない永続化モデル ↔ ドメイン Entity の変換を見る
/// - 書籍サンプルとしても「SwiftData の実動作をユニットテストで触る方法」の例になる
@MainActor
@Suite("SwiftDataLedgerRepository の永続化往復")
struct SwiftDataLedgerRepositoryTests {

    /// 各テストの先頭で呼ぶ：in-memory の `ModelContainer` → DataSource → Repository を組み立てる。
    private func makeRepository() throws -> SwiftDataLedgerRepository {
        let config = ModelConfiguration(isStoredInMemoryOnly: true)
        let container = try ModelContainer(for: LedgerEntryModel.self, configurations: config)
        return SwiftDataLedgerRepository(dataSource: LedgerLocalDataSource(container: container))
    }

    @Test("upsert → loadAll の往復で LedgerEntry 値が完全一致する")
    func upsert_then_load_roundtrip() throws {
        let repo = try makeRepository()
        let entry = LedgerEntry(
            id: "E-roundtrip-01",
            date: YearMonthDay(year: 2027, month: 4, day: 3),
            kind: .expense,
            categoryId: 11,
            amount: 1200,
            memo: "八百屋"
        )
        try repo.upsert(entry)

        let all = try repo.loadAll()
        let loaded = try #require(all.first { $0.id == entry.id })
        #expect(loaded.date == entry.date)
        #expect(loaded.kind == entry.kind)
        #expect(loaded.categoryId == entry.categoryId)
        #expect(loaded.amount == entry.amount)
        #expect(loaded.memo == entry.memo)
    }

    @Test("同じ id で upsert すると件数は増えず、金額だけ上書きされる")
    func upsert_with_same_id_updates_in_place() throws {
        let repo = try makeRepository()
        let base = LedgerEntry(
            id: "E-update-01",
            date: YearMonthDay(year: 2027, month: 4, day: 3),
            kind: .expense,
            categoryId: 12,
            amount: 800,
            memo: "往復"
        )
        try repo.upsert(base)
        let updated = LedgerEntry(
            id: base.id,
            date: base.date,
            kind: base.kind,
            categoryId: base.categoryId,
            amount: 600,
            memo: base.memo
        )
        try repo.upsert(updated)

        let all = try repo.loadAll()
        #expect(all.count == 1)
        #expect(all.first?.amount == 600)
    }

    @Test("loadMonth は当月1日以上翌月1日未満の明細だけを返す")
    func load_month_boundary() throws {
        let repo = try makeRepository()
        let seed: [LedgerEntry] = [
            .init(id: "E-prev",  date: YearMonthDay(year: 2027, month: 3, day: 31), kind: .expense, categoryId: 13, amount:  900, memo: "前月"),
            .init(id: "E-start", date: YearMonthDay(year: 2027, month: 4, day:  1), kind: .income,  categoryId:  1, amount: 1000, memo: "初日"),
            .init(id: "E-end",   date: YearMonthDay(year: 2027, month: 4, day: 30), kind: .expense, categoryId: 11, amount: 3000, memo: "月末"),
            .init(id: "E-next",  date: YearMonthDay(year: 2027, month: 5, day:  1), kind: .expense, categoryId: 11, amount:  600, memo: "翌月")
        ]
        for e in seed { try repo.upsert(e) }

        let april = try repo.loadMonth(MonthPeriod(year: 2027, month: 4))
        #expect(april.map(\.id) == ["E-start", "E-end"]) // 日付昇順→ID昇順
    }

    @Test("delete は該当 id の明細を取り除き、他は残す")
    func delete_removes_only_matching_id() throws {
        let repo = try makeRepository()
        let a = LedgerEntry(id: "E-A", date: YearMonthDay(year: 2027, month: 4, day: 3), kind: .expense, categoryId: 11, amount: 1200, memo: "A")
        let b = LedgerEntry(id: "E-B", date: YearMonthDay(year: 2027, month: 4, day: 3), kind: .expense, categoryId: 12, amount:  800, memo: "B")
        try repo.upsert(a)
        try repo.upsert(b)

        try repo.delete(id: "E-A")

        let all = try repo.loadAll()
        #expect(all.map(\.id) == ["E-B"])
    }
}
