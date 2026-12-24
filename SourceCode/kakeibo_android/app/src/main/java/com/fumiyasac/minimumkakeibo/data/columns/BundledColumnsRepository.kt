package com.fumiyasac.minimumkakeibo.data.columns

import android.content.Context
import com.fumiyasac.minimumkakeibo.domain.columns.ColumnsSorter
import com.fumiyasac.minimumkakeibo.domain.columns.SavingColumn
import kotlinx.serialization.json.Json

/**
 * `assets/mock-columns.json` を読み込む DataSource。読み込めない場合は空のリストを返す。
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
 * サーバーに接続できないとき、[FallbackColumnsRepository] の予備として呼ばれる。
 * HTTP 側と同じく、`ColumnsSorter.sortedForDisplay` で並べ替えてから返す。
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
