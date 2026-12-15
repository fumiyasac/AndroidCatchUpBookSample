import Foundation

/// 月別支出 CSV のフォーマッタ（UTF-8 BOM + CRLF）。
///
/// 仕様:
/// - 選択月の「支出」だけを対象（収入は含めない）
/// - 列は `日付,カテゴリ,金額,メモ`（ヘッダ無し）
/// - 日付昇順→明細 ID 昇順
/// - 金額は通貨記号・桁区切りなしの整数文字列
/// - メモはカンマ・改行・二重引用符を含む場合のみ `"..."` で囲み、`"` は `""` に二重化
/// - 行末は CRLF、ファイル先頭に UTF-8 BOM
enum ExpenseCsvFormatter {

    /// 生の CSV テキスト（BOM・CRLF を含む UTF-8 の String ではなく Data を返す）。
    static func render(entries: [LedgerEntry], for period: MonthPeriod) -> Data {
        let expenses = entries.filter { period.contains($0.date) && $0.kind == .expense }
            .sorted { lhs, rhs in
                if lhs.date != rhs.date { return lhs.date < rhs.date }
                return lhs.id < rhs.id
            }
        let rows = expenses.map { entry -> String in
            let category = LedgerCategories.find(id: entry.categoryId)?.label ?? ""
            return [
                entry.date.description,
                escape(category),
                String(entry.amount),
                escape(entry.memo)
            ].joined(separator: ",")
        }
        let body = rows.joined(separator: "\r\n") + (rows.isEmpty ? "" : "\r\n")
        var data = Data([0xEF, 0xBB, 0xBF])
        data.append(body.data(using: .utf8) ?? Data())
        return data
    }

    /// 1 セル分のエスケープ処理（メモ・カテゴリ両方で使う）。
    static func escape(_ raw: String) -> String {
        let needsQuote = raw.contains(",") || raw.contains("\n") || raw.contains("\"") || raw.contains("\r")
        if !needsQuote { return raw }
        let escaped = raw.replacingOccurrences(of: "\"", with: "\"\"")
        return "\"\(escaped)\""
    }

    /// `expenses-2027-04.csv` のような標準ファイル名。
    static func filename(for period: MonthPeriod) -> String {
        String(format: "expenses-%04d-%02d.csv", period.year, period.month)
    }
}
