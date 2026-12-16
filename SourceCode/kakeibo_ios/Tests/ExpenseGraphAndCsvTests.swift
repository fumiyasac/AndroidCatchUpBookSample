import Foundation
import Testing
@testable import MinimumKakeibo

/// グラフ集計とCSV整形を共通テストデータで検証する。
@MainActor
@Suite("月別支出グラフとCSV/PDF")
struct ExpenseGraphAndCsvTests {

    @Test("4月のカテゴリ別支出は金額降順で期待値に一致する")
    func april_breakdown_matches_fixture() throws {
        let fixture = try TestCaseLoader.load()
        let entries = fixture.seedEntries.map { $0.toDomain() }
        let breakdown = ExpenseGraphAggregator.breakdown(
            entries: entries,
            for: MonthPeriod(year: 2027, month: 4)
        )
        let expected = fixture.cases.aprilCategoryExpense
        #expect(breakdown.denominator == expected.denominator)
        #expect(breakdown.items.count == expected.items.count)
        for (actual, exp) in zip(breakdown.items, expected.items) {
            #expect(actual.categoryId == exp.categoryId)
            #expect(actual.label == exp.label)
            #expect(actual.amount == exp.amount)
            #expect(abs(actual.ratioPercent - exp.ratio) < 0.0001)
        }
    }

    @Test("支出0件の月はisEmptyでitemsも0件")
    func empty_month_breakdown() throws {
        let fixture = try TestCaseLoader.load()
        let entries = fixture.seedEntries.map { $0.toDomain() }
        let breakdown = ExpenseGraphAggregator.breakdown(
            entries: entries,
            for: MonthPeriod(year: 2027, month: 2)
        )
        #expect(breakdown.isEmpty)
        #expect(breakdown.items.isEmpty)
    }

    @Test("CSVエスケープは共通テストの4ケースに一致する")
    func csv_escape_four_cases() {
        #expect(ExpenseCsvFormatter.escape("八百屋") == "八百屋")
        #expect(ExpenseCsvFormatter.escape("カンマ,を含む") == "\"カンマ,を含む\"")
        #expect(ExpenseCsvFormatter.escape("\"引用\"を含む") == "\"\"\"引用\"\"を含む\"")
        #expect(ExpenseCsvFormatter.escape("改行\nを含む") == "\"改行\nを含む\"")
    }

    @Test("4月CSVは3件_BOMとCRLF付きで期待順になる")
    func april_csv_bom_crlf_order() throws {
        let fixture = try TestCaseLoader.load()
        let entries = fixture.seedEntries.map { $0.toDomain() }
        let data = ExpenseCsvFormatter.render(
            entries: entries,
            for: MonthPeriod(year: 2027, month: 4)
        )
        // BOM
        #expect(Array(data.prefix(3)) == [0xEF, 0xBB, 0xBF])
        let body = String(data: data.dropFirst(3), encoding: .utf8) ?? ""
        let lines = body.components(separatedBy: "\r\n").filter { !$0.isEmpty }
        #expect(lines.count == 3)
        #expect(lines[0] == "2027-04-03,食費,1200,八百屋")
        #expect(lines[1] == "2027-04-03,交通費,800,往復")
        #expect(lines[2] == "2027-04-30,食費,3000,月末の買い物")
        // 行末が CRLF で終わっていること（最後の行の後ろにも）
        #expect(body.hasSuffix("\r\n"))
        // ファイル名
        #expect(ExpenseCsvFormatter.filename(for: MonthPeriod(year: 2027, month: 4)) == "expenses-2027-04.csv")
    }

    @Test("PDFデータはゼロバイトでなくPDFシグネチャで始まる")
    func pdf_data_starts_with_pdf_signature() throws {
        let fixture = try TestCaseLoader.load()
        let entries = fixture.seedEntries.map { $0.toDomain() }
        let period = MonthPeriod(year: 2027, month: 4)
        let breakdown = ExpenseGraphAggregator.breakdown(entries: entries, for: period)
        let pdf = ExpensePdfRenderer.render(breakdown: breakdown, entries: entries)
        #expect(pdf.count > 500)
        #expect(Array(pdf.prefix(4)) == [0x25, 0x50, 0x44, 0x46]) // %PDF
    }
}
