package com.fumiyasac.minimumkakeibo.data.receipt

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import kotlinx.coroutines.tasks.await

/**
 * 画像 → 文字行 までを担う境界。Extractor には渡す前の文字列を返す。
 * 画像はサーバーへ送らず端末内のみで処理する（ML Kit on-device, 日本語モデル同梱版）。
 */
interface ReceiptOcr {
    suspend fun recognizeLines(context: Context, image: Uri): List<String>
}

class MlKitReceiptOcr : ReceiptOcr {
    override suspend fun recognizeLines(context: Context, image: Uri): List<String> {
        val input = InputImage.fromFilePath(context, image)
        val recognizer = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        return try {
            val result = recognizer.process(input).await()
            result.textBlocks.flatMap { block ->
                block.lines.map { it.text }
            }
        } finally {
            recognizer.close()
        }
    }
}
