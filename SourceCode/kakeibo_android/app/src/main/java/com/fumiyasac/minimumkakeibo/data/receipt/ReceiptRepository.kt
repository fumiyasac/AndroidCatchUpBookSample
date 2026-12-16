package com.fumiyasac.minimumkakeibo.data.receipt

import android.content.Context
import android.net.Uri
import com.fumiyasac.minimumkakeibo.domain.receipt.ReceiptCandidate
import com.fumiyasac.minimumkakeibo.domain.receipt.ReceiptCandidateExtractor

/**
 * レシート読み取りの Repository 層。
 * - DataSource（[ReceiptTextRecognizer]）で OCR → 文字行
 * - 共通ドメイン（[ReceiptCandidateExtractor]）で文字行 → 候補
 * を合成し、View / ViewModel には「画像 → 候補」の 1 API だけを見せる。
 */
interface ReceiptRepository {
    suspend fun recognizeCandidate(context: Context, image: Uri): ReceiptCandidate
}

/** 本番実装。既定で `MlKitTextRecognizer` を使う。テストでは DataSource を差し替え可能。 */
class DefaultReceiptRepository(
    private val recognizer: ReceiptTextRecognizer = MlKitTextRecognizer()
) : ReceiptRepository {
    override suspend fun recognizeCandidate(context: Context, image: Uri): ReceiptCandidate {
        val lines = recognizer.recognizeLines(context, image)
        return ReceiptCandidateExtractor.extract(lines)
    }
}
