package com.fumiyasac.minimumkakeibo.ui.columns

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fumiyasac.minimumkakeibo.data.columns.ColumnsRepository
import com.fumiyasac.minimumkakeibo.data.columns.toColumnsErrorMessage
import com.fumiyasac.minimumkakeibo.domain.columns.SavingColumn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface ColumnsUiState {
    data object Loading : ColumnsUiState
    data class Loaded(val columns: List<SavingColumn>) : ColumnsUiState
    data object Empty : ColumnsUiState
    data class Failed(val message: String) : ColumnsUiState
}

/**
 * ミニコラム一覧画面の ViewModel。
 * - ローディング / 0件 / 失敗 / 成功 を区別
 * - 失敗時は再試行（reload）を提供
 */
class ColumnsViewModel(private val repository: ColumnsRepository) : ViewModel() {

    private val _uiState = MutableStateFlow<ColumnsUiState>(ColumnsUiState.Loading)
    val uiState: StateFlow<ColumnsUiState> = _uiState.asStateFlow()

    init { reload() }

    fun reload() {
        viewModelScope.launch {
            _uiState.value = ColumnsUiState.Loading
            try {
                // 並び替えは Repository 側で `ColumnsSorter.sortedForDisplay` を通してあるので、
                // ViewModel は受け取った配列をそのまま UI 状態に反映する。
                val columns = repository.fetchColumns()
                _uiState.value = if (columns.isEmpty()) ColumnsUiState.Empty else ColumnsUiState.Loaded(columns)
            } catch (t: Throwable) {
                _uiState.value = ColumnsUiState.Failed(t.toColumnsErrorMessage())
            }
        }
    }
}
