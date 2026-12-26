package com.fumiyasac.minimumkakeibo.data.receipt

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.japanese.JapaneseTextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * 「画像 → 文字行」までを担う DataSource の境界。
 * 画像はサーバーへ送らず端末内のみで処理する（ML Kit on-device, 日本語モデル同梱版）。
 * 4 層 MVVM の最下層。
 *
 * Context は実装クラス（[MlKitTextRecognizer]）が保持し、この interface の引数には含めない。
 * 引数の `Uri` は Android の型だが、内容を参照しない Fake には空のモックを渡せるため、
 * JVM の単体テストで差し替えられる。
 */
interface ReceiptTextRecognizer {
    suspend fun recognizeLines(image: Uri): List<String>
}

/**
 * ML Kit の JapaneseTextRecognizer を使った本番実装。
 * `Context` は Application の applicationContext をコンストラクタで受け取って保持する。
 */
class MlKitTextRecognizer(private val context: Context) : ReceiptTextRecognizer {
    // ContentResolver からの画像読み出しとモデル初期化はブロッキング I/O のため、
    // メインスレッドで走らせず Dispatchers.IO に逃がす。
    override suspend fun recognizeLines(image: Uri): List<String> = withContext(Dispatchers.IO) {
        val input = InputImage.fromFilePath(context, image)
        val recognizer = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
        try {
            val result = recognizer.process(input).await()
            result.textBlocks.flatMap { block -> block.lines.map { it.text } }
        } finally {
            recognizer.close()
        }
    }
}
