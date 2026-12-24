package com.fumiyasac.minimumkakeibo.ui.graph

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fumiyasac.minimumkakeibo.data.ledger.LedgerRepository
import com.fumiyasac.minimumkakeibo.domain.graph.ExpenseBreakdown
import com.fumiyasac.minimumkakeibo.domain.graph.ExpenseCsvFormatter
import com.fumiyasac.minimumkakeibo.domain.graph.ExpenseGraphAggregator
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerKind
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface ExpenseGraphUiState {
    data object Loading : ExpenseGraphUiState
    data class Loaded(val breakdown: ExpenseBreakdown, val entries: List<LedgerEntry>) : ExpenseGraphUiState
    data class Failed(val message: String) : ExpenseGraphUiState
}

/**
 * 月別支出グラフ画面の ViewModel。
 * 集計は ExpenseGraphAggregator、CSV は ExpenseCsvFormatter に閉じる。
 *
 * period は外から [bind] で受け取る。`_period` はその写しで、ViewModel の側からは月を変えない。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseGraphViewModel(
    private val repository: LedgerRepository
) : ViewModel() {

    private val _period = MutableStateFlow<MonthPeriod?>(null)

    val uiState: StateFlow<ExpenseGraphUiState> = _period
        .filterNotNull()
        .flatMapLatest { p ->
            repository.observeMonth(p).map { entries ->
                val breakdown = ExpenseGraphAggregator.breakdown(entries, p)
                ExpenseGraphUiState.Loaded(breakdown, entries) as ExpenseGraphUiState
            }
        }
        .catch { emit(ExpenseGraphUiState.Failed(it.message ?: "読み込みに失敗しました")) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ExpenseGraphUiState.Loading
        )

    fun bind(period: MonthPeriod) {
        if (_period.value != period) _period.value = period
    }

    /** 選択月のCSVバイト列（UTF-8 BOM + CRLF）。View が ContentResolver に書き込む。 */
    fun csvBytes(): ByteArray {
        val loaded = uiState.value as? ExpenseGraphUiState.Loaded ?: return ByteArray(0)
        val period = _period.value ?: return ByteArray(0)
        return ExpenseCsvFormatter.render(loaded.entries, period)
    }

    fun csvFilename(): String =
        _period.value?.let { ExpenseCsvFormatter.filename(it) } ?: "expenses.csv"

    fun pdfFilename(): String {
        val p = _period.value ?: return "expenses.pdf"
        return "expenses-%04d-%02d.pdf".format(p.year, p.month)
    }

    /** PDF 用：対象月の支出明細（日付昇順→ID昇順）と breakdown を View に渡す。 */
    fun printableSnapshot(): PrintableSnapshot? {
        val loaded = uiState.value as? ExpenseGraphUiState.Loaded ?: return null
        val sorted = loaded.entries
            .filter { it.kind == LedgerKind.EXPENSE }
            .sortedWith(compareBy({ it.date }, { it.id }))
        return PrintableSnapshot(loaded.breakdown, sorted)
    }
}

data class PrintableSnapshot(val breakdown: ExpenseBreakdown, val entries: List<LedgerEntry>)
