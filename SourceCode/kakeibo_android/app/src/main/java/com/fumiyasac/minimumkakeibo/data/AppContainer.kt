package com.fumiyasac.minimumkakeibo.data

import android.content.Context

/** 画面・ViewModel が参照する依存のまとめ。 */
interface AppContainer {
    val ledgerRepository: LedgerRepository
    val columnsRepository: ColumnsRepository
}

class DefaultAppContainer(context: Context) : AppContainer {
    private val database: MinimumKakeiboDatabase = MinimumKakeiboDatabase.build(context)
    override val ledgerRepository: LedgerRepository = RoomLedgerRepository(database.ledgerEntryDao())
    override val columnsRepository: ColumnsRepository = RetrofitColumnsRepository()
}
