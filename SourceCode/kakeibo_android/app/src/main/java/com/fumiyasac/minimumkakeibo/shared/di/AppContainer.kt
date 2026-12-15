package com.fumiyasac.minimumkakeibo.shared.di

import android.content.Context
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeStore
import com.fumiyasac.minimumkakeibo.data.columns.ColumnsRepository
import com.fumiyasac.minimumkakeibo.data.columns.RetrofitColumnsRepository
import com.fumiyasac.minimumkakeibo.data.ledger.LedgerRepository
import com.fumiyasac.minimumkakeibo.data.ledger.MinimumKakeiboDatabase
import com.fumiyasac.minimumkakeibo.data.ledger.RoomLedgerRepository
import com.fumiyasac.minimumkakeibo.data.passcode.KeystorePasscodeStore
/** 画面・ViewModel が参照する依存のまとめ。 */
interface AppContainer {
    val ledgerRepository: LedgerRepository
    val columnsRepository: ColumnsRepository
    val passcodeStore: PasscodeStore
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val database: MinimumKakeiboDatabase = MinimumKakeiboDatabase.build(context)
    override val ledgerRepository: LedgerRepository = RoomLedgerRepository(database.ledgerEntryDao())
    override val columnsRepository: ColumnsRepository = RetrofitColumnsRepository()
    override val passcodeStore: PasscodeStore = KeystorePasscodeStore(context)
}
