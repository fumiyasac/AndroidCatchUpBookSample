package com.fumiyasac.minimumkakeibo

import com.fumiyasac.minimumkakeibo.domain.graph.ExpenseCsvFormatter
import com.fumiyasac.minimumkakeibo.domain.graph.ExpenseGraphAggregator
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * グラフ集計（ExpenseGraphAggregator）と CSV 整形（ExpenseCsvFormatter）を
 * iOS 側 ExpenseGraphAndCsvTests と同じ共通データで検証する。
 */
class ExpenseGraphAndCsvTest {

    @Test
    fun `4月のカテゴリ別支出は金額降順で期待値に一致する`() {
        val fixture = TestCaseLoader.load()
        val entries = fixture.seedEntries.map { it.toDomain() }
        val breakdown = ExpenseGraphAggregator.breakdown(entries, MonthPeriod(2027, 4))
        val expected = fixture.cases.aprilCategoryExpense
        assertEquals(expected.denominator, breakdown.denominator)
        assertEquals(expected.items.size, breakdown.items.size)
        breakdown.items.zip(expected.items).forEach { (actual, exp) ->
            assertEquals(exp.categoryId, actual.categoryId)
            assertEquals(exp.label, actual.label)
            assertEquals(exp.amount, actual.amount)
            assertEquals(exp.ratio, actual.ratioPercent, 0.0001)
        }
    }

    @Test
    fun `支出0件の月はisEmptyで0件`() {
        val fixture = TestCaseLoader.load()
        val entries = fixture.seedEntries.map { it.toDomain() }
        val breakdown = ExpenseGraphAggregator.breakdown(entries, MonthPeriod(2027, 2))
        assertTrue(breakdown.isEmpty)
        assertTrue(breakdown.items.isEmpty())
    }

    @Test
    fun `CSVエスケープは共通テストの4ケースに一致する`() {
        assertEquals("八百屋", ExpenseCsvFormatter.escape("八百屋"))
        assertEquals("\"カンマ,を含む\"", ExpenseCsvFormatter.escape("カンマ,を含む"))
        assertEquals("\"\"\"引用\"\"を含む\"", ExpenseCsvFormatter.escape("\"引用\"を含む"))
        assertEquals("\"改行\nを含む\"", ExpenseCsvFormatter.escape("改行\nを含む"))
    }

    @Test
    fun `4月CSVはBOM付き_3行_CRLF_期待順`() {
        val fixture = TestCaseLoader.load()
        val entries = fixture.seedEntries.map { it.toDomain() }
        val data = ExpenseCsvFormatter.render(entries, MonthPeriod(2027, 4))
        // BOM
        assertArrayEquals(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()), data.copyOfRange(0, 3))
        val body = String(data, 3, data.size - 3, Charsets.UTF_8)
        val lines = body.split("\r\n").filter { it.isNotEmpty() }
        assertEquals(3, lines.size)
        assertEquals("2027-04-03,食費,1200,八百屋", lines[0])
        assertEquals("2027-04-03,交通費,800,往復", lines[1])
        assertEquals("2027-04-30,食費,3000,月末の買い物", lines[2])
        assertTrue(body.endsWith("\r\n"))
        assertEquals("expenses-2027-04.csv", ExpenseCsvFormatter.filename(MonthPeriod(2027, 4)))
    }
}
