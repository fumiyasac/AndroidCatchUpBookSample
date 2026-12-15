package com.fumiyasac.minimumkakeibo.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fumiyasac.minimumkakeibo.data.ledger.LedgerRepository
import com.fumiyasac.minimumkakeibo.domain.ledger.CalendarAggregator
import com.fumiyasac.minimumkakeibo.domain.ledger.DayLedger
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod
import com.fumiyasac.minimumkakeibo.domain.ledger.YearMonthDay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CalendarUiState {
    data object Loading : CalendarUiState
    data class Loaded(val days: List<DayLedger>, val byDate: Map<YearMonthDay, DayLedger>) : CalendarUiState
    data class Failed(val message: String) : CalendarUiState
}

/**
 * 月別家計簿カレンダー画面の ViewModel。
 * 日→明細の束ねは CalendarAggregator に閉じ、42マスのグリッド化は Composable 側で担う。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel(
    private val repository: LedgerRepository,
    initialPeriod: MonthPeriod
) : ViewModel() {

    private val _period = MutableStateFlow(initialPeriod)
    val period: StateFlow<MonthPeriod> = _period

    val uiState: StateFlow<CalendarUiState> = _period
        .flatMapLatest { p ->
            repository.observeMonth(p).map { entries ->
                val days = CalendarAggregator.byDay(entries, p)
                CalendarUiState.Loaded(days, days.associateBy { it.date }) as CalendarUiState
            }
        }
        .catch { emit(CalendarUiState.Failed(it.message ?: "読み込みに失敗しました")) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = CalendarUiState.Loading
        )

    fun selectMonth(year: Int, month: Int) {
        _period.value = MonthPeriod(year, month)
    }

    fun moveToPreviousMonth() { _period.value = _period.value.previous() }
    fun moveToNextMonth() { _period.value = _period.value.next() }

    fun save(entry: LedgerEntry) { viewModelScope.launch { repository.upsert(entry) } }
    fun delete(id: String) { viewModelScope.launch { repository.delete(id) } }
}

/**
 * 選択月の 1 日を含む「日曜始まり」の 42 マス（6 週 × 7 日）を返す。
 * iOS 側 `CalendarView.gridCells(for:)` と同じ結果になるようにする。
 */
object CalendarGrid {
    fun cells(period: MonthPeriod): List<YearMonthDay> {
        val first = java.time.LocalDate.of(period.year, period.month, 1)
        // DayOfWeek: Monday=1..Sunday=7 → 日曜起点に変換（Sun=0..Sat=6）
        val leading = first.dayOfWeek.value % 7
        val start = first.minusDays(leading.toLong())
        return (0 until 42).map {
            val d = start.plusDays(it.toLong())
            YearMonthDay(d.year, d.monthValue, d.dayOfMonth)
        }
    }
}
