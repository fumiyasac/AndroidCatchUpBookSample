package com.fumiyasac.minimumkakeibo.data.columns

import com.fumiyasac.minimumkakeibo.domain.columns.ColumnsSorter
import com.fumiyasac.minimumkakeibo.domain.columns.SavingColumn
import retrofit2.HttpException

/**
 * コラム Repository の抽象。4 層 MVVM の Repository 層。
 * ViewModel はこの interface にのみ依存し、テストでは Fake 実装に差し替える。
 */
interface ColumnsRepository {
    suspend fun fetchColumns(): List<SavingColumn>
    suspend fun fetchColumn(id: String): SavingColumn
}

/**
 * 本番実装。`ColumnsHttpDataSource` から受け取った一覧を `ColumnsSorter.sortedForDisplay` で並べ替えて返す。
 * `SavingColumn` は DTO とドメイン型を兼ねるため、型の変換は行わない。
 */
class RetrofitColumnsRepository(
    private val dataSource: ColumnsHttpDataSource
) : ColumnsRepository {

    constructor(baseUrl: String = "http://10.0.2.2:3000/") : this(ColumnsHttpDataSource(baseUrl))

    override suspend fun fetchColumns(): List<SavingColumn> =
        ColumnsSorter.sortedForDisplay(dataSource.fetchAll())

    override suspend fun fetchColumn(id: String): SavingColumn =
        dataSource.fetchOne(id)
}

/** 例外を画面表示用の文言へ変換する。HTTP のエラーは状態コードで分け、それ以外は通信の失敗として扱う。 */
fun Throwable.toColumnsErrorMessage(): String = when {
    this is HttpException && code() == 404 -> "記事が見つかりませんでした。"
    this is HttpException -> "APIがエラーを返しました（HTTP ${code()}）。"
    else -> "通信に失敗しました。接続先を確認してください。"
}
