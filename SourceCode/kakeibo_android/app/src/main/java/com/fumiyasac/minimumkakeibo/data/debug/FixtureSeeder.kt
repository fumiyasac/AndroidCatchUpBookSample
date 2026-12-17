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
 * 本編の挙動は「本番起動時はユーザーが自分で明細を増やす」なので、この seeder は
 * 開発時のスクショ用途に限定する。
 */
object FixtureSeeder {

    /** `ledger-test-cases.json` の seedEntries と同じ 6 件（April 2027 を軸にしたテスト明細）。 */
    val entries: List<LedgerEntry> = listOf(
        LedgerEntry("E01", YearMonthDay(2027, 3, 31), LedgerKind.EXPENSE, 13,    900L, "前月分"),
        LedgerEntry("E02", YearMonthDay(2027, 4,  1), LedgerKind.INCOME,   1, 200000L, "4月分"),
        LedgerEntry("E03", YearMonthDay(2027, 4,  3), LedgerKind.EXPENSE, 11,   1200L, "八百屋"),
        LedgerEntry("E04", YearMonthDay(2027, 4,  3), LedgerKind.EXPENSE, 12,    800L, "往復"),
        LedgerEntry("E05", YearMonthDay(2027, 4, 30), LedgerKind.EXPENSE, 11,   3000L, "月末の買い物"),
        LedgerEntry("E06", YearMonthDay(2027, 5,  1), LedgerKind.EXPENSE, 11,    600L, "翌月分")
    )

    /** `--seed-fixture` 起動時に表示を合わせたい初期月。ここは 2027 年 4 月に固定する。 */
    val initialPeriod: MonthPeriod = MonthPeriod(2027, 4)

    /** 既存の同 id を upsert で上書きする。重複実行しても破壊しない。 */
    suspend fun seed(repository: LedgerRepository) {
        entries.forEach { repository.upsert(it) }
    }
}
