package com.fumiyasac.minimumkakeibo.ui.columns

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fumiyasac.minimumkakeibo.MinimumKakeiboApplication
import com.fumiyasac.minimumkakeibo.data.columns.ColumnsRepository
import com.fumiyasac.minimumkakeibo.domain.columns.SavingColumn
import com.fumiyasac.minimumkakeibo.ui.theme.OliveGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColumnsScreen() {
    val context = LocalContext.current
    val repository = (context.applicationContext as MinimumKakeiboApplication).container.columnsRepository
    val viewModel: ColumnsViewModel = viewModel(factory = ColumnsViewModelFactory(repository))

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var detail: SavingColumn? by remember { mutableStateOf(null) }

    Scaffold(
        containerColor = OliveGreen.Background,
        topBar = {
            TopAppBar(
                title = { Text("ミニコラム") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = OliveGreen.Primary,
                    titleContentColor = OliveGreen.OnPrimary
                )
            )
        }
    ) { inner ->
        Box(modifier = Modifier.fillMaxSize().padding(inner)) {
            when (val s = state) {
                ColumnsUiState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
                ColumnsUiState.Empty -> EmptyState(onRetry = { viewModel.reload() })
                is ColumnsUiState.Failed -> FailedState(message = s.message, onRetry = { viewModel.reload() })
                is ColumnsUiState.Loaded -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(items = s.columns, key = { it.id }) { column ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { detail = column }
                                .padding(16.dp)
                        ) {
                            Text(column.title, style = MaterialTheme.typography.titleMedium, color = OliveGreen.Primary, fontWeight = FontWeight.SemiBold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(column.summary, style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(column.publishedOn, style = MaterialTheme.typography.labelSmall)
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    val d = detail
    if (d != null) ColumnDetailDialog(column = d, onDismiss = { detail = null })
}

@Composable
private fun ColumnDetailDialog(column: SavingColumn, onDismiss: () -> Unit) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(column.title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(column.publishedOn, style = MaterialTheme.typography.labelSmall)
                Spacer(modifier = Modifier.height(8.dp))
                Text(column.summary, color = OliveGreen.Primary)
                Spacer(modifier = Modifier.height(12.dp))
                Text(column.body, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) { Text("閉じる") }
        }
    )
}

@Composable
private fun EmptyState(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("まだ記事がありません。")
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(onClick = onRetry) { Text("再読み込み") }
    }
}

@Composable
private fun FailedState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("読み込みに失敗しました", style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Text(message, style = MaterialTheme.typography.bodySmall)
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = onRetry) { Text("再試行") }
    }
}

class ColumnsViewModelFactory(
    private val repository: ColumnsRepository
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
        ColumnsViewModel(repository) as T
}
