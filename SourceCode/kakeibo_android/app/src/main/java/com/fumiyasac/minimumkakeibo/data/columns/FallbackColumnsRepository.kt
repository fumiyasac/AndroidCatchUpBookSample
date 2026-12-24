package com.fumiyasac.minimumkakeibo.data.columns

import com.fumiyasac.minimumkakeibo.domain.columns.SavingColumn

/**
 * 本命（[RetrofitColumnsRepository]）を試し、失敗したら予備（[BundledColumnsRepository]）へ
 * 切り替えるデコレータ。切り替えたことは、呼び出し元には伝えない。
 *
 * サーバーに接続できない場合も、同梱した `assets/mock-columns.json` の記事を一覧に表示できる。
 * 失敗の理由は区別しない。コルーチンの取り消しによる例外でも、予備へ切り替える。
 *
 * 予備は、読み込みに失敗すると空のリストを返す。そのため標準の構成では、両方失敗しても `Failed` ではなく `Empty` になる。
 */
class FallbackColumnsRepository(
    private val primary: ColumnsRepository,
    private val fallback: ColumnsRepository
) : ColumnsRepository {

    override suspend fun fetchColumns(): List<SavingColumn> = try {
        primary.fetchColumns()
    } catch (_: Throwable) {
        fallback.fetchColumns()
    }

    override suspend fun fetchColumn(id: String): SavingColumn = try {
        primary.fetchColumn(id)
    } catch (_: Throwable) {
        fallback.fetchColumn(id)
    }
}
