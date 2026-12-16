package com.fumiyasac.minimumkakeibo

import android.net.Uri
import com.fumiyasac.minimumkakeibo.data.receipt.DefaultReceiptRepository
import com.fumiyasac.minimumkakeibo.data.receipt.ReceiptTextRecognizer
import com.fumiyasac.minimumkakeibo.domain.ledger.YearMonthDay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.Mockito.mock

/**
 * [DefaultReceiptRepository] が [ReceiptTextRecognizer]（DataSource）と
 * `ReceiptCandidateExtractor`（ドメイン）を正しく **合成** していることを検証する。
 * 実際の ML Kit OCR は Fake に差し替え、合成の責務だけを見るのが狙い。
 * `Uri` は Stub Recognizer が参照しないので、Mockito の空モックを渡せば十分。
 */
class DefaultReceiptRepositoryTest {

    /** 認識済み文字行を事前に決めて返す Fake。`image` は参照しない。 */
    private class StubRecognizer(
        private val lines: List<String>,
        private val throwing: Throwable? = null
    ) : ReceiptTextRecognizer {
        override suspend fun recognizeLines(image: Uri): List<String> {
            throwing?.let { throw it }
            return lines
        }
    }

    private val dummyUri: Uri = mock(Uri::class.java)

    @Test
    fun `Recognizer が返した行を Extractor にそのまま渡し_候補が組み立てられる`() = runTest {
        val stub = StubRecognizer(
            lines = listOf(
                "みどり商店",
                "2027年4月3日",
                "小計 1,091円",
                "税込合計 1,200円",
                "お預り 2,000円",
                "お釣り 800円"
            )
        )
        val repo = DefaultReceiptRepository(stub)
        val candidate = repo.recognizeCandidate(dummyUri)

        // ReceiptCandidateExtractor と同じ結果が得られるはず
        assertEquals("みどり商店", candidate.shopName)
        assertEquals(YearMonthDay(2027, 4, 3), candidate.date)
        assertEquals(1200L, candidate.amount)
    }

    @Test
    fun `Recognizer が空配列を返した場合は全フィールド null の候補を返す`() = runTest {
        val stub = StubRecognizer(lines = emptyList())
        val repo = DefaultReceiptRepository(stub)
        val candidate = repo.recognizeCandidate(dummyUri)
        assertNull(candidate.shopName)
        assertNull(candidate.date)
        assertNull(candidate.amount)
    }

    @Test(expected = RuntimeException::class)
    fun `Recognizer のエラーは Repository を通じてそのまま伝搬される`() = runTest {
        val stub = StubRecognizer(lines = emptyList(), throwing = RuntimeException("boom"))
        val repo = DefaultReceiptRepository(stub)
        repo.recognizeCandidate(dummyUri)
    }
}
