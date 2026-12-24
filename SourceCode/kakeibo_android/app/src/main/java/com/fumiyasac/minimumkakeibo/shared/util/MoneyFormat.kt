package com.fumiyasac.minimumkakeibo.shared.util

import java.text.NumberFormat
import java.util.Locale

/**
 * 円表示の共通フォーマッタ。TOP・カレンダー・グラフの各画面で使う。
 * PDF の組版（ExpensePdfRenderer）は、同じ書式の private 関数を別に持つ。
 */
fun formatYen(amount: Long): String =
    NumberFormat.getNumberInstance(Locale.JAPAN).format(amount) + "円"
