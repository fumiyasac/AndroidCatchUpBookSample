import Foundation

/// OCR で読み取った行から組み立てる「レシートの候補」。
/// 判定できない欄は nil のまま返し、View 側で手入力に戻せるようにする。
struct ReceiptCandidate: Equatable, Sendable {
    let shopName: String?
    let date: YearMonthDay?
    /// 税込合計（円）。0 以上。小計・お預り・お釣りは除外。
    let amount: Int64?
}

/// OCR 結果の文字列行 → ReceiptCandidate。純粋関数。
/// OS 側の OCR（Vision / ML Kit）はこの関数の上流にあり、本関数は画像にも端末 API にも依存しない。
enum ReceiptCandidateExtractor {

    /// 合計金額の候補から除外するキーワード。ledger-test-cases.json の excludedKeywords と一致。
    static let excludedKeywords: [String] = ["お預り", "お釣り", "小計"]

    /// 税込合計の優先キーワード（上にある行ほど優先）
    private static let totalKeywords: [String] = ["税込合計", "合計", "計"]

    static func extract(from lines: [String]) -> ReceiptCandidate {
        let trimmed = lines.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }

        let date = findDate(in: trimmed)
        let amount = findAmount(in: trimmed)
        let shop = findShopName(in: trimmed, dateIndex: trimmed.firstIndex(where: { isDateLike($0) }))

        return ReceiptCandidate(shopName: shop, date: date, amount: amount)
    }

    // MARK: - 日付

    private static func findDate(in lines: [String]) -> YearMonthDay? {
        // 優先: 2027年4月3日 / 2027/04/03 / 2027-04-03
        let patterns: [NSRegularExpression] = [
            try! NSRegularExpression(pattern: #"(\d{4})年\s*(\d{1,2})月\s*(\d{1,2})日"#),
            try! NSRegularExpression(pattern: #"(\d{4})[/.\-](\d{1,2})[/.\-](\d{1,2})"#)
        ]
        for line in lines {
            for pattern in patterns {
                if let m = pattern.firstMatch(in: line, range: NSRange(line.startIndex..., in: line)),
                   m.numberOfRanges == 4,
                   let y = Range(m.range(at: 1), in: line).flatMap({ Int(line[$0]) }),
                   let mo = Range(m.range(at: 2), in: line).flatMap({ Int(line[$0]) }),
                   let d = Range(m.range(at: 3), in: line).flatMap({ Int(line[$0]) }) {
                    return YearMonthDay(year: y, month: mo, day: d)
                }
            }
        }
        return nil
    }

    private static func isDateLike(_ line: String) -> Bool {
        line.range(of: #"\d{4}(年|[/.\-])\d{1,2}"#, options: .regularExpression) != nil
    }

    // MARK: - 金額

    private static func findAmount(in lines: [String]) -> Int64? {
        // 1) 除外キーワードを含む行は候補から外す
        let candidates = lines.filter { line in
            !excludedKeywords.contains(where: { line.contains($0) })
        }
        // 2) 優先キーワード順に探索
        for keyword in totalKeywords {
            for line in candidates where line.contains(keyword) {
                if let yen = parseYen(in: line) { return yen }
            }
        }
        // 3) 最後の手段: どれかの行に「◯円」があればそれを採用（上から下に）
        for line in candidates {
            if let yen = parseYen(in: line) { return yen }
        }
        return nil
    }

    private static func parseYen(in line: String) -> Int64? {
        // `1,200円` `¥1,200` に対応。日付の "2027" などを誤検出しないよう
        // 必ず `¥/￥` prefix または `円` suffix を必須にする。
        let pattern = try! NSRegularExpression(pattern: #"(?:[¥￥]\s*([\d,]+)|([\d,]+)\s*円)"#)
        let range = NSRange(line.startIndex..., in: line)
        let matches = pattern.matches(in: line, range: range)
        for m in matches {
            for group in 1...2 where m.range(at: group).location != NSNotFound {
                if let r = Range(m.range(at: group), in: line) {
                    let digits = line[r].filter(\.isNumber)
                    if let v = Int64(digits), v > 0 { return v }
                }
            }
        }
        return nil
    }

    // MARK: - 店名

    private static func findShopName(in lines: [String], dateIndex: Array<String>.Index?) -> String? {
        // ヒューリスティック: 日付・金額・除外キーワードを含まず、先頭に近い行を店名候補とする
        for (i, line) in lines.enumerated() {
            if dateIndex == i { continue }
            if isDateLike(line) { continue }
            if parseYen(in: line) != nil { continue }
            if excludedKeywords.contains(where: { line.contains($0) }) { continue }
            if line.count > 20 { continue } // 本文のような長い行は除く
            return line
        }
        return nil
    }
}
