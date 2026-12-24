import Foundation
import SwiftData

/// SwiftData の永続化モデル。この型はデータ層に閉じ、View/ViewModel には LedgerEntry（値型）に変換してから渡す。
@Model
final class LedgerEntryModel {
    @Attribute(.unique) var id: String
    /// 取引日。保存した時点の端末のタイムゾーンで 00:00 となる Date として持つ。
    var transactionDate: Date
    var kindRawValue: String
    var categoryId: Int
    var amount: Int64
    var memo: String
    var createdAt: Date
    var updatedAt: Date

    init(
        id: String,
        transactionDate: Date,
        kindRawValue: String,
        categoryId: Int,
        amount: Int64,
        memo: String,
        createdAt: Date = Date(),
        updatedAt: Date = Date()
    ) {
        self.id = id
        self.transactionDate = transactionDate
        self.kindRawValue = kindRawValue
        self.categoryId = categoryId
        self.amount = amount
        self.memo = memo
        self.createdAt = createdAt
        self.updatedAt = updatedAt
    }
}

extension LedgerEntryModel {
    /// ドメイン Entity への変換。
    func toDomain() -> LedgerEntry {
        LedgerEntry(
            id: id,
            date: YearMonthDay(date: transactionDate),
            kind: LedgerKind(rawValue: kindRawValue) ?? .expense,
            categoryId: categoryId,
            amount: amount,
            memo: memo
        )
    }

    /// ドメイン Entity → 永続化モデル（新規作成用）。
    static func fromDomain(_ entry: LedgerEntry) -> LedgerEntryModel {
        LedgerEntryModel(
            id: entry.id,
            transactionDate: entry.date.toDate(),
            kindRawValue: entry.kind.rawValue,
            categoryId: entry.categoryId,
            amount: entry.amount,
            memo: entry.memo
        )
    }

    /// 既存モデルへのドメイン値の適用（更新用）。
    func apply(_ entry: LedgerEntry) {
        self.transactionDate = entry.date.toDate()
        self.kindRawValue = entry.kind.rawValue
        self.categoryId = entry.categoryId
        self.amount = entry.amount
        self.memo = entry.memo
        self.updatedAt = Date()
    }
}

/// 取引日 ↔ Date の相互変換。年月日を、変換した時点の端末のタイムゾーンで 00:00 となる Date として表す。
/// 保存時のタイムゾーンは記録しない。保存後に端末のタイムゾーンが変わると、読み出した年月日がずれることがある。
extension YearMonthDay {
    init(date: Date) {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone.current
        let comps = cal.dateComponents([.year, .month, .day], from: date)
        self.init(year: comps.year ?? 1970, month: comps.month ?? 1, day: comps.day ?? 1)
    }

    func toDate() -> Date {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone.current
        return cal.date(from: DateComponents(year: year, month: month, day: day)) ?? Date()
    }
}
