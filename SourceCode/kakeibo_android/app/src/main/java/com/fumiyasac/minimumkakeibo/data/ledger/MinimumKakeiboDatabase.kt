package com.fumiyasac.minimumkakeibo.data.ledger

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [LedgerEntryEntity::class], version = 1, exportSchema = false)
abstract class MinimumKakeiboDatabase : RoomDatabase() {
    abstract fun ledgerEntryDao(): LedgerEntryDao

    companion object {
        fun build(context: Context): MinimumKakeiboDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                MinimumKakeiboDatabase::class.java,
                "minimum_kakeibo.db"
            ).build()
    }
}
