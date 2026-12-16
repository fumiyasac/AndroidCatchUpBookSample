import Foundation
import UIKit

/// レシート読み取りの Repository 層。
/// - DataSource（`ReceiptTextRecognizer`）で OCR して文字行を得る
/// - 共通ドメイン（`ReceiptCandidateExtractor`）で「文字行 → 候補」を抽出する
/// この 2 工程を合成して、View / ViewModel には「画像 → 候補」の 1 API だけを見せる。
protocol ReceiptRepository {
    func recognizeCandidate(in image: UIImage) async throws -> ReceiptCandidate
}

/// 本番実装。既定で `VisionTextRecognizer` を使う。
/// テストでは DataSource を差し替えて使うこともできる。
final class DefaultReceiptRepository: ReceiptRepository {
    private let recognizer: ReceiptTextRecognizer

    init(recognizer: ReceiptTextRecognizer = VisionTextRecognizer()) {
        self.recognizer = recognizer
    }

    func recognizeCandidate(in image: UIImage) async throws -> ReceiptCandidate {
        let lines = try await recognizer.recognizeLines(in: image)
        return ReceiptCandidateExtractor.extract(from: lines)
    }
}
