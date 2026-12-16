package com.fumiyasac.minimumkakeibo.shared.di

import android.content.Context
import com.fumiyasac.minimumkakeibo.data.columns.ColumnsHttpDataSource
import com.fumiyasac.minimumkakeibo.data.columns.ColumnsRepository
import com.fumiyasac.minimumkakeibo.data.columns.RetrofitColumnsRepository
import com.fumiyasac.minimumkakeibo.data.ledger.LedgerRepository
import com.fumiyasac.minimumkakeibo.data.ledger.MinimumKakeiboDatabase
import com.fumiyasac.minimumkakeibo.data.ledger.RoomLedgerRepository
import com.fumiyasac.minimumkakeibo.data.passcode.KeystorePasscodeDataSource
import com.fumiyasac.minimumkakeibo.data.passcode.KeystorePasscodeStore
import com.fumiyasac.minimumkakeibo.data.receipt.DefaultReceiptRepository
import com.fumiyasac.minimumkakeibo.data.receipt.MlKitTextRecognizer
import com.fumiyasac.minimumkakeibo.data.receipt.ReceiptRepository
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeStore

/**
 * 画面・ViewModel が参照する依存のまとめ。
 * 4 層 MVVM の Composition Root：ここで DataSource → Repository の順に組み立てる。
 */
interface AppContainer {
    val ledgerRepository: LedgerRepository
    val columnsRepository: ColumnsRepository
    val passcodeStore: PasscodeStore
    val receiptRepository: ReceiptRepository
}

class DefaultAppContainer(context: Context) : AppContainer {
    // DataSource（I/O 層）をまず組み立てる
    private val database: MinimumKakeiboDatabase = MinimumKakeiboDatabase.build(context)
    private val ledgerDao = database.ledgerEntryDao()
    private val columnsDataSource = ColumnsHttpDataSource()
    private val passcodeDataSource = KeystorePasscodeDataSource(context)
    private val textRecognizer = MlKitTextRecognizer(context.applicationContext)

    // Repository（翻訳・合成層）は DataSource を受け取って組み立てる
    override val ledgerRepository: LedgerRepository = RoomLedgerRepository(ledgerDao)
    override val columnsRepository: ColumnsRepository = RetrofitColumnsRepository(columnsDataSource)
    override val passcodeStore: PasscodeStore = KeystorePasscodeStore(passcodeDataSource)
    override val receiptRepository: ReceiptRepository = DefaultReceiptRepository(textRecognizer)
}
