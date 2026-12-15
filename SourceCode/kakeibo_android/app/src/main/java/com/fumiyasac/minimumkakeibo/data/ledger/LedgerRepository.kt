package com.fumiyasac.minimumkakeibo.data.ledger

import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * 明細の永続化アクセスを抽象化する interface。
 * ViewModel はこの interface に依存し、テストでは InMemory 実装に差し替える。
 */
interface LedgerRepository {
    fun observeMonth(period: MonthPeriod): Flow<List<LedgerEntry>>
    suspend fun upsert(entry: LedgerEntry)
    suspend fun delete(id: String)
}

/** Room を使った本番実装。 */
class RoomLedgerRepository(
    private val dao: LedgerEntryDao,
    private val clock: () -> Long = { System.currentTimeMillis() }
) : LedgerRepository {

    override fun observeMonth(period: MonthPeriod): Flow<List<LedgerEntry>> =
        dao.observeMonth(
            startInclusive = period.startInclusive.toString(),
            endExclusive = period.endExclusive.toString()
        ).map { list -> list.map { it.toDomain() } }

    override suspend fun upsert(entry: LedgerEntry) {
        dao.upsert(LedgerEntryEntity.fromDomain(entry, clock()))
    }

    override suspend fun delete(id: String) {
        dao.deleteById(id)
    }
}

/** オンメモリ実装。単体テストとプレビュー用。 */
class InMemoryLedgerRepository(seed: List<LedgerEntry> = emptyList()) : LedgerRepository {

    private val storage: MutableStateFlow<Map<String, LedgerEntry>> =
        MutableStateFlow(seed.associateBy { it.id })

    override fun observeMonth(period: MonthPeriod): Flow<List<LedgerEntry>> =
        storage.asStateFlow().map { map ->
            map.values
                .filter { period.contains(it.date) }
                .sortedWith(compareBy({ it.date }, { it.id }))
        }

    override suspend fun upsert(entry: LedgerEntry) {
        storage.update { it + (entry.id to entry) }
    }

    override suspend fun delete(id: String) {
        storage.update { it - id }
    }
}
