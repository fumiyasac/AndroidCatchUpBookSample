package com.fumiyasac.minimumkakeibo.ui.passcode

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeInputValidator
import com.fumiyasac.minimumkakeibo.ui.theme.OliveGreen

@Composable
fun PasscodeLockScreen(
    state: PasscodeGate.State.Locked,
    onSubmit: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }

    Surface(modifier = Modifier.fillMaxSize(), color = OliveGreen.Background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Spacer(modifier = Modifier.height(80.dp))
            Icon(
                Icons.Filled.Lock,
                contentDescription = null,
                tint = OliveGreen.Primary,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text("パスコードを入力", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "ミニマム家計簿を開くには6桁のパスコードを入力してください。",
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(modifier = Modifier.height(24.dp))
            OutlinedTextField(
                value = pin,
                onValueChange = { raw ->
                    val digits = raw.filter { it in '0'..'9' }.take(PasscodeInputValidator.DIGITS)
                    pin = digits
                    if (digits.length == PasscodeInputValidator.DIGITS) {
                        onSubmit(digits)
                        pin = ""
                    }
                },
                label = { Text("パスコード") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
            )
            if (state.attemptMessage != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(state.attemptMessage, color = OliveGreen.Expense)
            }
        }
    }
}
