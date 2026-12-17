import Foundation

/// デバッグ・スクリーンショット収集用のフィクスチャ。
/// `--seed-fixture` 起動引数が付いているときだけ `MinimumKakeiboApp.init` から呼ばれ、
/// `ledger-test-cases.json` と同じ 6 件を upsert する。
///
/// 書籍の本編では「本番起動時はユーザーが自分で明細を増やす」挙動なので、この seeder は
/// 開発時のスクショ用途に限定して使う。
@MainActor
enum FixtureSeeder {

    /// `ledger-test-cases.json` の seedEntries と同じ 6 件（April 2027 を軸にしたテスト明細）。
    static let entries: [LedgerEntry] = [
        LedgerEntry(id: "E01", date: YearMonthDay(year: 2027, month: 3, day: 31),
                    kind: .expense, categoryId: 13, amount:    900, memo: "前月分"),
        LedgerEntry(id: "E02", date: YearMonthDay(year: 2027, month: 4, day:  1),
                    kind: .income,  categoryId:  1, amount: 200000, memo: "4月分"),
        LedgerEntry(id: "E03", date: YearMonthDay(year: 2027, month: 4, day:  3),
                    kind: .expense, categoryId: 11, amount:   1200, memo: "八百屋"),
        LedgerEntry(id: "E04", date: YearMonthDay(year: 2027, month: 4, day:  3),
                    kind: .expense, categoryId: 12, amount:    800, memo: "往復"),
        LedgerEntry(id: "E05", date: YearMonthDay(year: 2027, month: 4, day: 30),
                    kind: .expense, categoryId: 11, amount:   3000, memo: "月末の買い物"),
        LedgerEntry(id: "E06", date: YearMonthDay(year: 2027, month: 5, day:  1),
                    kind: .expense, categoryId: 11, amount:    600, memo: "翌月分")
    ]

    /// フィクスチャが要求されているかどうか。
    static var isRequested: Bool {
        ProcessInfo.processInfo.arguments.contains("--seed-fixture")
    }

    /// `--seed-fixture` 起動時に表示を合わせたい初期月。ここは 2027 年 4 月に固定する。
    static let initialPeriod: MonthPeriod = MonthPeriod(year: 2027, month: 4)

    /// 既存の同 id を upsert で上書きする。重複実行しても破壊しない。
    static func seed(into repository: any LedgerRepository) {
        for entry in entries {
            try? repository.upsert(entry)
        }
    }
}
