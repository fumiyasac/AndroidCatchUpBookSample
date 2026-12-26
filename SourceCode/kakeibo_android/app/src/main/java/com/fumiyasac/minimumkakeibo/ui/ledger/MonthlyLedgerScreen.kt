package com.fumiyasac.minimumkakeibo.ui.ledger

import com.fumiyasac.minimumkakeibo.shared.util.formatYen

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fumiyasac.minimumkakeibo.MinimumKakeiboApplication
import com.fumiyasac.minimumkakeibo.data.ledger.LedgerRepository
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerKind
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthlySummary
import com.fumiyasac.minimumkakeibo.ui.theme.OliveGreen
import com.fumiyasac.minimumkakeibo.ui.passcode.PasscodeSettingsDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonthlyLedgerScreen(
    period: MonthPeriod,
    onPeriodChange: (MonthPeriod) -> Unit
) {
    val context = LocalContext.current
    val repository = (context.applicationContext as MinimumKakeiboApplication).container.ledgerRepository

    val viewModel: MonthlyLedgerViewModel = viewModel(
        factory = MonthlyLedgerViewModelFactory(repository)
    )

    // period は親 (RootScaffold) の単一ソース。VM は bind で受け取るだけ。
    LaunchedEffect(period) { viewModel.bind(period) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showingForm by remember { mutableStateOf(false) }
    var editing: LedgerEntry? by remember { mutableStateOf(null) }
    var pendingDelete: LedgerEntry? by remember { mutableStateOf(null) }
    var showingPasscodeSettings by remember { mutableStateOf(false) }
    val passcodeStore = (context.applicationContext as MinimumKakeiboApplication).container.passcodeStore

    Scaffold(
        containerColor = OliveGreen.Background,
        topBar = {
            TopAppBar(
                title = { Text("収入＆支出") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = OliveGreen.Primary,
                    titleContentColor = OliveGreen.OnPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = { showingPasscodeSettings = true }) {
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = "設定",
                            tint = OliveGreen.OnPrimary
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { editing = null; showingForm = true },
                containerColor = OliveGreen.Primary,
                contentColor = OliveGreen.OnPrimary
            ) { Icon(Icons.Filled.Add, contentDescription = "追加") }
        }
    ) { inner ->
        Box(modifier = Modifier.fillMaxSize().padding(inner)) {
            when (val state = uiState) {
                MonthlyLedgerUiState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                is MonthlyLedgerUiState.Failed -> Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("読み込みに失敗しました")
                    Text(state.message, style = MaterialTheme.typography.bodySmall)
                }

                is MonthlyLedgerUiState.Loaded -> LoadedContent(
                    summary = state.summary,
                    onPrev = { onPeriodChange(period.previous()) },
                    onNext = { onPeriodChange(period.next()) },
                    onEdit = { editing = it; showingForm = true },
                    onRequestDelete = { pendingDelete = it }
                )
            }
        }
    }

    // PhotoPicker の launcher は AlertDialog の内側に置くと callback が発火しないケースがあるため、
    // 親の MonthlyLedgerScreen 側で remember し、選ばれた Uri を state 経由で Dialog に渡す。
    var pickedReceiptUri by remember { mutableStateOf<Uri?>(null) }
    val receiptPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        android.util.Log.i("ReceiptFix", "MonthlyLedgerScreen picker callback uri=$uri")
        if (uri != null) pickedReceiptUri = uri // 選択キャンセルは何もしない
    }

    if (showingForm) {
        LedgerEntryFormDialog(
            initialDate = period.startInclusive,
            editing = editing,
            pickedReceiptUri = pickedReceiptUri,
            onPickReceiptImage = {
                receiptPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onReceiptConsumed = { pickedReceiptUri = null },
            onDismiss = { showingForm = false; pickedReceiptUri = null },
            onSave = { viewModel.save(it); showingForm = false; pickedReceiptUri = null }
        )
    }

    if (showingPasscodeSettings) {
        PasscodeSettingsDialog(
            store = passcodeStore,
            onDismiss = { showingPasscodeSettings = false },
            onApplied = { /* no-op: Gate は Activity 側の lifecycle 経由で再評価する */ }
        )
    }

    val toDelete = pendingDelete
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("この明細を削除しますか？") },
            text = { Text("${toDelete.date}・${toDelete.category?.label ?: ""}・${formatYen(toDelete.amount)}") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(toDelete.id); pendingDelete = null
                }) { Text("削除") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("キャンセル") }
            }
        )
    }
}

@Composable
private fun LoadedContent(
    summary: MonthlySummary,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onEdit: (LedgerEntry) -> Unit,
    onRequestDelete: (LedgerEntry) -> Unit
) {
    LazyColumn(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item { MonthSwitcher(summary.year, summary.month, onPrev, onNext) }
        item { SummaryCard(summary) }
        item {
            Text(
                text = "明細 (${summary.entryCount}件)",
                modifier = Modifier.padding(vertical = 8.dp),
                style = MaterialTheme.typography.titleMedium
            )
        }
        if (summary.entries.isEmpty()) {
            item {
                Text(
                    "この月の明細はまだありません。右下の『＋』から追加してください。",
                    modifier = Modifier.padding(vertical = 16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        } else {
            items(items = summary.entries, key = { it.id }) { entry ->
                EntryRow(entry = entry, onClick = { onEdit(entry) }, onLongClick = { onRequestDelete(entry) })
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun MonthSwitcher(year: Int, month: Int, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrev) { Icon(Icons.Filled.ChevronLeft, "前月") }
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = "%d年 %d月".format(year, month),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.weight(1f))
        IconButton(onClick = onNext) { Icon(Icons.Filled.ChevronRight, "翌月") }
    }
}

@Composable
private fun SummaryCard(summary: MonthlySummary) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White)
            .padding(16.dp)
    ) {
        SummaryRow("収入合計", summary.incomeTotal, sign = "+", color = OliveGreen.Income)
        SummaryRow("支出合計", summary.expenseTotal, sign = "−", color = OliveGreen.Expense)
        SummaryRow(
            label = "差額",
            amount = kotlin.math.abs(summary.difference),
            sign = if (summary.difference < 0) "−" else "+",
            color = if (summary.difference < 0) OliveGreen.Expense else OliveGreen.Income,
            bold = true
        )
    }
}

@Composable
private fun SummaryRow(label: String, amount: Long, sign: String, color: Color, bold: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = "$sign${formatYen(amount)}",
            color = color,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun EntryRow(entry: LedgerEntry, onClick: () -> Unit, onLongClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.date.toString(), style = MaterialTheme.typography.bodySmall)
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
        TextButton(onClick = onLongClick) { Text("削除") }
    }
}


/** 画面で生成する ViewModel 用のファクトリ。 */
class MonthlyLedgerViewModelFactory(
    private val repository: LedgerRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        MonthlyLedgerViewModel(repository) as T
}
