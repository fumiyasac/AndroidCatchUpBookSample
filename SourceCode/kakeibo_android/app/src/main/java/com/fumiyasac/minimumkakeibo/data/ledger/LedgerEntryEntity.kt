package com.fumiyasac.minimumkakeibo.data.ledger

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerKind
import com.fumiyasac.minimumkakeibo.domain.ledger.YearMonthDay
/**
 * Room の永続化 Entity。この型はデータ層に閉じ、View/ViewModel には LedgerEntry（ドメイン）に変換してから渡す。
 */
@Entity(tableName = "ledger_entries")
data class LedgerEntryEntity(
    @PrimaryKey val id: String,
    /** 取引日。YYYY-MM-DD の ISO-8601 文字列で保存する（タイムゾーンの影響を受けないため）。 */
    @ColumnInfo(name = "transaction_date") val transactionDate: String,
    @ColumnInfo(name = "kind") val kind: String,
    @ColumnInfo(name = "category_id") val categoryId: Int,
    @ColumnInfo(name = "amount") val amount: Long,
    @ColumnInfo(name = "memo") val memo: String,
    @ColumnInfo(name = "created_at_epoch_ms") val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms") val updatedAtEpochMs: Long
) {
    fun toDomain(): LedgerEntry = LedgerEntry(
        id = id,
        date = YearMonthDay.parseIso(transactionDate) ?: YearMonthDay(1970, 1, 1),
        kind = LedgerKind.fromStorageValue(kind),
        categoryId = categoryId,
        amount = amount,
        memo = memo
    )

    companion object {
        fun fromDomain(entry: LedgerEntry, nowEpochMs: Long): LedgerEntryEntity = LedgerEntryEntity(
            id = entry.id,
            transactionDate = entry.date.toString(),
            kind = entry.kind.storageValue,
            categoryId = entry.categoryId,
            amount = entry.amount,
            memo = entry.memo,
            createdAtEpochMs = nowEpochMs,
            updatedAtEpochMs = nowEpochMs
        )
    }
}
