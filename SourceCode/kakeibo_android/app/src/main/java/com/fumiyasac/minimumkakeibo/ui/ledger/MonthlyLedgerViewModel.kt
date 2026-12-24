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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 画面状態。読み込み中・表示・失敗を区別する。明細が 0 件の月も Loaded に含む。 */
sealed interface MonthlyLedgerUiState {
    data object Loading : MonthlyLedgerUiState
    data class Loaded(val summary: MonthlySummary) : MonthlyLedgerUiState
    data class Failed(val message: String) : MonthlyLedgerUiState
}

/**
 * 収入＆支出 TOP 画面の ViewModel。
 *
 * **period（選択月）は外から与える**。
 * RootScaffold が period を単一ソースとして所有し、画面の表示開始時と値の変更時に [bind] で渡す。
 * `_period` は受け取った値の写しで、ViewModel の側からは月を変えない。そのため、タブ間で月が食い違わない。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MonthlyLedgerViewModel(
    private val repository: LedgerRepository
) : ViewModel() {

    private val _period = MutableStateFlow<MonthPeriod?>(null)

    val uiState: StateFlow<MonthlyLedgerUiState> = _period
        .filterNotNull()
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

    /** Composable 側で period が変わるたびに呼ぶ。同値なら何もしない。 */
    fun bind(period: MonthPeriod) {
        if (_period.value != period) _period.value = period
    }

    fun save(entry: LedgerEntry) {
        viewModelScope.launch { repository.upsert(entry) }
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }
}
