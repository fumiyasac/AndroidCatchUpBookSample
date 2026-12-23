package com.fumiyasac.minimumkakeibo.data.columns

import android.content.Context
import com.fumiyasac.minimumkakeibo.domain.columns.ColumnsSorter
import com.fumiyasac.minimumkakeibo.domain.columns.SavingColumn
import kotlinx.serialization.json.Json

/**
 * `assets/mock-columns.json` を唯一のソースにする DataSource。
 * `kakeibo_backend/src/generate-db.ts` が `SourceCode/mock-columns.json` を書き出し、
 * `app/build.gradle.kts` の `copyMockColumns` タスクが assets 配下に載せる。
 */
class BundledColumnsDataSource(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    fun load(): List<SavingColumn> {
        return runCatching {
            context.applicationContext.assets.open("mock-columns.json").use { stream ->
                val text = stream.bufferedReader(Charsets.UTF_8).readText()
                json.decodeFromString(
                    kotlinx.serialization.builtins.ListSerializer(SavingColumn.serializer()),
                    text
                )
            }
        }.getOrDefault(emptyList())
    }
}

/**
 * アプリにバンドルされた mock-columns.json を返す ColumnsRepository。
 * 実機で kakeibo_backend に到達できない場面で [FallbackColumnsRepository] の
 * 2 番手として呼ばれる。HTTP 側と形を揃えて `ColumnsSorter.sortedForDisplay` を通す。
 */
class BundledColumnsRepository(
    private val dataSource: BundledColumnsDataSource
) : ColumnsRepository {

    override suspend fun fetchColumns(): List<SavingColumn> =
        ColumnsSorter.sortedForDisplay(dataSource.load())

    override suspend fun fetchColumn(id: String): SavingColumn =
        dataSource.load().firstOrNull { it.id == id }
            ?: throw NoSuchElementException("column not found: $id")
}
