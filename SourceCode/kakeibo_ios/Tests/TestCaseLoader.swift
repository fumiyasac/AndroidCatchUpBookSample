import Foundation
@testable import MinimumKakeibo

/// ledger-test-cases.json を読み込むユーティリティ。
/// XcodeGen 側でこの JSON をテストバンドルのリソースとして取り込んでいる。
enum TestCaseLoader {
    struct Root: Decodable {
        let seedEntries: [SeedEntry]
        let cases: Cases
    }
    struct SeedEntry: Decodable {
        let id: String
        let date: String
        let kind: String
        let categoryId: Int
        let amount: Int64
        let memo: String

        func toDomain() -> LedgerEntry {
            LedgerEntry(
                id: id,
                date: YearMonthDay(isoString: date)!,
                kind: LedgerKind(rawValue: kind)!,
                categoryId: categoryId,
                amount: amount,
                memo: memo
            )
        }
    }
    struct Cases: Decodable {
        let aprilMonthlySummary: MonthSummaryExpectation
        let aprilDay3: DaySummaryExpectation
        let aprilCalendar: CalendarExpectation
        let aprilCategoryExpense: CategoryExpenseExpectation
        let editTransportTo600: EditExpectation
        let deleteTransport: DeleteExpectation
        let monthBoundary: MonthBoundaryExpectation
        let columnsOrder: ColumnsOrderExpectation
        let ocrReceiptParse: OcrExpectation
    }
    struct ColumnsOrderExpectation: Decodable {
        let expectedIdsInDisplayOrder: [String]
    }
    struct CalendarExpectation: Decodable {
        let year: Int
        let month: Int
        let daySummaries: [DaySummary]
        struct DaySummary: Decodable {
            let date: String
            let incomeTotal: Int64
            let expenseTotal: Int64
            let entryIdsInDisplayOrder: [String]
        }
    }
    struct MonthSummaryExpectation: Decodable {
        let year: Int
        let month: Int
        let incomeTotal: Int64
        let expenseTotal: Int64
        let difference: Int64
        let entryCount: Int
        let entryIdsInDisplayOrder: [String]
    }
    struct DaySummaryExpectation: Decodable {
        let date: String
        let expenseTotal: Int64
        let entryIdsInDisplayOrder: [String]
    }
    struct CategoryExpenseExpectation: Decodable {
        let denominator: Int64
        let items: [Item]
        struct Item: Decodable {
            let categoryId: Int
            let label: String
            let amount: Int64
            let ratio: Double
        }
    }
    struct EditExpectation: Decodable {
        let aprilExpenseTotal: Int64
        let aprilDifference: Int64
        let day3ExpenseTotal: Int64
    }
    struct DeleteExpectation: Decodable {
        let aprilExpenseTotal: Int64
        let day3ExpenseTotal: Int64
    }
    struct MonthBoundaryExpectation: Decodable {
        let year: Int
        let month: Int
        let includedEntryIds: [String]
        let excludedEntryIds: [String]
    }
    struct OcrExpectation: Decodable {
        let recognizedLines: [String]
        let expectedShopName: String
        let expectedDate: String
        let expectedAmount: Int64
        let excludedKeywords: [String]
    }

    static func load() throws -> Root {
        let bundle = Bundle(for: BundleToken.self)
        guard let url = bundle.url(forResource: "ledger-test-cases", withExtension: "json") else {
            throw NSError(domain: "TestCaseLoader", code: 1, userInfo: [
                NSLocalizedDescriptionKey: "ledger-test-cases.json がテストバンドルに含まれていません"
            ])
        }
        let data = try Data(contentsOf: url)
        return try JSONDecoder().decode(Root.self, from: data)
    }

    private final class BundleToken {}
}
