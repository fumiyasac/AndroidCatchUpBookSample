package com.fumiyasac.minimumkakeibo

import com.fumiyasac.minimumkakeibo.domain.receipt.ReceiptCandidateExtractor
import com.fumiyasac.minimumkakeibo.domain.ledger.YearMonthDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReceiptCandidateExtractorTest {

    @Test
    fun `共通テストのレシート6行から店名日付金額が期待値に一致する`() {
        val fixture = TestCaseLoader.load()
        val exp = fixture.cases.ocrReceiptParse
        val got = ReceiptCandidateExtractor.extract(exp.recognizedLines)
        assertEquals(exp.expectedShopName, got.shopName)
        assertEquals(exp.expectedDate, got.date.toString())
        assertEquals(exp.expectedAmount, got.amount)
        assertEquals(exp.excludedKeywords, ReceiptCandidateExtractor.excludedKeywords)
    }

    @Test
    fun `小計を含む行は合計候補から除外され_税込合計が優先される`() {
        val lines = listOf(
            "みどり商店",
            "2027年4月3日",
            "小計 1,091円",
            "税込合計 1,200円",
            "お預り 2,000円",
            "お釣り 800円"
        )
        val c = ReceiptCandidateExtractor.extract(lines)
        assertEquals(1200L, c.amount)
        assertEquals("みどり商店", c.shopName)
        assertEquals(YearMonthDay(2027, 4, 3), c.date)
    }

    @Test
    fun `税込合計が無ければ合計行から拾う_それも無ければ最初の円表記`() {
        val caseA = ReceiptCandidateExtractor.extract(
            listOf("すーぱー緑", "2027/04/03", "合計 2,500円", "お預り 3,000円")
        )
        assertEquals(2500L, caseA.amount)

        val caseB = ReceiptCandidateExtractor.extract(
            listOf("青空マート", "2027-04-03", "単品 500円", "単品 350円")
        )
        assertEquals(500L, caseB.amount)
    }

    @Test
    fun `日付が読めない時はnull_その他も読めなければnullで安全に落ちる`() {
        val c = ReceiptCandidateExtractor.extract(listOf("", "   ", "判別不能なテキスト"))
        assertNull(c.date)
        assertNull(c.amount)
        assertEquals("判別不能なテキスト", c.shopName)
    }
}
