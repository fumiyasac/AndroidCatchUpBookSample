package com.fumiyasac.minimumkakeibo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** オリーブグリーン基調のパレット。 */
object OliveGreen {
    val Primary = Color(0xFF336633)
    val OnPrimary = Color.White
    val Selection = Color(0xFFDBE8CC)
    val Background = Color(0xFFF7F7F0)
    val Expense = Color(0xFF7E3333)
    val Income = Color(0xFF1C5E22)
}

private val OliveColorScheme = lightColorScheme(
    primary = OliveGreen.Primary,
    onPrimary = OliveGreen.OnPrimary,
    secondary = OliveGreen.Selection,
    background = OliveGreen.Background,
    surface = OliveGreen.Background
)

@Composable
fun MinimumKakeiboTheme(
    content: @Composable () -> Unit
) {
    // 書籍サンプルではダーク対応を外し、オリーブ単色に揃える。
    @Suppress("UNUSED_VARIABLE")
    val dark = isSystemInDarkTheme()
    MaterialTheme(colorScheme = OliveColorScheme, content = content)
}
