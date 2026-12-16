import Foundation
import UIKit
import Vision

/// 「画像 → 文字行」までを担う DataSource の境界。
/// 画像はサーバーへ送らず端末内のみで処理する。4 層 MVVM の最下層。
protocol ReceiptTextRecognizer {
    /// OCR 成功なら認識済み文字列の配列、失敗ならエラー。
    func recognizeLines(in image: UIImage) async throws -> [String]
}

/// Apple Vision による日本語 OCR。`VNRecognizeTextRequest` は accurate モードで日本語を指定する。
final class VisionTextRecognizer: ReceiptTextRecognizer {

    func recognizeLines(in image: UIImage) async throws -> [String] {
        guard let cgImage = image.cgImage else {
            throw ReceiptOcrError.invalidImage
        }
        return try await withCheckedThrowingContinuation { continuation in
            let request = VNRecognizeTextRequest { request, error in
                if let error {
                    continuation.resume(throwing: error)
                    return
                }
                guard let observations = request.results as? [VNRecognizedTextObservation] else {
                    continuation.resume(returning: [])
                    return
                }
                let lines = observations.compactMap { $0.topCandidates(1).first?.string }
                continuation.resume(returning: lines)
            }
            request.recognitionLanguages = ["ja-JP", "en-US"]
            request.recognitionLevel = .accurate
            request.usesLanguageCorrection = true

            let handler = VNImageRequestHandler(cgImage: cgImage, options: [:])
            do {
                try handler.perform([request])
            } catch {
                continuation.resume(throwing: error)
            }
        }
    }
}

enum ReceiptOcrError: Error, LocalizedError {
    case invalidImage
    var errorDescription: String? {
        switch self {
        case .invalidImage: return "画像の読み込みに失敗しました。"
        }
    }
}
