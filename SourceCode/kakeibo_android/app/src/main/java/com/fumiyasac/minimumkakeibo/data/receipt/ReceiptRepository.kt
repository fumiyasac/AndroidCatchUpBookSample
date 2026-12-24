package com.fumiyasac.minimumkakeibo.data.receipt

import android.net.Uri
import com.fumiyasac.minimumkakeibo.domain.receipt.ReceiptCandidate
import com.fumiyasac.minimumkakeibo.domain.receipt.ReceiptCandidateExtractor

/**
 * レシート読み取りの Repository 層。
 * - DataSource（[ReceiptTextRecognizer]）で OCR → 文字行
 * - 共通ドメイン（[ReceiptCandidateExtractor]）で文字行 → 候補
 * を合成し、View / ViewModel には「画像 → 候補」の 1 API だけを見せる。
 *
 * 引数は `Uri` だけで Context を取らない。
 * Context は DataSource の実装クラスに閉じ込めてある（[MlKitTextRecognizer]）。
 */
interface ReceiptRepository {
    suspend fun recognizeCandidate(image: Uri): ReceiptCandidate
}

/** 本番実装。`DefaultAppContainer` が `MlKitTextRecognizer` を渡す。テストでは Fake に差し替える。 */
class DefaultReceiptRepository(
    private val recognizer: ReceiptTextRecognizer
) : ReceiptRepository {
    override suspend fun recognizeCandidate(image: Uri): ReceiptCandidate {
        val lines = recognizer.recognizeLines(image)
        return ReceiptCandidateExtractor.extract(lines)
    }
}
