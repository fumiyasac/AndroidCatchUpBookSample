package com.fumiyasac.minimumkakeibo.domain.ledger

/**
 * View / ViewModel 層が扱うドメイン Entity（値型）。
 * Room の @Entity は永続化層に閉じて、ここには出さない。
 */
data class LedgerEntry(
    val id: String,
    val date: YearMonthDay,
    val kind: LedgerKind,
    val categoryId: Int,
    /** 円。正の 64bit 整数。 */
    val amount: Long,
    val memo: String
) {
    val category: LedgerCategory? get() = LedgerCategories.find(categoryId)
}

/** 取引日。時刻・タイムゾーンを持たないグレゴリオ暦の年月日。 */
data class YearMonthDay(val year: Int, val month: Int, val day: Int) : Comparable<YearMonthDay> {

    override fun compareTo(other: YearMonthDay): Int {
        if (year != other.year) return year.compareTo(other.year)
        if (month != other.month) return month.compareTo(other.month)
        return day.compareTo(other.day)
    }

    /** "2027-04-03" のような ISO-8601 文字列表現。 */
    override fun toString(): String = "%04d-%02d-%02d".format(year, month, day)

    companion object {
        fun parseIso(value: String): YearMonthDay? {
            val parts = value.split('-')
            if (parts.size != 3) return null
            val y = parts[0].toIntOrNull() ?: return null
            val m = parts[1].toIntOrNull() ?: return null
            val d = parts[2].toIntOrNull() ?: return null
            return YearMonthDay(y, m, d)
        }
    }
}
