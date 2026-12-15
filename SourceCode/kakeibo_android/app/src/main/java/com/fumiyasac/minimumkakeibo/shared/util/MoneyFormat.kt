package com.fumiyasac.minimumkakeibo.shared.util

import java.text.NumberFormat
import java.util.Locale

/**
 * 円表示の共通フォーマッタ。
 * UI 層のどの feature パッケージからも参照する唯一の表示変換。
 */
fun formatYen(amount: Long): String =
    NumberFormat.getNumberInstance(Locale.JAPAN).format(amount) + "円"
