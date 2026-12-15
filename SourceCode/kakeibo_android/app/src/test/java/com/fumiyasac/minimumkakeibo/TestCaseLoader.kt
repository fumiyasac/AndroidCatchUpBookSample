package com.fumiyasac.minimumkakeibo

import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerKind
import com.fumiyasac.minimumkakeibo.domain.ledger.YearMonthDay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * ledger-test-cases.json を読み込むユーティリティ。
 * app/build.gradle.kts でシステムプロパティ "ledger.test.cases.path" に絶対パスを渡している。
 */
object TestCaseLoader {

    @Serializable
    data class Root(val seedEntries: List<SeedEntry>, val cases: Cases)

    @Serializable
    data class SeedEntry(
        val id: String,
        val date: String,
        val kind: String,
        val categoryId: Int,
        val amount: Long,
        val memo: String
    ) {
        fun toDomain(): LedgerEntry = LedgerEntry(
            id = id,
            date = YearMonthDay.parseIso(date)!!,
            kind = LedgerKind.fromStorageValue(kind),
            categoryId = categoryId,
            amount = amount,
            memo = memo
        )
    }

    @Serializable
    data class Cases(
        val aprilMonthlySummary: MonthSummaryExpectation,
        val aprilDay3: DaySummaryExpectation,
        val aprilCalendar: CalendarExpectation,
        val aprilCategoryExpense: CategoryExpenseExpectation,
        val editTransportTo600: EditExpectation,
        val deleteTransport: DeleteExpectation,
        val monthBoundary: MonthBoundaryExpectation,
        val columnsOrder: ColumnsOrderExpectation,
        val ocrReceiptParse: OcrExpectation
    )

    @Serializable
    data class ColumnsOrderExpectation(val expectedIdsInDisplayOrder: List<String>)

    @Serializable
    data class CalendarExpectation(
        val year: Int,
        val month: Int,
        val daySummaries: List<DaySummary>
    ) {
        @Serializable
        data class DaySummary(
            val date: String,
            val incomeTotal: Long,
            val expenseTotal: Long,
            val entryIdsInDisplayOrder: List<String>
        )
    }

    @Serializable
    data class MonthSummaryExpectation(
        val year: Int,
        val month: Int,
        val incomeTotal: Long,
        val expenseTotal: Long,
        val difference: Long,
        val entryCount: Int,
        val entryIdsInDisplayOrder: List<String>
    )

    @Serializable
    data class DaySummaryExpectation(
        val date: String,
        val expenseTotal: Long,
        val entryIdsInDisplayOrder: List<String>
    )

    @Serializable
    data class CategoryExpenseExpectation(
        val denominator: Long,
        val items: List<Item>
    ) {
        @Serializable
        data class Item(val categoryId: Int, val label: String, val amount: Long, val ratio: Double)
    }

    @Serializable
    data class EditExpectation(
        val aprilExpenseTotal: Long,
        val aprilDifference: Long,
        val day3ExpenseTotal: Long
    )

    @Serializable
    data class DeleteExpectation(
        val aprilExpenseTotal: Long,
        val day3ExpenseTotal: Long
    )

    @Serializable
    data class MonthBoundaryExpectation(
        val year: Int,
        val month: Int,
        val includedEntryIds: List<String>,
        val excludedEntryIds: List<String>
    )

    @Serializable
    data class OcrExpectation(
        val recognizedLines: List<String>,
        val expectedShopName: String,
        val expectedDate: String,
        val expectedAmount: Long,
        val excludedKeywords: List<String>
    )

    private val json = Json { ignoreUnknownKeys = true }

    fun load(): Root {
        val path = System.getProperty("ledger.test.cases.path")
            ?: error("システムプロパティ ledger.test.cases.path が設定されていません（app/build.gradle.kts を参照）")
        val text = File(path).readText(Charsets.UTF_8)
        return json.decodeFromString(Root.serializer(), text)
    }
}
