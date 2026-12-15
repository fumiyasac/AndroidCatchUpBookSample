package com.fumiyasac.minimumkakeibo.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fumiyasac.minimumkakeibo.domain.LedgerAmountValidator
import com.fumiyasac.minimumkakeibo.domain.LedgerCategories
import com.fumiyasac.minimumkakeibo.domain.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.LedgerKind
import com.fumiyasac.minimumkakeibo.domain.YearMonthDay
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerEntryFormDialog(
    initialDate: YearMonthDay,
    editing: LedgerEntry?,
    onDismiss: () -> Unit,
    onSave: (LedgerEntry) -> Unit
) {
    var kind by remember { mutableStateOf(editing?.kind ?: LedgerKind.EXPENSE) }
    var categoryId by remember {
        mutableStateOf(
            editing?.categoryId
                ?: if (kind == LedgerKind.INCOME) LedgerCategories.income.first().id
                else LedgerCategories.expense.first().id
        )
    }
    var amountText by remember { mutableStateOf(editing?.amount?.toString().orEmpty()) }
    var memo by remember { mutableStateOf(editing?.memo.orEmpty()) }
    var dateText by remember { mutableStateOf((editing?.date ?: initialDate).toString()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showKindPicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "明細を追加" else "明細を編集") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // 区分
                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = kind.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("区分") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(expanded = showKindPicker, onDismissRequest = { showKindPicker = false }) {
                        LedgerKind.entries.forEach { k ->
                            DropdownMenuItem(text = { Text(k.label) }, onClick = {
                                kind = k
                                val list = if (k == LedgerKind.INCOME) LedgerCategories.income else LedgerCategories.expense
                                if (list.none { it.id == categoryId }) categoryId = list.first().id
                                showKindPicker = false
                            })
                        }
                    }
                }
                TextButton(onClick = { showKindPicker = true }) { Text("区分を変更") }

                // 日付
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("取引日 (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // カテゴリ
                val categoryList = if (kind == LedgerKind.INCOME) LedgerCategories.income else LedgerCategories.expense
                val currentCategoryLabel = categoryList.firstOrNull { it.id == categoryId }?.label ?: "―"
                OutlinedTextField(
                    value = currentCategoryLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("カテゴリ") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { showCategoryPicker = true }) { Text("カテゴリを選ぶ") }
                DropdownMenu(expanded = showCategoryPicker, onDismissRequest = { showCategoryPicker = false }) {
                    categoryList.forEach { c ->
                        DropdownMenuItem(text = { Text(c.label) }, onClick = {
                            categoryId = c.id; showCategoryPicker = false
                        })
                    }
                }

                // 金額
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("金額（円）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // メモ
                OutlinedTextField(
                    value = memo,
                    onValueChange = { memo = it },
                    label = { Text("メモ（任意）") },
                    modifier = Modifier.fillMaxWidth()
                )

                errorMessage?.let { Text(it) }
                Spacer(modifier = Modifier.height(4.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val date = YearMonthDay.parseIso(dateText)
                if (date == null) {
                    errorMessage = "日付は YYYY-MM-DD の形式で入力してください"
                    return@TextButton
                }
                when (val result = LedgerAmountValidator.validate(amountText)) {
                    is LedgerAmountValidator.Result.Failure -> errorMessage = result.message
                    is LedgerAmountValidator.Result.Success -> {
                        val entry = LedgerEntry(
                            id = editing?.id ?: UUID.randomUUID().toString(),
                            date = date,
                            kind = kind,
                            categoryId = categoryId,
                            amount = result.value,
                            memo = memo.trim()
                        )
                        onSave(entry)
                    }
                }
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } }
    )
}
