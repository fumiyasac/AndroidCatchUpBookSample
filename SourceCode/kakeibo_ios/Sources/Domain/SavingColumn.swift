import Foundation

/// ミニコラム記事。バックエンドの SavingColumn（kakeibo_backend/src/types.ts）と1対1。
struct SavingColumn: Hashable, Sendable, Identifiable, Decodable {
    let id: String
    let title: String
    let summary: String
    let body: String
    /// 公開日。取引日と同じ ISO-8601 の YYYY-MM-DD。
    let publishedOn: String
}

/// 表示順の並べ替えロジック。
/// - 公開日降順（新しい順）
/// - 同日なら ID 昇順
/// サーバもこの順で返すが、クライアントでも再ソートして期待順を保証する。
enum ColumnsSorter {
    static func sortedForDisplay(_ columns: [SavingColumn]) -> [SavingColumn] {
        columns.sorted { lhs, rhs in
            if lhs.publishedOn != rhs.publishedOn { return lhs.publishedOn > rhs.publishedOn }
            return lhs.id < rhs.id
        }
    }
}
