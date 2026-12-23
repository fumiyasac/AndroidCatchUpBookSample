package com.fumiyasac.minimumkakeibo

import com.fumiyasac.minimumkakeibo.data.columns.ColumnsRepository
import com.fumiyasac.minimumkakeibo.data.columns.FallbackColumnsRepository
import com.fumiyasac.minimumkakeibo.domain.columns.SavingColumn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

/**
 * [FallbackColumnsRepository] が本命・予備の優先順位を守ることを確認する。
 * iOS 側 FallbackColumnsRepositoryTests と同じ 3 ケースをカバーする。
 */
class FallbackColumnsRepositoryTest {

    private val primaryPayload = listOf(
        SavingColumn("P1", "primary", "p", "p", "2027-04-03")
    )
    private val fallbackPayload = listOf(
        SavingColumn("F1", "fallback", "f", "f", "2027-04-03")
    )

    @Test
    fun `本命が成功すれば本命の結果を返し_予備には問い合わせない`() = runTest {
        val repo = FallbackColumnsRepository(
            primary = object : ColumnsRepository {
                override suspend fun fetchColumns() = primaryPayload
                override suspend fun fetchColumn(id: String) = primaryPayload.first()
            },
            fallback = object : ColumnsRepository {
                override suspend fun fetchColumns(): List<SavingColumn> {
                    fail("予備が呼ばれてはいけない")
                    return emptyList()
                }
                override suspend fun fetchColumn(id: String): SavingColumn {
                    fail("予備が呼ばれてはいけない")
                    throw AssertionError()
                }
            }
        )
        assertEquals(listOf("P1"), repo.fetchColumns().map { it.id })
    }

    @Test
    fun `本命が失敗したら予備に切り替わる`() = runTest {
        val repo = FallbackColumnsRepository(
            primary = object : ColumnsRepository {
                override suspend fun fetchColumns(): List<SavingColumn> =
                    throw RuntimeException("network down")
                override suspend fun fetchColumn(id: String): SavingColumn =
                    throw RuntimeException("network down")
            },
            fallback = object : ColumnsRepository {
                override suspend fun fetchColumns() = fallbackPayload
                override suspend fun fetchColumn(id: String) = fallbackPayload.first { it.id == id }
            }
        )
        assertEquals(listOf("F1"), repo.fetchColumns().map { it.id })
    }

    @Test(expected = RuntimeException::class)
    fun `本命予備ともに失敗したら予備のエラーを投げる`() = runTest {
        val repo = FallbackColumnsRepository(
            primary = object : ColumnsRepository {
                override suspend fun fetchColumns(): List<SavingColumn> =
                    throw RuntimeException("network down")
                override suspend fun fetchColumn(id: String): SavingColumn =
                    throw RuntimeException("network down")
            },
            fallback = object : ColumnsRepository {
                override suspend fun fetchColumns(): List<SavingColumn> =
                    throw RuntimeException("bundle corrupt")
                override suspend fun fetchColumn(id: String): SavingColumn =
                    throw RuntimeException("bundle corrupt")
            }
        )
        repo.fetchColumns()
    }
}
