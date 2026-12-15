import XCTest
@testable import MinimumKakeibo

/// ledger-test-cases.json の共通入力・期待値を使って TOP 画面の集計と編集動作を検証する。
/// 同じ期待値を Android 側の単体テストでも参照する。
@MainActor
final class MonthlyLedgerViewModelTests: XCTestCase {

    func test_4月を開くと収入支出差額と4月3日の内訳が期待値に一致する() throws {
        let fixture = try TestCaseLoader.load()
        let repository = InMemoryLedgerRepository(seed: fixture.seedEntries.map { $0.toDomain() })
        let case4 = fixture.cases.aprilMonthlySummary

        let vm = MonthlyLedgerViewModel(
            repository: repository,
            initialPeriod: MonthPeriod(year: case4.year, month: case4.month)
        )
        vm.reload()

        let summary = try XCTUnwrap(vm.state.summary)
        XCTAssertEqual(summary.incomeTotal, case4.incomeTotal)
        XCTAssertEqual(summary.expenseTotal, case4.expenseTotal)
        XCTAssertEqual(summary.difference, case4.difference)
        XCTAssertEqual(summary.entryCount, case4.entryCount)
        XCTAssertEqual(summary.entries.map(\.id), case4.entryIdsInDisplayOrder)

        let day3 = fixture.cases.aprilDay3
        let day3Entries = summary.entries.filter { $0.date.description == day3.date }
        XCTAssertEqual(day3Entries.map(\.id), day3.entryIdsInDisplayOrder)
        XCTAssertEqual(day3Entries.reduce(Int64(0)) { $0 + $1.amount }, day3.expenseTotal)
    }

    func test_4月3日の交通費を600円に編集すると合計と差額が更新される() throws {
        let fixture = try TestCaseLoader.load()
        let repository = InMemoryLedgerRepository(seed: fixture.seedEntries.map { $0.toDomain() })
        let vm = MonthlyLedgerViewModel(
            repository: repository,
            initialPeriod: MonthPeriod(year: 2027, month: 4)
        )
        vm.reload()

        // E04 を 800 → 600 に編集
        let original = try XCTUnwrap(vm.state.summary?.entries.first { $0.id == "E04" })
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
        var summary = try XCTUnwrap(vm.state.summary)
        XCTAssertEqual(summary.expenseTotal, edit.aprilExpenseTotal)
        XCTAssertEqual(summary.difference, edit.aprilDifference)
        XCTAssertEqual(
            summary.entries.filter { $0.date.description == "2027-04-03" }.reduce(Int64(0)) { $0 + $1.amount },
            edit.day3ExpenseTotal
        )

        // さらに削除
        vm.delete(id: "E04")
        let del = fixture.cases.deleteTransport
        summary = try XCTUnwrap(vm.state.summary)
        XCTAssertEqual(summary.expenseTotal, del.aprilExpenseTotal)
        XCTAssertEqual(
            summary.entries.filter { $0.date.description == "2027-04-03" }.reduce(Int64(0)) { $0 + $1.amount },
            del.day3ExpenseTotal
        )
    }

    func test_月範囲は当月1日以上翌月1日未満で境界の明細が含まれる_除外される() throws {
        let fixture = try TestCaseLoader.load()
        let boundary = fixture.cases.monthBoundary
        let repository = InMemoryLedgerRepository(seed: fixture.seedEntries.map { $0.toDomain() })
        let vm = MonthlyLedgerViewModel(
            repository: repository,
            initialPeriod: MonthPeriod(year: boundary.year, month: boundary.month)
        )
        vm.reload()
        let ids = Set(try XCTUnwrap(vm.state.summary).entries.map(\.id))
        XCTAssertEqual(ids, Set(boundary.includedEntryIds))
        for excluded in boundary.excludedEntryIds { XCTAssertFalse(ids.contains(excluded)) }
    }

    func test_空の月は0件の集計を返す() throws {
        let fixture = try TestCaseLoader.load()
        let repository = InMemoryLedgerRepository(seed: fixture.seedEntries.map { $0.toDomain() })
        let vm = MonthlyLedgerViewModel(
            repository: repository,
            initialPeriod: MonthPeriod(year: 2027, month: 2)
        )
        vm.reload()
        let summary = try XCTUnwrap(vm.state.summary)
        XCTAssertEqual(summary.incomeTotal, 0)
        XCTAssertEqual(summary.expenseTotal, 0)
        XCTAssertTrue(summary.entries.isEmpty)
    }

    func test_金額バリデーションは共通テストの不正入力を全て弾く() throws {
        let fixture = try TestCaseLoader.load()
        // JSON の amountValidation は Codable 定義を付けていないので、固定リストでカバー
        let invalids = ["", "0", "-100", "1.5", "１２００", "abc", "10000000000"]
        for raw in invalids {
            switch LedgerAmountValidator.validate(raw) {
            case .success(let v): XCTFail("\(raw) は不正のはずだが \(v) として受理された")
            case .failure: break
            }
        }
        for raw in ["1", "100", "1200", "9999999999"] {
            switch LedgerAmountValidator.validate(raw) {
            case .success: break
            case .failure(let m): XCTFail("\(raw) は有効のはずだが拒否された: \(m)")
            }
        }
        _ = fixture // 未使用警告避け
    }
}
