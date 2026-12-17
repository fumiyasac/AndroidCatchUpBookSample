package com.fumiyasac.minimumkakeibo.ui.root

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod
import java.time.LocalDate
import com.fumiyasac.minimumkakeibo.ui.calendar.CalendarScreen
import com.fumiyasac.minimumkakeibo.ui.columns.ColumnsScreen
import com.fumiyasac.minimumkakeibo.ui.graph.ExpenseGraphScreen
import com.fumiyasac.minimumkakeibo.ui.ledger.MonthlyLedgerScreen

private enum class RootTab(val label: String, val icon: ImageVector) {
    TOP("TOP", Icons.Filled.AttachMoney),
    CALENDAR("カレンダー", Icons.Filled.CalendarMonth),
    GRAPH("グラフ", Icons.Filled.PieChart),
    COLUMNS("コラム", Icons.Filled.MenuBook)
}

/**
 * タブ4画面の土台。TOP・カレンダー・グラフは選択年月を共有する（M1 では TOP のみ稼働）。
 */
@Composable
fun RootScaffold(initialPeriod: MonthPeriod? = null) {
    val defaultPeriod = remember(initialPeriod) {
        initialPeriod ?: LocalDate.now().let { MonthPeriod(it.year, it.monthValue) }
    }
    var period by remember { mutableStateOf(defaultPeriod) }
    var selected by remember { mutableStateOf(RootTab.TOP) }

    Scaffold(
        // 親 Scaffold は bottomBar だけを持つ。status bar inset は子画面側の
        // TopAppBar が自分で消費するため、ここでは**トップ inset を含めない**。
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar {
                RootTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = selected == tab,
                        onClick = { selected = tab },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { inner ->
        // `inner` には bottomBar 分の bottom padding だけが入っている。
        // トップは子 Scaffold / TopAppBar が自身で inset するのでここでは padding しない。
        Box(modifier = Modifier.fillMaxSize().padding(bottom = inner.calculateBottomPadding())) {
            when (selected) {
                RootTab.TOP -> MonthlyLedgerScreen(
                    period = period,
                    onPeriodChange = { period = it }
                )
                RootTab.CALENDAR -> CalendarScreen(
                    period = period,
                    onPeriodChange = { period = it }
                )
                RootTab.GRAPH -> ExpenseGraphScreen(
                    period = period,
                    onPeriodChange = { period = it }
                )
                RootTab.COLUMNS -> ColumnsScreen()
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(title: String, note: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title)
        Text(note)
    }
}
