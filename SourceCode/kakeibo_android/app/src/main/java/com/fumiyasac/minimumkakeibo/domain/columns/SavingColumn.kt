package com.fumiyasac.minimumkakeibo.domain.columns

import kotlinx.serialization.Serializable

/**
 * ミニコラム記事。バックエンドの SavingColumn（kakeibo_backend/src/types.ts）と 1 対 1 で、
 * Retrofit + kotlinx.serialization の DTO としてそのまま使う。
 */
@Serializable
data class SavingColumn(
    val id: String,
    val title: String,
    val summary: String,
    val body: String,
    /** 公開日。取引日と同じ ISO-8601 の YYYY-MM-DD。 */
    val publishedOn: String
)

/**
 * 表示順の並べ替えロジック。
 * - 公開日降順（新しい順）
 * - 同日なら ID 昇順
 */
object ColumnsSorter {
    fun sortedForDisplay(columns: List<SavingColumn>): List<SavingColumn> =
        columns.sortedWith(compareByDescending<SavingColumn> { it.publishedOn }.thenBy { it.id })
}
