package com.fumiyasac.minimumkakeibo.ui.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fumiyasac.minimumkakeibo.data.ledger.LedgerRepository
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerAggregator
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthlySummary
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 画面状態。空状態・読込中・表示を区別する UI State 型。 */
sealed interface MonthlyLedgerUiState {
    data object Loading : MonthlyLedgerUiState
    data class Loaded(val summary: MonthlySummary) : MonthlyLedgerUiState
    data class Failed(val message: String) : MonthlyLedgerUiState
}

/**
 * 収入＆支出 TOP 画面の ViewModel。
 * DB の呼び出しや集計は Repository / LedgerAggregator に閉じ、Composable からは呼ばない。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MonthlyLedgerViewModel(
    private val repository: LedgerRepository,
    initialPeriod: MonthPeriod
) : ViewModel() {

    private val _period = MutableStateFlow(initialPeriod)
    val period: StateFlow<MonthPeriod> = _period

    val uiState: StateFlow<MonthlyLedgerUiState> = _period
        .flatMapLatest { p ->
            repository.observeMonth(p).map { entries ->
                MonthlyLedgerUiState.Loaded(LedgerAggregator.summarize(entries, p)) as MonthlyLedgerUiState
            }
        }
        .catch { emit(MonthlyLedgerUiState.Failed(it.message ?: "読み込みに失敗しました")) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MonthlyLedgerUiState.Loading
        )

    fun selectMonth(year: Int, month: Int) {
        _period.value = MonthPeriod(year, month)
    }

    fun moveToPreviousMonth() {
        _period.value = _period.value.previous()
    }

    fun moveToNextMonth() {
        _period.value = _period.value.next()
    }

    fun save(entry: LedgerEntry) {
        viewModelScope.launch { repository.upsert(entry) }
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }
}
