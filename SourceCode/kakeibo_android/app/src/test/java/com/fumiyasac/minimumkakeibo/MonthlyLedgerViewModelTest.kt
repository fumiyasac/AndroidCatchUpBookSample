package com.fumiyasac.minimumkakeibo

import app.cash.turbine.test
import com.fumiyasac.minimumkakeibo.data.ledger.InMemoryLedgerRepository
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod
import com.fumiyasac.minimumkakeibo.ui.ledger.MonthlyLedgerUiState
import com.fumiyasac.minimumkakeibo.ui.ledger.MonthlyLedgerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * ledger-test-cases.json の共通入力・期待値を使って TOP 画面の集計と編集動作を検証する。
 * 同じ期待値を iOS 側の MonthlyLedgerViewModelTests でも参照している。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MonthlyLedgerViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After  fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun `4月を開くと収入支出差額と4月3日の内訳が期待値に一致する`() = runTest(dispatcher) {
        val fixture = TestCaseLoader.load()
        val repository = InMemoryLedgerRepository(fixture.seedEntries.map { it.toDomain() })
        val case4 = fixture.cases.aprilMonthlySummary

        val vm = MonthlyLedgerViewModel(repository).apply { bind(MonthPeriod(case4.year, case4.month)) }
        vm.uiState.test {
            // 最初に Loading、続いて Loaded が流れてくる。Loaded まで待つ。
            var loaded: MonthlyLedgerUiState.Loaded? = null
            while (loaded == null) {
                val item = awaitItem()
                if (item is MonthlyLedgerUiState.Loaded) loaded = item
            }
            val summary = loaded.summary
            assertEquals(case4.incomeTotal, summary.incomeTotal)
            assertEquals(case4.expenseTotal, summary.expenseTotal)
            assertEquals(case4.difference, summary.difference)
            assertEquals(case4.entryCount, summary.entryCount)
            assertEquals(case4.entryIdsInDisplayOrder, summary.entries.map { it.id })

            val day3 = fixture.cases.aprilDay3
            val day3Entries = summary.entries.filter { it.date.toString() == day3.date }
            assertEquals(day3.entryIdsInDisplayOrder, day3Entries.map { it.id })
            assertEquals(day3.expenseTotal, day3Entries.sumOf { it.amount })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `4月3日の交通費を600円に編集すると合計と差額が更新され_削除でさらに減る`() = runTest(dispatcher) {
        val fixture = TestCaseLoader.load()
        val repository = InMemoryLedgerRepository(fixture.seedEntries.map { it.toDomain() })
        val vm = MonthlyLedgerViewModel(repository).apply { bind(MonthPeriod(2027, 4)) }

        vm.uiState.test {
            // Loaded になるまで待機
            var summary = awaitLoaded().summary

            // E04 を 800 → 600 に編集
            val original = summary.entries.first { it.id == "E04" }
            vm.save(
                LedgerEntry(
                    id = original.id,
                    date = original.date,
                    kind = original.kind,
                    categoryId = original.categoryId,
                    amount = 600,
                    memo = original.memo
                )
            )
            summary = awaitLoaded().summary
            val edit = fixture.cases.editTransportTo600
            assertEquals(edit.aprilExpenseTotal, summary.expenseTotal)
            assertEquals(edit.aprilDifference, summary.difference)
            assertEquals(
                edit.day3ExpenseTotal,
                summary.entries.filter { it.date.toString() == "2027-04-03" }.sumOf { it.amount }
            )

            vm.delete("E04")
            summary = awaitLoaded().summary
            val del = fixture.cases.deleteTransport
            assertEquals(del.aprilExpenseTotal, summary.expenseTotal)
            assertEquals(
                del.day3ExpenseTotal,
                summary.entries.filter { it.date.toString() == "2027-04-03" }.sumOf { it.amount }
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `月範囲は当月1日以上翌月1日未満_境界の明細が含まれる_除外される`() = runTest(dispatcher) {
        val fixture = TestCaseLoader.load()
        val b = fixture.cases.monthBoundary
        val repository = InMemoryLedgerRepository(fixture.seedEntries.map { it.toDomain() })
        val vm = MonthlyLedgerViewModel(repository).apply { bind(MonthPeriod(b.year, b.month)) }

        vm.uiState.test {
            val summary = awaitLoaded().summary
            val ids = summary.entries.map { it.id }.toSet()
            assertEquals(b.includedEntryIds.toSet(), ids)
            for (excluded in b.excludedEntryIds) assertTrue(!ids.contains(excluded))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `空の月は0件の集計を返す`() = runTest(dispatcher) {
        val fixture = TestCaseLoader.load()
        val repository = InMemoryLedgerRepository(fixture.seedEntries.map { it.toDomain() })
        val vm = MonthlyLedgerViewModel(repository).apply { bind(MonthPeriod(2027, 2)) }
        vm.uiState.test {
            val summary = awaitLoaded().summary
            assertEquals(0L, summary.incomeTotal)
            assertEquals(0L, summary.expenseTotal)
            assertTrue(summary.entries.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    private suspend fun app.cash.turbine.ReceiveTurbine<MonthlyLedgerUiState>.awaitLoaded(): MonthlyLedgerUiState.Loaded {
        while (true) {
            val item = awaitItem()
            if (item is MonthlyLedgerUiState.Loaded) return item
        }
    }
}
