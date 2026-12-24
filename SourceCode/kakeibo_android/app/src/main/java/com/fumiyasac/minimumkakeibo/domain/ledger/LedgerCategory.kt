package com.fumiyasac.minimumkakeibo.domain.ledger

/** 収支区分。表示でも符号でも区別する。 */
enum class LedgerKind(val label: String, val sign: Int) {
    INCOME("収入", 1),
    EXPENSE("支出", -1);

    val storageValue: String get() = name.lowercase()

    companion object {
        fun fromStorageValue(value: String): LedgerKind =
            entries.firstOrNull { it.storageValue == value } ?: EXPENSE
    }
}

/**
 * カテゴリ。ID・日本語ラベル・色の定義を両OSでそろえる（ledger-test-cases.json と一致）。現在のグラフの配色には使っていない。
 */
data class LedgerCategory(
    val id: Int,
    val kind: LedgerKind,
    val label: String,
    val colorHex: String
)

object LedgerCategories {
    val income: List<LedgerCategory> = listOf(
        LedgerCategory(1, LedgerKind.INCOME, "給与",       "#2E7D32"),
        LedgerCategory(2, LedgerKind.INCOME, "その他収入", "#66BB6A")
    )

    val expense: List<LedgerCategory> = listOf(
        LedgerCategory(11, LedgerKind.EXPENSE, "食費",       "#1B5E20"),
        LedgerCategory(12, LedgerKind.EXPENSE, "交通費",     "#558B2F"),
        LedgerCategory(13, LedgerKind.EXPENSE, "日用品",     "#9E9D24"),
        LedgerCategory(14, LedgerKind.EXPENSE, "住居費",     "#827717"),
        LedgerCategory(15, LedgerKind.EXPENSE, "その他支出", "#4E342E")
    )

    val all: List<LedgerCategory> = income + expense

    fun find(id: Int): LedgerCategory? = all.firstOrNull { it.id == id }
}
