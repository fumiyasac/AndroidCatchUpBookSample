import Testing
@testable import MinimumKakeibo

/// ledger-test-cases.json の共通入力・期待値を使って TOP 画面の集計と編集動作を検証する。
/// 同じ期待値を Android 側の単体テストでも参照する。
@MainActor
@Suite("月別TOPの集計")
struct MonthlyLedgerViewModelTests {

    @Test("4月を開くと収入支出差額と4月3日の内訳が期待値に一致する")
    func april_summary_matches_fixture() throws {
        let fixture = try TestCaseLoader.load()
        let repository = InMemoryLedgerRepository(seed: fixture.seedEntries.map { $0.toDomain() })
        let case4 = fixture.cases.aprilMonthlySummary

        let vm = MonthlyLedgerViewModel(
            repository: repository,
            initialPeriod: MonthPeriod(year: case4.year, month: case4.month)
        )
        vm.reload()

        let summary = try #require(vm.state.summary)
        #expect(summary.incomeTotal == case4.incomeTotal)
        #expect(summary.expenseTotal == case4.expenseTotal)
        #expect(summary.difference == case4.difference)
        #expect(summary.entryCount == case4.entryCount)
        #expect(summary.entries.map(\.id) == case4.entryIdsInDisplayOrder)

        let day3 = fixture.cases.aprilDay3
        let day3Entries = summary.entries.filter { $0.date.description == day3.date }
        #expect(day3Entries.map(\.id) == day3.entryIdsInDisplayOrder)
        #expect(day3Entries.reduce(Int64(0)) { $0 + $1.amount } == day3.expenseTotal)
    }

    @Test("4月3日の交通費を600円に編集すると合計と差額が更新され_削除でさらに減る")
    func edit_then_delete_updates_totals() throws {
        let fixture = try TestCaseLoader.load()
        let repository = InMemoryLedgerRepository(seed: fixture.seedEntries.map { $0.toDomain() })
        let vm = MonthlyLedgerViewModel(
            repository: repository,
            initialPeriod: MonthPeriod(year: 2027, month: 4)
        )
        vm.reload()

        // E04 を 800 → 600 に編集
        let original = try #require(vm.state.summary?.entries.first { $0.id == "E04" })
        let edited = LedgerEntry(
            id: original.id,
            date: original.date,
            kind: original.kind,
            categoryId: original.categoryId,
            amount: 600,
            memo: original.memo
        )
        vm.save(edited)

        let edit = fixture.cases.editTransportTo600
        var summary = try #require(vm.state.summary)
        #expect(summary.expenseTotal == edit.aprilExpenseTotal)
        #expect(summary.difference == edit.aprilDifference)
        #expect(
            summary.entries.filter { $0.date.description == "2027-04-03" }.reduce(Int64(0)) { $0 + $1.amount }
            == edit.day3ExpenseTotal
        )

        // さらに削除
        vm.delete(id: "E04")
        let del = fixture.cases.deleteTransport
        summary = try #require(vm.state.summary)
        #expect(summary.expenseTotal == del.aprilExpenseTotal)
        #expect(
            summary.entries.filter { $0.date.description == "2027-04-03" }.reduce(Int64(0)) { $0 + $1.amount }
            == del.day3ExpenseTotal
        )
    }

    @Test("月範囲は当月1日以上翌月1日未満で境界の明細が含まれる_除外される")
    func month_boundary_inclusive_exclusive() throws {
        let fixture = try TestCaseLoader.load()
        let boundary = fixture.cases.monthBoundary
        let repository = InMemoryLedgerRepository(seed: fixture.seedEntries.map { $0.toDomain() })
        let vm = MonthlyLedgerViewModel(
            repository: repository,
            initialPeriod: MonthPeriod(year: boundary.year, month: boundary.month)
        )
        vm.reload()
        let ids = Set(try #require(vm.state.summary).entries.map(\.id))
        #expect(ids == Set(boundary.includedEntryIds))
        for excluded in boundary.excludedEntryIds {
            #expect(!ids.contains(excluded))
        }
    }

    @Test("空の月は0件の集計を返す")
    func empty_month_returns_zero() throws {
        _ = try TestCaseLoader.load() // 共通JSONが読める前提の担保
        let repository = InMemoryLedgerRepository()
        let vm = MonthlyLedgerViewModel(
            repository: repository,
            initialPeriod: MonthPeriod(year: 2027, month: 2)
        )
        vm.reload()
        let summary = try #require(vm.state.summary)
        #expect(summary.incomeTotal == 0)
        #expect(summary.expenseTotal == 0)
        #expect(summary.entries.isEmpty)
    }

    @Test("金額バリデーションは共通テストの不正入力を全て弾く")
    func amount_validation_rejects_invalid() {
        let invalids = ["", "0", "-100", "1.5", "１２００", "abc", "10000000000"]
        for raw in invalids {
            switch LedgerAmountValidator.validate(raw) {
            case .success(let v): Issue.record("\(raw) は不正のはずだが \(v) として受理された")
            case .failure: break
            }
        }
        for raw in ["1", "100", "1200", "9999999999"] {
            switch LedgerAmountValidator.validate(raw) {
            case .success: break
            case .failure(let m): Issue.record("\(raw) は有効のはずだが拒否された: \(m)")
            }
        }
    }
}
