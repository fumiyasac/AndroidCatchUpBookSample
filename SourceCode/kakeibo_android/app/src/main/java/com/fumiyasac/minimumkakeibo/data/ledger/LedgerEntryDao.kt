package com.fumiyasac.minimumkakeibo.data.ledger

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LedgerEntryDao {

    @Query("SELECT * FROM ledger_entries ORDER BY transaction_date ASC, id ASC")
    fun observeAll(): Flow<List<LedgerEntryEntity>>

    @Query(
        "SELECT * FROM ledger_entries " +
            "WHERE transaction_date >= :startInclusive AND transaction_date < :endExclusive " +
            "ORDER BY transaction_date ASC, id ASC"
    )
    fun observeMonth(startInclusive: String, endExclusive: String): Flow<List<LedgerEntryEntity>>

    @Query("SELECT * FROM ledger_entries WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): LedgerEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LedgerEntryEntity)

    @Query("DELETE FROM ledger_entries WHERE id = :id")
    suspend fun deleteById(id: String)
}
