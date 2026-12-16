import Testing
@testable import MinimumKakeibo

@Suite("レシート候補抽出")
struct ReceiptCandidateExtractorTests {

    @Test("共通テストのレシート6行から店名日付金額が期待値に一致する")
    func fixture_lines_produce_expected_candidate() throws {
        let fixture = try TestCaseLoader.load()
        let exp = fixture.cases.ocrReceiptParse
        let got = ReceiptCandidateExtractor.extract(from: exp.recognizedLines)
        #expect(got.shopName == exp.expectedShopName)
        #expect(got.date?.description == exp.expectedDate)
        #expect(got.amount == exp.expectedAmount)
        // 除外キーワードはドメイン定数と一致する
        #expect(ReceiptCandidateExtractor.excludedKeywords == exp.excludedKeywords)
    }

    @Test("小計を含む行は合計候補から除外され_税込合計が優先される")
    func excluded_keywords_and_tax_included_total_priority() {
        let lines = [
            "みどり商店",
            "2027年4月3日",
            "小計 1,091円",
            "税込合計 1,200円",
            "お預り 2,000円",
            "お釣り 800円"
        ]
        let c = ReceiptCandidateExtractor.extract(from: lines)
        #expect(c.amount == 1200)
        #expect(c.shopName == "みどり商店")
        #expect(c.date == YearMonthDay(year: 2027, month: 4, day: 3))
    }

    @Test("税込合計が無ければ合計行から拾う_それも無ければ最初の円表記")
    func fallback_total_resolution() {
        let caseA = ReceiptCandidateExtractor.extract(from: [
            "すーぱー緑", "2027/04/03", "合計 2,500円", "お預り 3,000円"
        ])
        #expect(caseA.amount == 2500)

        let caseB = ReceiptCandidateExtractor.extract(from: [
            "青空マート", "2027-04-03", "単品 500円", "単品 350円"
        ])
        #expect(caseB.amount == 500)
    }

    @Test("日付が読めない時はnil_その他も読めなければnilで安全に落ちる")
    func returns_nil_when_nothing_recognized() {
        let c = ReceiptCandidateExtractor.extract(from: [
            "", "   ", "判別不能なテキスト"
        ])
        #expect(c.date == nil)
        #expect(c.amount == nil)
        #expect(c.shopName == "判別不能なテキスト")
    }
}
