package com.fumiyasac.minimumkakeibo.ui.calendar

import com.fumiyasac.minimumkakeibo.shared.util.formatYen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fumiyasac.minimumkakeibo.domain.ledger.DayLedger
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerKind
import com.fumiyasac.minimumkakeibo.ui.theme.OliveGreen
import com.fumiyasac.minimumkakeibo.ui.ledger.MonthlyLedgerScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayLedgerSheet(
    day: DayLedger,
    onDismiss: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (LedgerEntry) -> Unit,
    onDelete: (LedgerEntry) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var pendingDelete: LedgerEntry? by remember { mutableStateOf(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(day.date.toString(), style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = onAdd,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OliveGreen.Primary,
                        contentColor = OliveGreen.OnPrimary
                    )
                ) { Text("追加") }
            }

            Spacer(modifier = Modifier.height(12.dp))

            SummaryLine("収入", "+${formatYen(day.incomeTotal)}", OliveGreen.Income)
            SummaryLine("支出", "−${formatYen(day.expenseTotal)}", OliveGreen.Expense)

            Spacer(modifier = Modifier.height(12.dp))
            Text("明細 (${day.entries.size}件)", style = MaterialTheme.typography.titleMedium)

            if (day.entries.isEmpty()) {
                Text(
                    "この日の明細はまだありません。",
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                day.entries.forEach { entry ->
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEdit(entry) }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${entry.category?.label ?: "―"} (${entry.kind.label})")
                            if (entry.memo.isNotEmpty()) {
                                Text(entry.memo, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Text(
                            text = "${if (entry.kind == LedgerKind.INCOME) "+" else "−"}${formatYen(entry.amount)}",
                            color = if (entry.kind == LedgerKind.INCOME) OliveGreen.Income else OliveGreen.Expense
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        OutlinedButton(onClick = { pendingDelete = entry }) { Text("削除") }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                Text("閉じる")
            }
        }
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("この明細を削除しますか？") },
            text = { Text("${toDelete.category?.label ?: ""}・${formatYen(toDelete.amount)}") },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(toDelete); pendingDelete = null
                }) { Text("削除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("キャンセル") }
            }
        )
    }
}

@Composable
private fun SummaryLine(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label)
        Spacer(modifier = Modifier.weight(1f))
        Text(value, color = color)
    }
}

// formatYen は MonthlyLedgerScreen.kt の internal 関数を同じパッケージから利用する。
