import SwiftUI

/// 収入/支出の入力フォーム。追加・編集で共通。
/// 既存明細があれば `editing`、なければ nil。日付の初期値は `initialDate`（追加モード時）。
struct LedgerEntryFormView: View {
    @Environment(\.dismiss) private var dismiss

    let initialDate: YearMonthDay
    let editing: LedgerEntry?
    let onSave: (LedgerEntry) -> Void

    @State private var kind: LedgerKind
    @State private var categoryId: Int
    @State private var amountText: String
    @State private var memo: String
    @State private var dateSelection: Date
    @State private var errorMessage: String?

    init(
        initialDate: YearMonthDay,
        editing: LedgerEntry?,
        onSave: @escaping (LedgerEntry) -> Void
    ) {
        self.initialDate = initialDate
        self.editing = editing
        self.onSave = onSave

        let seedKind: LedgerKind = editing?.kind ?? .expense
        let seedCategoryId = editing?.categoryId
            ?? (seedKind == .income ? LedgerCategories.income.first!.id : LedgerCategories.expense.first!.id)
        _kind = State(initialValue: seedKind)
        _categoryId = State(initialValue: seedCategoryId)
        _amountText = State(initialValue: editing.map { String($0.amount) } ?? "")
        _memo = State(initialValue: editing?.memo ?? "")
        let dateYmd = editing?.date ?? initialDate
        _dateSelection = State(initialValue: dateYmd.toDate())
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("区分") {
                    Picker("区分", selection: $kind) {
                        ForEach(LedgerKind.allCases, id: \.self) { k in
                            Text(k.label).tag(k)
                        }
                    }
                    .pickerStyle(.segmented)
                    .onChange(of: kind) { _, newValue in
                        let list = newValue == .income ? LedgerCategories.income : LedgerCategories.expense
                        if list.first(where: { $0.id == categoryId }) == nil {
                            categoryId = list.first!.id
                        }
                    }
                }
                Section("日付") {
                    DatePicker("取引日", selection: $dateSelection, displayedComponents: .date)
                        .environment(\.locale, Locale(identifier: "ja_JP"))
                }
                Section("カテゴリ") {
                    Picker("カテゴリ", selection: $categoryId) {
                        ForEach(kind == .income ? LedgerCategories.income : LedgerCategories.expense) { c in
                            Text(c.label).tag(c.id)
                        }
                    }
                }
                Section("金額（円）") {
                    TextField("例: 1200", text: $amountText)
                        .keyboardType(.numberPad)
                }
                Section("メモ（任意）") {
                    TextField("", text: $memo, axis: .vertical)
                        .lineLimit(1...4)
                }
                if let errorMessage {
                    Section {
                        Text(errorMessage).foregroundStyle(OliveGreen.expense)
                    }
                }
            }
            .navigationTitle(editing == nil ? "明細を追加" : "明細を編集")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("キャンセル") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("保存", action: handleSave)
                        .tint(OliveGreen.primary)
                }
            }
        }
    }

    private func handleSave() {
        switch validateAmount(amountText) {
        case .failure(let message):
            errorMessage = message
        case .success(let amount):
            let date = YearMonthDay(date: dateSelection)
            let id = editing?.id ?? UUID().uuidString
            let entry = LedgerEntry(
                id: id,
                date: date,
                kind: kind,
                categoryId: categoryId,
                amount: amount,
                memo: memo.trimmingCharacters(in: .whitespacesAndNewlines)
            )
            onSave(entry)
            dismiss()
        }
    }
}

/// 金額入力のバリデーション。半角数字・1以上・9,999,999,999 以下の整数のみ受理。
/// ledger-test-cases.json の amountValidation と対応。
enum LedgerAmountValidator {
    enum Result {
        case success(Int64)
        case failure(String)
    }

    static let max: Int64 = 9_999_999_999

    static func validate(_ raw: String) -> Result {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return .failure("金額を入力してください") }
        // 全角数字・小数点・符号などはすべて弾く（半角 0-9 のみ）。
        guard trimmed.allSatisfy({ $0.isASCII && $0.isNumber }) else {
            return .failure("金額は半角の正の整数で入力してください")
        }
        guard let value = Int64(trimmed) else {
            return .failure("金額の桁数が大きすぎます")
        }
        guard value >= 1 else { return .failure("金額は 1 円以上を入力してください") }
        guard value <= max else { return .failure("金額が大きすぎます") }
        return .success(value)
    }
}

private func validateAmount(_ raw: String) -> LedgerAmountValidator.Result {
    LedgerAmountValidator.validate(raw)
}
