package com.fumiyasac.minimumkakeibo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * オリーブグリーン基調のカラーパレット。iOS 側 OliveGreen と対応する命名にしている。
 * - Primary: 主要操作（タブ・ナビ・FABなど）
 * - Accent: 強めの差し色（ハイライト・リンク）
 * - Selection: 淡い緑（カレンダーのマスの枠線、配色の primaryContainer と surfaceVariant）
 * - Surface: カード面
 * - Background: 画面地色
 * - Divider: セパレータ
 * - Muted: 補助テキスト
 * - Income/Expense: 収支の色（文字と符号でも区別する）
 */
object OliveGreen {
    val Primary    = Color(0xFF336633)
    val OnPrimary  = Color.White
    val Accent     = Color(0xFF55904D)
    val Selection  = Color(0xFFDBE8CC)
    val Surface    = Color.White
    val Background = Color(0xFFF7F7F0)
    val Divider    = Color(0xFFE0E6D7)
    val Muted      = Color(0xFF707666)
    val Income     = Color(0xFF1C5E22)
    val Expense    = Color(0xFF7E3333)
}

private val OliveColorScheme = lightColorScheme(
    primary = OliveGreen.Primary,
    onPrimary = OliveGreen.OnPrimary,
    primaryContainer = OliveGreen.Selection,
    onPrimaryContainer = OliveGreen.Primary,
    secondary = OliveGreen.Accent,
    tertiary = OliveGreen.Income,
    background = OliveGreen.Background,
    surface = OliveGreen.Surface,
    surfaceVariant = OliveGreen.Selection,
    onSurface = Color(0xFF1C1F18),
    onSurfaceVariant = OliveGreen.Muted,
    outline = OliveGreen.Divider,
    error = OliveGreen.Expense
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
