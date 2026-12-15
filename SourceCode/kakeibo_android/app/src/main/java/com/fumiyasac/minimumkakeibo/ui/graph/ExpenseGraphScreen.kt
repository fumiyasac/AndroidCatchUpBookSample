package com.fumiyasac.minimumkakeibo.ui.graph

import com.fumiyasac.minimumkakeibo.shared.util.formatYen

import android.content.Context
import android.print.PrintAttributes
import android.print.PrintManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fumiyasac.minimumkakeibo.MinimumKakeiboApplication
import com.fumiyasac.minimumkakeibo.data.ledger.LedgerRepository
import com.fumiyasac.minimumkakeibo.domain.graph.ExpenseBreakdown
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod
import com.fumiyasac.minimumkakeibo.ui.theme.OliveGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseGraphScreen(
    period: MonthPeriod,
    onPeriodChange: (MonthPeriod) -> Unit
) {
    val context = LocalContext.current
    val repository = (context.applicationContext as MinimumKakeiboApplication).container.ledgerRepository

    val viewModel: ExpenseGraphViewModel = viewModel(
        factory = ExpenseGraphViewModelFactory(repository, period)
    )

    val vmPeriod by viewModel.period.collectAsStateWithLifecycle()
    LaunchedEffect(vmPeriod) { if (vmPeriod != period) onPeriodChange(vmPeriod) }
    LaunchedEffect(period) { if (period != vmPeriod) viewModel.selectMonth(period.year, period.month) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var menuExpanded by remember { mutableStateOf(false) }
    var pendingCsv: ByteArray? by remember { mutableStateOf(null) }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val data = pendingCsv
        pendingCsv = null
        if (uri != null && data != null) {
            context.contentResolver.openOutputStream(uri)?.use { it.write(data) }
        }
    }

    val breakdown = (uiState as? ExpenseGraphUiState.Loaded)?.breakdown
    val outputDisabled = breakdown?.isEmpty != false

    Scaffold(
        containerColor = OliveGreen.Background,
        topBar = {
            TopAppBar(
                title = { Text("月別支出") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = OliveGreen.Primary,
                    titleContentColor = OliveGreen.OnPrimary
                ),
                actions = {
                    IconButton(
                        onClick = { menuExpanded = true },
                        enabled = !outputDisabled
                    ) {
                        Icon(
                            Icons.Filled.IosShare,
                            contentDescription = "出力",
                            tint = OliveGreen.OnPrimary
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(text = { Text("CSVで保存") }, onClick = {
                            menuExpanded = false
                            pendingCsv = viewModel.csvBytes()
                            csvLauncher.launch(viewModel.csvFilename())
                        })
                        DropdownMenuItem(text = { Text("PDFを印刷") }, onClick = {
                            menuExpanded = false
                            val snapshot = viewModel.printableSnapshot() ?: return@DropdownMenuItem
                            val pdf = ExpensePdfRenderer.render(snapshot)
                            printPdf(context, viewModel.pdfFilename(), pdf)
                        })
                    }
                }
            )
        }
    ) { inner ->
        Box(modifier = Modifier.fillMaxSize().padding(inner)) {
            when (val state = uiState) {
                ExpenseGraphUiState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
                is ExpenseGraphUiState.Failed -> Text(state.message, modifier = Modifier.padding(16.dp))
                is ExpenseGraphUiState.Loaded -> GraphContent(
                    period = vmPeriod,
                    breakdown = state.breakdown,
                    onPrev = { viewModel.moveToPreviousMonth() },
                    onNext = { viewModel.moveToNextMonth() }
                )
            }
        }
    }
}

private fun printPdf(context: Context, name: String, pdfBytes: ByteArray) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
    val adapter = PdfPrintAdapter(name = name, pdfBytes = pdfBytes)
    val attributes = PrintAttributes.Builder()
        .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
        .build()
    printManager.print(name, adapter, attributes)
}

@Composable
private fun GraphContent(
    period: MonthPeriod,
    breakdown: ExpenseBreakdown,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        MonthSwitcherRow2(period, onPrev, onNext)
        if (breakdown.isEmpty) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                "この月の支出はまだありません。",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        } else {
            Spacer(modifier = Modifier.height(16.dp))
            DonutChart(
                breakdown = breakdown,
                modifier = Modifier.size(240.dp).align(Alignment.CenterHorizontally)
            )
            Spacer(modifier = Modifier.height(16.dp))
            BreakdownList(breakdown)
        }
    }
}

@Composable
private fun MonthSwitcherRow2(period: MonthPeriod, onPrev: () -> Unit, onNext: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrev) { Icon(Icons.Filled.ChevronLeft, "前月") }
        Spacer(modifier = Modifier.weight(1f))
        Text(
            "%d年 %d月".format(period.year, period.month),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.weight(1f))
        IconButton(onClick = onNext) { Icon(Icons.Filled.ChevronRight, "翌月") }
    }
}

/** 文字でも読めるよう、グラフは値を描画しない。構成比の読み取りは一覧側に任せる。 */
@Composable
private fun DonutChart(breakdown: ExpenseBreakdown, modifier: Modifier = Modifier) {
    val total = breakdown.denominator.toDouble()
    val palette = listOf(
        Color(0xFF1B5E20), Color(0xFF558B2F), Color(0xFF9E9D24),
        Color(0xFF827717), Color(0xFF4E342E), Color(0xFF2E7D32), Color(0xFF66BB6A)
    )
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.25f
        val diameter = size.minDimension - stroke
        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
        var startAngle = -90f
        breakdown.items.forEachIndexed { index, item ->
            val sweep = (item.amount.toDouble() / total * 360.0).toFloat()
            drawArc(
                color = palette[index % palette.size],
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = Size(diameter, diameter),
                style = Stroke(width = stroke)
            )
            startAngle += sweep
        }
    }
}

@Composable
private fun BreakdownList(breakdown: ExpenseBreakdown) {
    Column {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text("カテゴリ", style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.weight(1f))
            Text("金額", style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.weight(0.1f))
            Text("構成比", style = MaterialTheme.typography.labelMedium)
        }
        HorizontalDivider()
        breakdown.items.forEach { item ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(item.label)
                Spacer(modifier = Modifier.weight(1f))
                Text(formatYen(item.amount))
                Spacer(modifier = Modifier.weight(0.1f))
                Text("%.1f%%".format(item.ratioPercent), color = OliveGreen.Primary)
            }
        }
    }
}

class ExpenseGraphViewModelFactory(
    private val repository: LedgerRepository,
    private val initialPeriod: MonthPeriod
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        ExpenseGraphViewModel(repository, initialPeriod) as T
}
