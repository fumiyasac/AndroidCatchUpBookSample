package com.fumiyasac.minimumkakeibo.ui.passcode

import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeInputValidator
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * アプリ全体のロック状態。
 * - 起動時: ストアが有効なら Locked、無効なら Unlocked
 * - バックグラウンド復帰時: Locked に戻す（再入力必須）
 * - 誤入力: Locked のまま、attemptMessage を更新
 *
 * ProcessLifecycleOwner の ON_START を MainActivity で拾って lockIfEnabled() を呼ぶ。
 */
class PasscodeGate(val store: PasscodeStore) {

    sealed interface State {
        data object Unlocked : State
        data class Locked(val attemptMessage: String?) : State
    }

    private val _state: MutableStateFlow<State> =
        MutableStateFlow(if (store.isEnabled()) State.Locked(null) else State.Unlocked)
    val state: StateFlow<State> = _state

    val isLocked: Boolean get() = _state.value is State.Locked

    fun tryUnlock(pin: String) {
        if (!PasscodeInputValidator.isValid(pin)) {
            _state.value = State.Locked("半角数字6桁で入力してください。")
            return
        }
        _state.value = if (store.verify(pin)) State.Unlocked
        else State.Locked("パスコードが違います。")
    }

    fun lockIfEnabled() {
        _state.value = if (store.isEnabled()) State.Locked(null) else State.Unlocked
    }

    fun reevaluate() {
        if (!store.isEnabled()) _state.value = State.Unlocked
    }
}
