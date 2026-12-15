import Foundation
import UIKit

/// 月別支出 PDF の組版。
/// 仕様:
/// - A4 縦（595 × 842 pt）
/// - 1 ページ目先頭に対象月と支出合計
/// - 明細は CSV と同じ順序（日付昇順→明細ID昇順）
/// - 長文メモは折り返し、多件数で改ページ
enum ExpensePdfRenderer {
    private static let pageSize = CGSize(width: 595, height: 842)
    private static let margin: CGFloat = 36

    static func render(breakdown: ExpenseBreakdown, entries: [LedgerEntry]) -> Data {
        let sorted = entries.filter { $0.kind == .expense }
            .sorted { lhs, rhs in
                if lhs.date != rhs.date { return lhs.date < rhs.date }
                return lhs.id < rhs.id
            }

        let title = String(format: "%d年%d月の支出", breakdown.year, breakdown.month)
        let totalLine = "支出合計: " + formatYen(breakdown.denominator)

        let headerFont = UIFont.systemFont(ofSize: 20, weight: .semibold)
        let subheaderFont = UIFont.systemFont(ofSize: 14, weight: .medium)
        let bodyFont = UIFont.systemFont(ofSize: 11)

        let bodyAttributes: [NSAttributedString.Key: Any] = [.font: bodyFont]

        // 各列幅（A4 の内側幅 523pt）
        let colDate: CGFloat = 70
        let colCategory: CGFloat = 80
        let colAmount: CGFloat = 80
        let colMemoStart: CGFloat = margin + colDate + colCategory + colAmount + 12

        let renderer = UIGraphicsPDFRenderer(bounds: CGRect(origin: .zero, size: pageSize))
        return renderer.pdfData { ctx in
            var isFirstPage = true
            var y: CGFloat = 0

            func startNewPage() {
                ctx.beginPage()
                y = margin
                if isFirstPage {
                    (title as NSString).draw(
                        at: CGPoint(x: margin, y: y),
                        withAttributes: [.font: headerFont]
                    )
                    y += 28
                    (totalLine as NSString).draw(
                        at: CGPoint(x: margin, y: y),
                        withAttributes: [.font: subheaderFont]
                    )
                    y += 28
                    isFirstPage = false
                }
                // 列見出し
                for (text, x, width) in [
                    ("日付", margin, colDate),
                    ("カテゴリ", margin + colDate, colCategory),
                    ("金額", margin + colDate + colCategory, colAmount),
                    ("メモ", colMemoStart, pageSize.width - margin - colMemoStart)
                ] {
                    (text as NSString).draw(
                        in: CGRect(x: x, y: y, width: width, height: 16),
                        withAttributes: [.font: subheaderFont]
                    )
                }
                y += 20
            }

            startNewPage()

            for entry in sorted {
                let category = LedgerCategories.find(id: entry.categoryId)?.label ?? "―"
                let amount = formatYen(entry.amount)

                // メモの折り返し高さを先に測る
                let memoWidth = pageSize.width - margin - colMemoStart
                let memoRect = (entry.memo as NSString).boundingRect(
                    with: CGSize(width: memoWidth, height: .greatestFiniteMagnitude),
                    options: [.usesLineFragmentOrigin, .usesFontLeading],
                    attributes: bodyAttributes,
                    context: nil
                )
                let rowHeight = max(16, ceil(memoRect.height) + 6)

                if y + rowHeight > pageSize.height - margin {
                    startNewPage()
                }

                (entry.date.description as NSString).draw(
                    in: CGRect(x: margin, y: y, width: colDate, height: rowHeight),
                    withAttributes: bodyAttributes
                )
                (category as NSString).draw(
                    in: CGRect(x: margin + colDate, y: y, width: colCategory, height: rowHeight),
                    withAttributes: bodyAttributes
                )
                (amount as NSString).draw(
                    in: CGRect(x: margin + colDate + colCategory, y: y, width: colAmount, height: rowHeight),
                    withAttributes: bodyAttributes
                )
                (entry.memo as NSString).draw(
                    in: CGRect(x: colMemoStart, y: y, width: memoWidth, height: rowHeight),
                    withAttributes: bodyAttributes
                )
                y += rowHeight + 2
            }

            if sorted.isEmpty {
                ("この月の支出明細はありません。" as NSString).draw(
                    at: CGPoint(x: margin, y: y),
                    withAttributes: bodyAttributes
                )
            }
        }
    }

    private static func formatYen(_ amount: Int64) -> String {
        let f = NumberFormatter()
        f.numberStyle = .decimal
        f.groupingSeparator = ","
        return (f.string(from: NSNumber(value: amount)) ?? "\(amount)") + "円"
    }
}
