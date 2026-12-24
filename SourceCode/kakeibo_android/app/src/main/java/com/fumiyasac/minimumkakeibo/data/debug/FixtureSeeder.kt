package com.fumiyasac.minimumkakeibo.data.debug

import com.fumiyasac.minimumkakeibo.data.ledger.LedgerRepository
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerEntry
import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerKind
import com.fumiyasac.minimumkakeibo.domain.ledger.MonthPeriod
import com.fumiyasac.minimumkakeibo.domain.ledger.YearMonthDay

/**
 * デバッグ・スクリーンショット収集用のフィクスチャ。
 * 起動 Intent に `seed_fixture=true` が付いているときだけ `MainActivity` から呼ばれ、
 * `ledger-test-cases.json` と同じ 6 件を upsert する。
 *
 * 開発時の画面撮影に使う。通常の起動では何もしない。
 * Intent の値だけで判定し、ビルドの種類では制限していない。
 */
object FixtureSeeder {

    /** `ledger-test-cases.json` の seedEntries と同じ 6 件（2027 年 4 月を中心にしたテスト明細）。 */
    val entries: List<LedgerEntry> = listOf(
        LedgerEntry("E01", YearMonthDay(2027, 3, 31), LedgerKind.EXPENSE, 13,    900L, "前月分"),
        LedgerEntry("E02", YearMonthDay(2027, 4,  1), LedgerKind.INCOME,   1, 200000L, "4月分"),
        LedgerEntry("E03", YearMonthDay(2027, 4,  3), LedgerKind.EXPENSE, 11,   1200L, "八百屋"),
        LedgerEntry("E04", YearMonthDay(2027, 4,  3), LedgerKind.EXPENSE, 12,    800L, "往復"),
        LedgerEntry("E05", YearMonthDay(2027, 4, 30), LedgerKind.EXPENSE, 11,   3000L, "月末の買い物"),
        LedgerEntry("E06", YearMonthDay(2027, 5,  1), LedgerKind.EXPENSE, 11,    600L, "翌月分")
    )

    /** `seed_fixture=true` で起動したときの初期月。2027 年 4 月に固定する。 */
    val initialPeriod: MonthPeriod = MonthPeriod(2027, 4)

    /** 同じ ID の明細があれば上書きする。繰り返し実行しても、件数は増えない。 */
    suspend fun seed(repository: LedgerRepository) {
        entries.forEach { repository.upsert(it) }
    }
}
