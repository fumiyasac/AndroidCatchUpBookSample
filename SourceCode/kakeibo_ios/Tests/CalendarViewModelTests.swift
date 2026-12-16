import Testing
@testable import MinimumKakeibo

/// カレンダー画面の日別集計と編集・削除の反映を検証する。
@MainActor
@Suite("月別家計簿カレンダー")
struct CalendarViewModelTests {

    @Test("4月を開くと3日分の日別集計が期待値に一致する")
    func april_day_summaries_match_fixture() throws {
        let fixture = try TestCaseLoader.load()
        let repository = InMemoryLedgerRepository(seed: fixture.seedEntries.map { $0.toDomain() })
        let vm = CalendarViewModel(
            repository: repository,
            initialPeriod: MonthPeriod(year: 2027, month: 4)
        )
        vm.reload()
        let expected = fixture.cases.aprilCalendar.daySummaries
        #expect(vm.state.days.count == expected.count)
        for (actual, exp) in zip(vm.state.days, expected) {
            #expect(actual.date.description == exp.date)
            #expect(actual.incomeTotal == exp.incomeTotal)
            #expect(actual.expenseTotal == exp.expenseTotal)
            #expect(actual.entries.map(\.id) == exp.entryIdsInDisplayOrder)
        }
    }

    @Test("日別明細シート用のdayLedgerは明細がない日は0件を返す")
    func day_ledger_zero_when_no_entries() throws {
        let fixture = try TestCaseLoader.load()
        let repository = InMemoryLedgerRepository(seed: fixture.seedEntries.map { $0.toDomain() })
        let vm = CalendarViewModel(
            repository: repository,
            initialPeriod: MonthPeriod(year: 2027, month: 4)
        )
        vm.reload()
        let empty = vm.dayLedger(for: YearMonthDay(year: 2027, month: 4, day: 15))
        #expect(empty.incomeTotal == 0)
        #expect(empty.expenseTotal == 0)
        #expect(empty.entries.isEmpty)

        let day3 = vm.dayLedger(for: YearMonthDay(year: 2027, month: 4, day: 3))
        #expect(day3.expenseTotal == fixture.cases.aprilDay3.expenseTotal)
        #expect(day3.entries.map(\.id) == fixture.cases.aprilDay3.entryIdsInDisplayOrder)
    }

    @Test("4月3日の交通費を削除するとカレンダー上の日別集計からも消える")
    func delete_transport_removes_from_calendar() throws {
        let fixture = try TestCaseLoader.load()
        let repository = InMemoryLedgerRepository(seed: fixture.seedEntries.map { $0.toDomain() })
        let vm = CalendarViewModel(
            repository: repository,
            initialPeriod: MonthPeriod(year: 2027, month: 4)
        )
        vm.reload()
        vm.delete(id: "E04")
        let day3 = vm.dayLedger(for: YearMonthDay(year: 2027, month: 4, day: 3))
        #expect(day3.expenseTotal == 1200) // E03 のみ残る
        #expect(day3.entries.map(\.id) == ["E03"])
    }

    @Test("6週分の日付グリッドは42マスで先頭が日曜になる")
    func grid_cells_42_sunday_first() {
        let cells = CalendarView.gridCells(for: MonthPeriod(year: 2027, month: 4))
        #expect(cells.count == 42)
        // 2027年4月1日は木曜日。日曜始まりの先頭は 2027-03-28。
        #expect(cells.first?.description == "2027-03-28")
        #expect(cells.contains(YearMonthDay(year: 2027, month: 4, day: 1)))
        #expect(cells.contains(YearMonthDay(year: 2027, month: 4, day: 30)))
    }
}
