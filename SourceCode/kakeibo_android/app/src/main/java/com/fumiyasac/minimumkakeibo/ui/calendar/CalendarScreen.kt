package com.fumiyasac.minimumkakeibo.ui.calendar

import com.fumiyasac.minimumkakeibo.shared.util.formatYen

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
import com.fumiyasac.minimumkakeibo.domain.ledger.DayLedger
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod
import com.fumiyasac.minimumkakeibo.domain.ledger.YearMonthDay
import com.fumiyasac.minimumkakeibo.ui.theme.OliveGreen
import com.fumiyasac.minimumkakeibo.ui.ledger.LedgerEntryFormDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    period: MonthPeriod,
    onPeriodChange: (MonthPeriod) -> Unit
) {
    val context = LocalContext.current
    val repository = (context.applicationContext as MinimumKakeiboApplication).container.ledgerRepository

    val viewModel: CalendarViewModel = viewModel(
        factory = CalendarViewModelFactory(repository)
    )

    // period は親 (RootScaffold) の単一ソース。VM は bind で受け取るだけ。
    LaunchedEffect(period) { viewModel.bind(period) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedDate: YearMonthDay? by remember { mutableStateOf(null) }
    var showingForm by remember { mutableStateOf(false) }
    var editing: LedgerEntry? by remember { mutableStateOf(null) }
    var pendingInitialDate: YearMonthDay? by remember { mutableStateOf(null) }

    Scaffold(
        containerColor = OliveGreen.Background,
        topBar = {
            TopAppBar(
                title = { Text("月別家計簿") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = OliveGreen.Primary,
                    titleContentColor = OliveGreen.OnPrimary
                )
            )
        }
    ) { inner ->
        Box(modifier = Modifier.fillMaxSize().padding(inner)) {
            when (val state = uiState) {
                CalendarUiState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                is CalendarUiState.Failed -> Text(state.message, modifier = Modifier.padding(16.dp))

                is CalendarUiState.Loaded -> CalendarContent(
                    period = period,
                    byDate = state.byDate,
                    onPrev = { onPeriodChange(period.previous()) },
                    onNext = { onPeriodChange(period.next()) },
                    onCellTap = { selectedDate = it }
                )
            }
        }
    }

    val date = selectedDate
    if (date != null) {
        val byDate = (uiState as? CalendarUiState.Loaded)?.byDate ?: emptyMap()
        val day = byDate[date] ?: DayLedger(date, 0, 0, emptyList())
        DayLedgerSheet(
            day = day,
            onDismiss = { selectedDate = null },
            onAdd = {
                editing = null
                pendingInitialDate = date
                selectedDate = null
                showingForm = true
            },
            onEdit = { entry ->
                editing = entry
                pendingInitialDate = entry.date
                selectedDate = null
                showingForm = true
            },
            onDelete = { entry -> viewModel.delete(entry.id) }
        )
    }

    // PhotoPicker の launcher は AlertDialog の内側に置くと callback が発火しないケースがあるため、
    // 親の CalendarScreen 側で remember し、選ばれた Uri を state 経由で Dialog に渡す。
    var pickedReceiptUri by remember { mutableStateOf<Uri?>(null) }
    val receiptPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        android.util.Log.i("ReceiptFix", "CalendarScreen picker callback uri=$uri")
        if (uri != null) pickedReceiptUri = uri // 選択キャンセルは何もしない
    }

    if (showingForm) {
        LedgerEntryFormDialog(
            initialDate = pendingInitialDate ?: period.startInclusive,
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
}

@Composable
private fun CalendarContent(
    period: MonthPeriod,
    byDate: Map<YearMonthDay, DayLedger>,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onCellTap: (YearMonthDay) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        MonthSwitcherRow(period, onPrev, onNext)
        WeekdayHeader()
        val cells = remember(period) { CalendarGrid.cells(period) }
        LazyVerticalGrid(columns = GridCells.Fixed(7)) {
            items(cells.size) { index ->
                val ymd = cells[index]
                val day = byDate[ymd]
                val isCurrentMonth = period.contains(ymd)
                DayCell(
                    ymd = ymd,
                    day = day,
                    isCurrentMonth = isCurrentMonth,
                    onClick = { if (isCurrentMonth) onCellTap(ymd) }
                )
            }
        }
    }
}

@Composable
private fun MonthSwitcherRow(period: MonthPeriod, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrev) { Icon(Icons.Filled.ChevronLeft, "前月") }
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = "%d年 %d月".format(period.year, period.month),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.weight(1f))
        IconButton(onClick = onNext) { Icon(Icons.Filled.ChevronRight, "翌月") }
    }
}

@Composable
private fun WeekdayHeader() {
    val labels = listOf("日", "月", "火", "水", "木", "金", "土")
    Row(modifier = Modifier.fillMaxWidth()) {
        labels.forEach { w ->
            Text(
                text = w,
                modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = OliveGreen.Primary,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun DayCell(
    ymd: YearMonthDay,
    day: DayLedger?,
    isCurrentMonth: Boolean,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .padding(2.dp)
            .fillMaxWidth()
            .height(68.dp)
            .background(
                if (isCurrentMonth) Color.White else Color.White.copy(alpha = 0.4f),
                shape = RoundedCornerShape(4.dp)
            )
            .border(1.dp, OliveGreen.Selection, shape = RoundedCornerShape(4.dp))
            .clickable(enabled = isCurrentMonth, onClick = onClick)
            .padding(4.dp)
    ) {
        Text(
            text = ymd.day.toString(),
            style = MaterialTheme.typography.bodySmall,
            color = if (isCurrentMonth) Color.Unspecified else Color.Gray
        )
        Spacer(modifier = Modifier.weight(1f))
        if (isCurrentMonth && day != null) {
            if (day.incomeTotal > 0) {
                Text(
                    text = "+${formatYen(day.incomeTotal)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = OliveGreen.Income,
                    maxLines = 1
                )
            }
            if (day.expenseTotal > 0) {
                Text(
                    text = "−${formatYen(day.expenseTotal)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = OliveGreen.Expense,
                    maxLines = 1
                )
            }
        }
    }
}

class CalendarViewModelFactory(
    private val repository: LedgerRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        CalendarViewModel(repository) as T
}
