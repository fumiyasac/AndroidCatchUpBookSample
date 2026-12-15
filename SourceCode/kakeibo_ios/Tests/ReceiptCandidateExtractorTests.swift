import XCTest
@testable import MinimumKakeibo

final class ReceiptCandidateExtractorTests: XCTestCase {

    func test_共通テストのレシート6行から店名日付金額が期待値に一致する() throws {
        let fixture = try TestCaseLoader.load()
        let exp = fixture.cases.ocrReceiptParse
        let got = ReceiptCandidateExtractor.extract(from: exp.recognizedLines)
        XCTAssertEqual(got.shopName, exp.expectedShopName)
        XCTAssertEqual(got.date?.description, exp.expectedDate)
        XCTAssertEqual(got.amount, exp.expectedAmount)
        // 除外キーワードはドメイン定数と一致する
        XCTAssertEqual(ReceiptCandidateExtractor.excludedKeywords, exp.excludedKeywords)
    }

    func test_小計を含む行は合計候補から除外され_税込合計が優先される() {
        let lines = [
            "みどり商店",
            "2027年4月3日",
            "小計 1,091円",
            "税込合計 1,200円",
            "お預り 2,000円",
            "お釣り 800円"
        ]
        let c = ReceiptCandidateExtractor.extract(from: lines)
        XCTAssertEqual(c.amount, 1200)
        XCTAssertEqual(c.shopName, "みどり商店")
        XCTAssertEqual(c.date, YearMonthDay(year: 2027, month: 4, day: 3))
    }

    func test_税込合計が無ければ合計行から拾う_それも無ければ最初の円表記() {
        let caseA = ReceiptCandidateExtractor.extract(from: [
            "すーぱー緑", "2027/04/03", "合計 2,500円", "お預り 3,000円"
        ])
        XCTAssertEqual(caseA.amount, 2500)

        let caseB = ReceiptCandidateExtractor.extract(from: [
            "青空マート", "2027-04-03", "単品 500円", "単品 350円"
        ])
        XCTAssertEqual(caseB.amount, 500)
    }

    func test_日付が読めない時はnil_その他も読めなければnilで安全に落ちる() {
        let c = ReceiptCandidateExtractor.extract(from: [
            "", "   ", "判別不能なテキスト"
        ])
        XCTAssertNil(c.date)
        XCTAssertNil(c.amount)
        XCTAssertEqual(c.shopName, "判別不能なテキスト")
    }
}
