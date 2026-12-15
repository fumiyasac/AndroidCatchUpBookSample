package com.fumiyasac.minimumkakeibo.ui.passcode

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeInputValidator
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeStore
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeStoreException
import com.fumiyasac.minimumkakeibo.ui.theme.OliveGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasscodeSettingsDialog(
    store: PasscodeStore,
    onDismiss: () -> Unit,
    onApplied: () -> Unit
) {
    val initiallyEnabled = store.isEnabled()
    val modes = if (initiallyEnabled) listOf("変更", "無効化") else listOf("有効化")
    var modeIndex by remember { mutableStateOf(0) }
    var currentPin by remember { mutableStateOf("") }
    var newPin1 by remember { mutableStateOf("") }
    var newPin2 by remember { mutableStateOf("") }
    var errorMessage: String? by remember { mutableStateOf(null) }
    var infoMessage: String? by remember { mutableStateOf(null) }

    val needsCurrent = initiallyEnabled
    val needsNew = !initiallyEnabled || modes[modeIndex] == "変更"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("パスコード設定") },
        text = {
            Column {
                Text(if (initiallyEnabled) "現在: 有効" else "現在: 無効", color = OliveGreen.Primary)
                Spacer(modifier = Modifier.height(8.dp))
                if (modes.size > 1) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        modes.forEachIndexed { index, label ->
                            SegmentedButton(
                                selected = modeIndex == index,
                                onClick = { modeIndex = index },
                                shape = SegmentedButtonDefaults.itemShape(index, modes.size)
                            ) { Text(label) }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                }
                if (needsCurrent) {
                    PinField("現在のパスコード", currentPin, onChange = { currentPin = it })
                }
                if (needsNew) {
                    PinField("新しいパスコード", newPin1, onChange = { newPin1 = it })
                    PinField("もう一度", newPin2, onChange = { newPin2 = it })
                }
                errorMessage?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, color = OliveGreen.Expense)
                }
                infoMessage?.let {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(it, color = OliveGreen.Income)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                errorMessage = null
                infoMessage = null
                try {
                    when {
                        !initiallyEnabled -> {
                            if (!PasscodeInputValidator.isValid(newPin1)) throw PasscodeStoreException.InvalidPin
                            if (newPin1 != newPin2) throw PasscodeStoreException.Persistence("新しいパスコードが一致しません。")
                            store.enable(newPin1)
                            infoMessage = "パスコードを設定しました。"
                        }
                        modes[modeIndex] == "変更" -> {
                            if (newPin1 != newPin2) throw PasscodeStoreException.Persistence("新しいパスコードが一致しません。")
                            store.change(currentPin, newPin1)
                            infoMessage = "パスコードを変更しました。"
                        }
                        else -> {
                            store.disable(currentPin)
                            infoMessage = "パスコードを無効化しました。"
                        }
                    }
                    currentPin = ""; newPin1 = ""; newPin2 = ""
                    onApplied()
                } catch (e: PasscodeStoreException) {
                    errorMessage = e.message
                } catch (e: Throwable) {
                    errorMessage = "予期しないエラー: ${e.message}"
                }
            }) { Text("適用") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("閉じる") }
        }
    )
}

@Composable
private fun PinField(label: String, value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            onChange(raw.filter { it in '0'..'9' }.take(PasscodeInputValidator.DIGITS))
        },
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
    )
}
