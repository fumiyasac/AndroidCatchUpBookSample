import SwiftUI
import PhotosUI
import UIKit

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

    // レシート読み取り（M6）用の一時状態
    @State private var photoItem: PhotosPickerItem?
    @State private var isScanning = false
    @State private var scanErrorMessage: String?
    @State private var candidate: ReceiptCandidate?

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
                if kind == .expense {
                    Section("レシートから読み取る（任意）") {
                        PhotosPicker(selection: $photoItem, matching: .images) {
                            Label(isScanning ? "読み取り中…" : "レシート画像を選ぶ", systemImage: "doc.viewfinder")
                        }
                        .disabled(isScanning)
                        if let scanErrorMessage {
                            Text(scanErrorMessage).font(.caption).foregroundStyle(OliveGreen.expense)
                        }
                        if let candidate {
                            candidateCard(candidate)
                        }
                        Text("画像はサーバーへ送信せず端末内で処理します。候補はあなたが確認して保存するまで明細になりません。")
                            .font(.caption2).foregroundStyle(.secondary)
                    }
                }
                if let errorMessage {
                    Section {
                        Text(errorMessage).foregroundStyle(OliveGreen.expense)
                    }
                }
            }
            .navigationTitle(editing == nil ? "明細を追加" : "明細を編集")
            .onChange(of: photoItem) { _, newItem in
                guard let newItem else { return }
                Task { await scan(photoItem: newItem) }
            }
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

    @ViewBuilder
    private func candidateCard(_ candidate: ReceiptCandidate) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("認識結果の候補").font(.footnote).foregroundStyle(.secondary)
            if let date = candidate.date {
                HStack {
                    Label("日付: \(date.description)", systemImage: "calendar")
                    Spacer()
                    Button("適用") { dateSelection = date.toDate() }.buttonStyle(.bordered)
                }
            } else {
                Text("日付: 認識できず（手入力してください）").font(.caption).foregroundStyle(.secondary)
            }
            if let amount = candidate.amount {
                HStack {
                    Label("合計: \(amount)円", systemImage: "yensign.circle")
                    Spacer()
                    Button("適用") { amountText = String(amount) }.buttonStyle(.bordered)
                }
            } else {
                Text("合計: 認識できず（手入力してください）").font(.caption).foregroundStyle(.secondary)
            }
            if let shop = candidate.shopName {
                HStack {
                    Label("店名: \(shop)", systemImage: "storefront")
                    Spacer()
                    Button("メモに") { memo = shop }.buttonStyle(.bordered)
                }
            } else {
                Text("店名: 認識できず").font(.caption).foregroundStyle(.secondary)
            }
        }
        .padding(.vertical, 4)
    }

    private func scan(photoItem: PhotosPickerItem) async {
        scanErrorMessage = nil
        isScanning = true
        defer { isScanning = false }
        do {
            guard let data = try await photoItem.loadTransferable(type: Data.self),
                  let image = UIImage(data: data) else {
                scanErrorMessage = "選択した画像を読み込めませんでした。"
                return
            }
            // Repository 層にまとめた「画像 → 認識済み文字行 → 候補抽出」を 1 コールで呼ぶ。
            // OCR と Extractor の合成責務はここ（View）ではなく Repository が持つ。
            let repository: ReceiptRepository = DefaultReceiptRepository()
            let scanned = try await repository.recognizeCandidate(in: image)
            if scanned.shopName == nil && scanned.date == nil && scanned.amount == nil {
                scanErrorMessage = "文字を認識できませんでした。もう一度撮影してください。"
                return
            }
            candidate = scanned
        } catch {
            // 読み取り失敗でも入力中の値は保つ
            scanErrorMessage = "読み取りに失敗しました: \(error.localizedDescription)"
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
