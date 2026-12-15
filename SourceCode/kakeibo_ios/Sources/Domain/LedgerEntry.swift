import Foundation

/// View / ViewModel 層が扱うドメイン Entity（値型）。
/// SwiftData の @Model は永続化層に閉じて、ここには出さない。
struct LedgerEntry: Identifiable, Hashable, Sendable {
    let id: String
    let date: YearMonthDay
    let kind: LedgerKind
    let categoryId: Int
    /// 円。正の 64bit 整数。
    let amount: Int64
    let memo: String

    var category: LedgerCategory? { LedgerCategories.find(id: categoryId) }
}

/// 取引日。時刻・タイムゾーンを持たないグレゴリオ暦の年月日。
struct YearMonthDay: Hashable, Comparable, Codable, Sendable, CustomStringConvertible {
    let year: Int
    let month: Int
    let day: Int

    static func < (lhs: YearMonthDay, rhs: YearMonthDay) -> Bool {
        if lhs.year != rhs.year { return lhs.year < rhs.year }
        if lhs.month != rhs.month { return lhs.month < rhs.month }
        return lhs.day < rhs.day
    }

    /// "2027-04-03" のような ISO-8601 文字列との相互変換。
    var description: String {
        String(format: "%04d-%02d-%02d", year, month, day)
    }

    init(year: Int, month: Int, day: Int) {
        self.year = year
        self.month = month
        self.day = day
    }

    init?(isoString: String) {
        let parts = isoString.split(separator: "-")
        guard parts.count == 3,
              let y = Int(parts[0]), let m = Int(parts[1]), let d = Int(parts[2]) else { return nil }
        self.init(year: y, month: m, day: d)
    }
}
