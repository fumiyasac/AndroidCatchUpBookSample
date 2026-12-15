import XCTest
@testable import MinimumKakeibo

/// グラフ集計とCSV整形を共通テストデータで検証する。
@MainActor
final class ExpenseGraphAndCsvTests: XCTestCase {

    func test_4月のカテゴリ別支出は金額降順で期待値に一致する() throws {
        let fixture = try TestCaseLoader.load()
        let entries = fixture.seedEntries.map { $0.toDomain() }
        let breakdown = ExpenseGraphAggregator.breakdown(
            entries: entries,
            for: MonthPeriod(year: 2027, month: 4)
        )
        let expected = fixture.cases.aprilCategoryExpense
        XCTAssertEqual(breakdown.denominator, expected.denominator)
        XCTAssertEqual(breakdown.items.count, expected.items.count)
        for (actual, exp) in zip(breakdown.items, expected.items) {
            XCTAssertEqual(actual.categoryId, exp.categoryId)
            XCTAssertEqual(actual.label, exp.label)
            XCTAssertEqual(actual.amount, exp.amount)
            XCTAssertEqual(actual.ratioPercent, exp.ratio, accuracy: 0.0001)
        }
    }

    func test_支出0件の月はisEmptyでitemsも0件() throws {
        let fixture = try TestCaseLoader.load()
        let entries = fixture.seedEntries.map { $0.toDomain() }
        let breakdown = ExpenseGraphAggregator.breakdown(
            entries: entries,
            for: MonthPeriod(year: 2027, month: 2)
        )
        XCTAssertTrue(breakdown.isEmpty)
        XCTAssertTrue(breakdown.items.isEmpty)
    }

    func test_CSVエスケープは共通テストの4ケースに一致する() throws {
        XCTAssertEqual(ExpenseCsvFormatter.escape("八百屋"), "八百屋")
        XCTAssertEqual(ExpenseCsvFormatter.escape("カンマ,を含む"), "\"カンマ,を含む\"")
        XCTAssertEqual(ExpenseCsvFormatter.escape("\"引用\"を含む"), "\"\"\"引用\"\"を含む\"")
        XCTAssertEqual(ExpenseCsvFormatter.escape("改行\nを含む"), "\"改行\nを含む\"")
    }

    func test_4月CSVは3件_BOMとCRLF付きで期待順になる() throws {
        let fixture = try TestCaseLoader.load()
        let entries = fixture.seedEntries.map { $0.toDomain() }
        let data = ExpenseCsvFormatter.render(
            entries: entries,
            for: MonthPeriod(year: 2027, month: 4)
        )
        // BOM
        XCTAssertEqual(Array(data.prefix(3)), [0xEF, 0xBB, 0xBF])
        let body = String(data: data.dropFirst(3), encoding: .utf8) ?? ""
        let lines = body.components(separatedBy: "\r\n").filter { !$0.isEmpty }
        XCTAssertEqual(lines.count, 3)
        XCTAssertEqual(lines[0], "2027-04-03,食費,1200,八百屋")
        XCTAssertEqual(lines[1], "2027-04-03,交通費,800,往復")
        XCTAssertEqual(lines[2], "2027-04-30,食費,3000,月末の買い物")
        // 行末が CRLF で終わっていること（最後の行の後ろにも）
        XCTAssertTrue(body.hasSuffix("\r\n"))
        // ファイル名
        XCTAssertEqual(ExpenseCsvFormatter.filename(for: MonthPeriod(year: 2027, month: 4)), "expenses-2027-04.csv")
    }

    func test_PDFデータはゼロバイトでなくPDFシグネチャで始まる() throws {
        let fixture = try TestCaseLoader.load()
        let entries = fixture.seedEntries.map { $0.toDomain() }
        let period = MonthPeriod(year: 2027, month: 4)
        let breakdown = ExpenseGraphAggregator.breakdown(entries: entries, for: period)
        let pdf = ExpensePdfRenderer.render(breakdown: breakdown, entries: entries)
        XCTAssertGreaterThan(pdf.count, 500)
        XCTAssertEqual(Array(pdf.prefix(4)), [0x25, 0x50, 0x44, 0x46]) // %PDF
    }
}
