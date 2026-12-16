import Foundation
import UIKit
import Testing
@testable import MinimumKakeibo

/// `DefaultReceiptRepository` が TextRecognizer（DataSource）と
/// `ReceiptCandidateExtractor`（ドメイン）を正しく **合成** していることを検証する。
/// 実際の OCR（Vision）は Fake に差し替え、合成の責務だけを見るのが狙い。
@Suite("ReceiptRepository の合成")
struct ReceiptRepositoryTests {

    /// 認識済み文字行を事前に決めて返す Fake。
    private struct StubRecognizer: ReceiptTextRecognizer {
        let lines: [String]
        let shouldThrow: Bool
        func recognizeLines(in image: UIImage) async throws -> [String] {
            if shouldThrow { throw ReceiptOcrError.invalidImage }
            return lines
        }
    }

    /// 1x1 のダミー画像。実体は Repository を介さず DataSource が使うだけなので中身は何でもよい。
    private func dummyImage() -> UIImage {
        UIGraphicsBeginImageContext(CGSize(width: 1, height: 1))
        let img = UIGraphicsGetImageFromCurrentImageContext() ?? UIImage()
        UIGraphicsEndImageContext()
        return img
    }

    @Test("Recognizer が返した行を Extractor にそのまま渡し、候補が組み立てられる")
    func composes_recognizer_and_extractor() async throws {
        let stub = StubRecognizer(
            lines: [
                "みどり商店",
                "2027年4月3日",
                "小計 1,091円",
                "税込合計 1,200円",
                "お預り 2,000円",
                "お釣り 800円"
            ],
            shouldThrow: false
        )
        let repo = DefaultReceiptRepository(recognizer: stub)
        let candidate = try await repo.recognizeCandidate(in: dummyImage())

        // ReceiptCandidateExtractor と同じ結果が得られるはず
        #expect(candidate.shopName == "みどり商店")
        #expect(candidate.date == YearMonthDay(year: 2027, month: 4, day: 3))
        #expect(candidate.amount == 1200)
    }

    @Test("Recognizer が空配列を返した場合は全フィールド nil の ReceiptCandidate を返す")
    func returns_empty_candidate_when_no_lines() async throws {
        let stub = StubRecognizer(lines: [], shouldThrow: false)
        let repo = DefaultReceiptRepository(recognizer: stub)
        let candidate = try await repo.recognizeCandidate(in: dummyImage())
        #expect(candidate.shopName == nil)
        #expect(candidate.date == nil)
        #expect(candidate.amount == nil)
    }

    @Test("Recognizer のエラーは Repository を通じてそのまま伝搬される")
    func propagates_recognizer_error() async {
        let stub = StubRecognizer(lines: [], shouldThrow: true)
        let repo = DefaultReceiptRepository(recognizer: stub)
        await #expect(throws: ReceiptOcrError.self) {
            _ = try await repo.recognizeCandidate(in: dummyImage())
        }
    }
}
