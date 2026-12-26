package com.fumiyasac.minimumkakeibo.ui.ledger

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerAmountValidator
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerCategories
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerKind
import com.fumiyasac.minimumkakeibo.domain.receipt.ReceiptCandidate
import com.fumiyasac.minimumkakeibo.domain.ledger.YearMonthDay
import com.fumiyasac.minimumkakeibo.ui.theme.OliveGreen
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerEntryFormDialog(
    initialDate: YearMonthDay,
    editing: LedgerEntry?,
    pickedReceiptUri: Uri?,
    onPickReceiptImage: () -> Unit,
    onReceiptConsumed: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (LedgerEntry) -> Unit
) {
    var kind by remember { mutableStateOf(editing?.kind ?: LedgerKind.EXPENSE) }
    var categoryId by remember {
        mutableStateOf(
            editing?.categoryId
                ?: if (kind == LedgerKind.INCOME) LedgerCategories.income.first().id
                else LedgerCategories.expense.first().id
        )
    }
    var amountText by remember { mutableStateOf(editing?.amount?.toString().orEmpty()) }
    var memo by remember { mutableStateOf(editing?.memo.orEmpty()) }
    var dateText by remember { mutableStateOf((editing?.date ?: initialDate).toString()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showCategoryPicker by remember { mutableStateOf(false) }
    var showKindPicker by remember { mutableStateOf(false) }

    // レシート読み取り用の一時状態
    // PhotoPicker の launcher は親画面側 (MonthlyLedgerScreen / CalendarScreen) で rememberLauncherForActivityResult
    // しておく。AlertDialog の内側に置くと callback が発火しないケースがあるため、ここでは
    // 親から受け取った `pickedReceiptUri` を監視するだけにする。
    val context = LocalContext.current
    var scanning by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<String?>(null) }
    var candidate by remember { mutableStateOf<ReceiptCandidate?>(null) }
    LaunchedEffect(pickedReceiptUri) {
        android.util.Log.i("ReceiptFix", "Dialog LaunchedEffect uri=$pickedReceiptUri")
        val uri = pickedReceiptUri ?: return@LaunchedEffect
        scanError = null
        candidate = null
        scanning = true
        try {
            // Repository 層にまとめた「画像 → 認識済み文字行 → 候補抽出」を 1 コールで呼ぶ。
            // OCR と Extractor の合成責務はここ（UI）ではなく Repository が持つ。
            val repo = (context.applicationContext as com.fumiyasac.minimumkakeibo.MinimumKakeiboApplication)
                .container.receiptRepository
            val scanned = repo.recognizeCandidate(uri)
            if (scanned.shopName == null && scanned.date == null && scanned.amount == null) {
                scanError = "文字を認識できませんでした。もう一度撮影してください。"
            } else {
                candidate = scanned
            }
        } catch (t: Throwable) {
            // 読み取り失敗でも入力中の値は保つ
            scanError = "読み取りに失敗しました: ${t.message ?: "不明なエラー"}"
        } finally {
            scanning = false
            onReceiptConsumed()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editing == null) "明細を追加" else "明細を編集") },
        text = {
            // レシート読み取り候補まで入ると AlertDialog の text スロット高さを超えてしまい、
            // 下側の要素（ボタン・候補・エラー）が画面外にクリップされるため縦スクロールを有効にする。
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 区分
                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = kind.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("区分") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DropdownMenu(expanded = showKindPicker, onDismissRequest = { showKindPicker = false }) {
                        LedgerKind.entries.forEach { k ->
                            DropdownMenuItem(text = { Text(k.label) }, onClick = {
                                kind = k
                                val list = if (k == LedgerKind.INCOME) LedgerCategories.income else LedgerCategories.expense
                                if (list.none { it.id == categoryId }) categoryId = list.first().id
                                showKindPicker = false
                            })
                        }
                    }
                }
                TextButton(onClick = { showKindPicker = true }) { Text("区分を変更") }

                // 日付
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("取引日 (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // カテゴリ
                val categoryList = if (kind == LedgerKind.INCOME) LedgerCategories.income else LedgerCategories.expense
                val currentCategoryLabel = categoryList.firstOrNull { it.id == categoryId }?.label ?: "―"
                OutlinedTextField(
                    value = currentCategoryLabel,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("カテゴリ") },
                    modifier = Modifier.fillMaxWidth()
                )
                TextButton(onClick = { showCategoryPicker = true }) { Text("カテゴリを選ぶ") }
                DropdownMenu(expanded = showCategoryPicker, onDismissRequest = { showCategoryPicker = false }) {
                    categoryList.forEach { c ->
                        DropdownMenuItem(text = { Text(c.label) }, onClick = {
                            categoryId = c.id; showCategoryPicker = false
                        })
                    }
                }

                // 金額
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("金額（円）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // メモ
                OutlinedTextField(
                    value = memo,
                    onValueChange = { memo = it },
                    label = { Text("メモ（任意）") },
                    modifier = Modifier.fillMaxWidth()
                )

                // レシート読み取り（支出のときだけ）
                if (kind == LedgerKind.EXPENSE) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("レシートから読み取る（任意）", color = OliveGreen.Primary)
                    OutlinedButton(
                        onClick = onPickReceiptImage,
                        enabled = !scanning,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (scanning) "読み取り中…" else "レシート画像を選ぶ")
                    }
                    // 診断用: callback が親まで届いているか／scanning に遷移しているかを画面で確認する。
                    Text(
                        "DBG uri=${pickedReceiptUri?.toString()?.take(40) ?: "null"}  scanning=$scanning",
                        color = OliveGreen.Primary
                    )
                    val scanErrorMsg = scanError
                    if (scanErrorMsg != null) {
                        Text(scanErrorMsg, color = OliveGreen.Expense)
                    }
                    val c = candidate
                    if (c != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        val d = c.date
                        if (d != null) {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Text("日付: $d", modifier = Modifier.weight(1f))
                                Button(onClick = { dateText = d.toString() }) { Text("適用") }
                            }
                        } else {
                            Text("日付: 認識できず（手入力してください）")
                        }
                        val a = c.amount
                        if (a != null) {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Text("合計: ${a}円", modifier = Modifier.weight(1f))
                                Button(onClick = { amountText = a.toString() }) { Text("適用") }
                            }
                        } else {
                            Text("合計: 認識できず（手入力してください）")
                        }
                        val s = c.shopName
                        if (s != null) {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Text("店名: $s", modifier = Modifier.weight(1f))
                                Button(onClick = { memo = s }) { Text("メモに") }
                            }
                        } else {
                            Text("店名: 認識できず")
                        }
                    }
                    Text(
                        "画像はサーバーへ送信せず端末内で処理します。候補はあなたが確認して保存するまで明細になりません。",
                        color = OliveGreen.Primary
                    )
                }

                val err = errorMessage
                if (err != null) { Text(err) }
                Spacer(modifier = Modifier.height(4.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val date = YearMonthDay.parseIso(dateText)
                if (date == null) {
                    errorMessage = "日付は YYYY-MM-DD の形式で入力してください"
                    return@TextButton
                }
                when (val result = LedgerAmountValidator.validate(amountText)) {
                    is LedgerAmountValidator.Result.Failure -> errorMessage = result.message
                    is LedgerAmountValidator.Result.Success -> {
                        val entry = LedgerEntry(
                            id = editing?.id ?: UUID.randomUUID().toString(),
                            date = date,
                            kind = kind,
                            categoryId = categoryId,
                            amount = result.value,
                            memo = memo.trim()
                        )
                        onSave(entry)
                    }
                }
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("キャンセル") } }
    )
}
