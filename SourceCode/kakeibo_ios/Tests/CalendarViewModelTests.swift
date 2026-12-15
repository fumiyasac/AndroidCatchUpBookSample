import XCTest
@testable import MinimumKakeibo

/// カレンダー画面の日別集計と編集・削除の反映を検証する。
@MainActor
final class CalendarViewModelTests: XCTestCase {

    func test_4月を開くと3日分の日別集計が期待値に一致する() throws {
        let fixture = try TestCaseLoader.load()
        let repository = InMemoryLedgerRepository(seed: fixture.seedEntries.map { $0.toDomain() })
        let vm = CalendarViewModel(
            repository: repository,
            initialPeriod: MonthPeriod(year: 2027, month: 4)
        )
        vm.reload()
        let expected = fixture.cases.aprilCalendar.daySummaries
        XCTAssertEqual(vm.state.days.count, expected.count)
        for (actual, exp) in zip(vm.state.days, expected) {
            XCTAssertEqual(actual.date.description, exp.date)
            XCTAssertEqual(actual.incomeTotal, exp.incomeTotal)
            XCTAssertEqual(actual.expenseTotal, exp.expenseTotal)
            XCTAssertEqual(actual.entries.map(\.id), exp.entryIdsInDisplayOrder)
        }
    }

    func test_日別明細シート用のdayLedgerは明細がない日は0件を返す() throws {
        let fixture = try TestCaseLoader.load()
        let repository = InMemoryLedgerRepository(seed: fixture.seedEntries.map { $0.toDomain() })
        let vm = CalendarViewModel(
            repository: repository,
            initialPeriod: MonthPeriod(year: 2027, month: 4)
        )
        vm.reload()
        let empty = vm.dayLedger(for: YearMonthDay(year: 2027, month: 4, day: 15))
        XCTAssertEqual(empty.incomeTotal, 0)
        XCTAssertEqual(empty.expenseTotal, 0)
        XCTAssertTrue(empty.entries.isEmpty)

        let day3 = vm.dayLedger(for: YearMonthDay(year: 2027, month: 4, day: 3))
        XCTAssertEqual(day3.expenseTotal, fixture.cases.aprilDay3.expenseTotal)
        XCTAssertEqual(day3.entries.map(\.id), fixture.cases.aprilDay3.entryIdsInDisplayOrder)
    }

    func test_4月3日の交通費を削除するとカレンダー上の日別集計からも消える() throws {
        let fixture = try TestCaseLoader.load()
        let repository = InMemoryLedgerRepository(seed: fixture.seedEntries.map { $0.toDomain() })
        let vm = CalendarViewModel(
            repository: repository,
            initialPeriod: MonthPeriod(year: 2027, month: 4)
        )
        vm.reload()
        vm.delete(id: "E04")
        let day3 = vm.dayLedger(for: YearMonthDay(year: 2027, month: 4, day: 3))
        XCTAssertEqual(day3.expenseTotal, 1200) // E03 のみ残る
        XCTAssertEqual(day3.entries.map(\.id), ["E03"])
    }

    func test_6週分の日付グリッドは42マスで先頭が日曜になる() {
        let cells = CalendarView.gridCells(for: MonthPeriod(year: 2027, month: 4))
        XCTAssertEqual(cells.count, 42)
        // 2027年4月1日は木曜日。日曜始まりの先頭は 2027-03-28。
        XCTAssertEqual(cells.first?.description, "2027-03-28")
        XCTAssertTrue(cells.contains(YearMonthDay(year: 2027, month: 4, day: 1)))
        XCTAssertTrue(cells.contains(YearMonthDay(year: 2027, month: 4, day: 30)))
    }
}
