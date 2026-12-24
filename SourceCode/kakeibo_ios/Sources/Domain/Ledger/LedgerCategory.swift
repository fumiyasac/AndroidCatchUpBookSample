import SwiftUI

/// 収支区分。表示でも符号でも区別する。
enum LedgerKind: String, Codable, CaseIterable, Sendable {
    case income
    case expense

    var label: String {
        switch self {
        case .income:  return "収入"
        case .expense: return "支出"
        }
    }

    /// 合計差額に反映する符号。
    var sign: Int { self == .income ? 1 : -1 }
}

/// カテゴリ。ID・日本語ラベル・色の定義を両OSでそろえる（ledger-test-cases.json と一致）。現在のグラフの配色には使っていない。
struct LedgerCategory: Identifiable, Hashable, Sendable {
    let id: Int
    let kind: LedgerKind
    let label: String
    let colorHex: String

    init(id: Int, kind: LedgerKind, label: String, colorHex: String) {
        self.id = id
        self.kind = kind
        self.label = label
        self.colorHex = colorHex
    }

    var color: Color { Color(hex: colorHex) ?? OliveGreen.primary }
}

enum LedgerCategories {
    static let income: [LedgerCategory] = [
        LedgerCategory(id: 1, kind: .income, label: "給与",       colorHex: "#2E7D32"),
        LedgerCategory(id: 2, kind: .income, label: "その他収入", colorHex: "#66BB6A")
    ]

    static let expense: [LedgerCategory] = [
        LedgerCategory(id: 11, kind: .expense, label: "食費",       colorHex: "#1B5E20"),
        LedgerCategory(id: 12, kind: .expense, label: "交通費",     colorHex: "#558B2F"),
        LedgerCategory(id: 13, kind: .expense, label: "日用品",     colorHex: "#9E9D24"),
        LedgerCategory(id: 14, kind: .expense, label: "住居費",     colorHex: "#827717"),
        LedgerCategory(id: 15, kind: .expense, label: "その他支出", colorHex: "#4E342E")
    ]

    static let all: [LedgerCategory] = income + expense

    static func find(id: Int) -> LedgerCategory? {
        all.first { $0.id == id }
    }
}

private extension Color {
    init?(hex: String) {
        var trimmed = hex.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.hasPrefix("#") { trimmed.removeFirst() }
        guard trimmed.count == 6, let value = UInt32(trimmed, radix: 16) else { return nil }
        let r = Double((value >> 16) & 0xFF) / 255.0
        let g = Double((value >> 8) & 0xFF) / 255.0
        let b = Double(value & 0xFF) / 255.0
        self = Color(red: r, green: g, blue: b)
    }
}
