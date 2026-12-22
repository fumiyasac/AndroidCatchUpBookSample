package com.fumiyasac.minimumkakeibo

import app.cash.turbine.test
import com.fumiyasac.minimumkakeibo.data.ledger.InMemoryLedgerRepository
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod
import com.fumiyasac.minimumkakeibo.domain.ledger.YearMonthDay
import com.fumiyasac.minimumkakeibo.ui.calendar.CalendarGrid
import com.fumiyasac.minimumkakeibo.ui.calendar.CalendarUiState
import com.fumiyasac.minimumkakeibo.ui.calendar.CalendarViewModel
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

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun `4月を開くと3日分の日別集計が期待値に一致する`() = runTest(dispatcher) {
        val fixture = TestCaseLoader.load()
        val repository = InMemoryLedgerRepository(fixture.seedEntries.map { it.toDomain() })
        val vm = CalendarViewModel(repository).apply { bind(MonthPeriod(2027, 4)) }

        vm.uiState.test {
            val loaded = awaitLoaded(this)
            val expected = fixture.cases.aprilCalendar.daySummaries
            assertEquals(expected.size, loaded.days.size)
            loaded.days.zip(expected).forEach { (actual, exp) ->
                assertEquals(exp.date, actual.date.toString())
                assertEquals(exp.incomeTotal, actual.incomeTotal)
                assertEquals(exp.expenseTotal, actual.expenseTotal)
                assertEquals(exp.entryIdsInDisplayOrder, actual.entries.map { it.id })
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `byDate は明細のある日を引ける_ない日はnull`() = runTest(dispatcher) {
        val fixture = TestCaseLoader.load()
        val repository = InMemoryLedgerRepository(fixture.seedEntries.map { it.toDomain() })
        val vm = CalendarViewModel(repository).apply { bind(MonthPeriod(2027, 4)) }

        vm.uiState.test {
            val loaded = awaitLoaded(this)
            assertEquals(2000L, loaded.byDate[YearMonthDay(2027, 4, 3)]?.expenseTotal)
            assertTrue(loaded.byDate[YearMonthDay(2027, 4, 15)] == null)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `6週分42マスのグリッドは先頭が日曜になる`() {
        val cells = CalendarGrid.cells(MonthPeriod(2027, 4))
        assertEquals(42, cells.size)
        // 2027年4月1日は木曜日。日曜始まりの先頭は 2027-03-28。
        assertEquals("2027-03-28", cells.first().toString())
        assertTrue(cells.contains(YearMonthDay(2027, 4, 1)))
        assertTrue(cells.contains(YearMonthDay(2027, 4, 30)))
    }

    private suspend fun awaitLoaded(
        turbine: app.cash.turbine.ReceiveTurbine<CalendarUiState>
    ): CalendarUiState.Loaded {
        while (true) {
            val item = turbine.awaitItem()
            if (item is CalendarUiState.Loaded) return item
        }
    }
}
