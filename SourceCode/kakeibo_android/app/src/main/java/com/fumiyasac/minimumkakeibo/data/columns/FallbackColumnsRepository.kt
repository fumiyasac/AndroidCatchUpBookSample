package com.fumiyasac.minimumkakeibo.data.columns

import com.fumiyasac.minimumkakeibo.domain.columns.SavingColumn

/**
 * 本命 ([RetrofitColumnsRepository]) を試し、失敗したら予備 ([BundledColumnsRepository]) に
 * 無音で切り替えるデコレータ。
 *
 * 書籍サンプルの `ColumnsScreen` は **UiState.Failed** を表示しないで済むようになり、
 * kakeibo_backend が立っていない実機でも `assets/mock-columns.json` の内容が描画される。
 *
 * `Failed` に遷移するのは、本命も予備も両方失敗した場合（例: バンドルが読めない等）だけ。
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
