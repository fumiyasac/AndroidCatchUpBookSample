package com.fumiyasac.minimumkakeibo

import app.cash.turbine.test
import com.fumiyasac.minimumkakeibo.data.columns.ColumnsRepository
import com.fumiyasac.minimumkakeibo.domain.columns.ColumnsSorter
import com.fumiyasac.minimumkakeibo.domain.columns.SavingColumn
import com.fumiyasac.minimumkakeibo.ui.columns.ColumnsUiState
import com.fumiyasac.minimumkakeibo.ui.columns.ColumnsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ColumnsViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After  fun tearDown() { Dispatchers.resetMain() }

    /**
     * 並べ替えは Repository の責務なので、Fake も `ColumnsSorter.sortedForDisplay` を適用して返す。
     * ViewModel が、その順序のまま状態へ反映することを検証する。
     */
    @Test
    fun `Repositoryが公開日降順ID昇順に並び替えて返す`() = runTest(dispatcher) {
        val fixture = TestCaseLoader.load()
        val expected = fixture.cases.columnsOrder.expectedIdsInDisplayOrder
        val shuffled = listOf(
            SavingColumn("C003", "t3", "s3", "b3", "2027-02-20"),
            SavingColumn("C001", "t1", "s1", "b1", "2027-03-28"),
            SavingColumn("C005", "t5", "s5", "b5", "2027-01-24"),
            SavingColumn("C002", "t2", "s2", "b2", "2027-03-14"),
            SavingColumn("C004", "t4", "s4", "b4", "2027-02-05")
        )
        val repo = object : ColumnsRepository {
            // Fake は「Repository の責務（並び替え）」も再現する。
            override suspend fun fetchColumns(): List<SavingColumn> =
                ColumnsSorter.sortedForDisplay(shuffled)
            override suspend fun fetchColumn(id: String): SavingColumn = shuffled.first { it.id == id }
        }
        val vm = ColumnsViewModel(repo)
        vm.uiState.test {
            val loaded = awaitLoaded(this)
            assertEquals(expected, loaded.columns.map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** ドメインの並び替え関数そのものの検証（Repository 実装に依存しない）。 */
    @Test
    fun `ColumnsSorterは共通テストの期待順に並べる`() {
        val fixture = TestCaseLoader.load()
        val shuffled = listOf(
            SavingColumn("C003", "t3", "s3", "b3", "2027-02-20"),
            SavingColumn("C001", "t1", "s1", "b1", "2027-03-28"),
            SavingColumn("C005", "t5", "s5", "b5", "2027-01-24"),
            SavingColumn("C002", "t2", "s2", "b2", "2027-03-14"),
            SavingColumn("C004", "t4", "s4", "b4", "2027-02-05")
        )
        assertEquals(
            fixture.cases.columnsOrder.expectedIdsInDisplayOrder,
            ColumnsSorter.sortedForDisplay(shuffled).map { it.id }
        )
    }

    @Test
    fun `0件なら Empty 状態になる`() = runTest(dispatcher) {
        val repo = object : ColumnsRepository {
            override suspend fun fetchColumns(): List<SavingColumn> = emptyList()
            override suspend fun fetchColumn(id: String): SavingColumn = throw RuntimeException("not found")
        }
        val vm = ColumnsViewModel(repo)
        vm.uiState.test {
            var seenEmpty = false
            while (!seenEmpty) {
                val item = awaitItem()
                if (item is ColumnsUiState.Empty) seenEmpty = true
            }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `失敗時は Failed_再試行で Loaded に戻れる`() = runTest(dispatcher) {
        var count = 0
        val successPayload = listOf(SavingColumn("C001", "t", "s", "b", "2027-03-28"))
        val repo = object : ColumnsRepository {
            override suspend fun fetchColumns(): List<SavingColumn> {
                count += 1
                if (count == 1) throw RuntimeException("boom")
                return successPayload
            }
            override suspend fun fetchColumn(id: String): SavingColumn = throw RuntimeException("not found")
        }
        val vm = ColumnsViewModel(repo)
        vm.uiState.test {
            // 1回目: Failed になるのを待つ
            var failed: ColumnsUiState.Failed? = null
            while (failed == null) {
                val item = awaitItem()
                if (item is ColumnsUiState.Failed) failed = item
            }
            assertNotNull(failed!!.message)

            // 2回目: reload → Loaded
            vm.reload()
            var loaded: ColumnsUiState.Loaded? = null
            while (loaded == null) {
                val item = awaitItem()
                if (item is ColumnsUiState.Loaded) loaded = item
            }
            assertEquals(listOf("C001"), loaded!!.columns.map { it.id })
            cancelAndIgnoreRemainingEvents()
        }
    }

    private suspend fun awaitLoaded(
        turbine: app.cash.turbine.ReceiveTurbine<ColumnsUiState>
    ): ColumnsUiState.Loaded {
        while (true) {
            val item = turbine.awaitItem()
            if (item is ColumnsUiState.Loaded) return item
        }
    }
}
