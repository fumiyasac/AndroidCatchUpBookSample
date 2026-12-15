package com.fumiyasac.minimumkakeibo.data

import android.content.Context
import com.fumiyasac.minimumkakeibo.domain.PasscodeStore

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
