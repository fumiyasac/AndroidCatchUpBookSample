import SwiftUI

/// 選択日の明細一覧シート。追加・編集・削除の入口。
struct DayLedgerSheet: View {
    @Environment(\.dismiss) private var dismiss

    let day: DayLedger
    let onEdit: (LedgerEntry) -> Void
    let onAdd: () -> Void
    let onDelete: (LedgerEntry) -> Void

    @State private var pendingDelete: LedgerEntry?

    var body: some View {
        NavigationStack {
            List {
                Section("この日の合計") {
                    HStack {
                        Text("収入")
                        Spacer()
                        Text("+\(formatYen(day.incomeTotal))")
                            .monospacedDigit()
                            .foregroundStyle(OliveGreen.income)
                    }
                    HStack {
                        Text("支出")
                        Spacer()
                        Text("−\(formatYen(day.expenseTotal))")
                            .monospacedDigit()
                            .foregroundStyle(OliveGreen.expense)
                    }
                }
                Section("明細 (\(day.entries.count)件)") {
                    if day.entries.isEmpty {
                        Text("この日の明細はまだありません。").foregroundStyle(.secondary)
                    } else {
                        ForEach(day.entries) { entry in
                            Button {
                                onEdit(entry)
                            } label: {
                                HStack {
                                    Text(entry.category?.label ?? "―")
                                    if !entry.memo.isEmpty {
                                        Text(entry.memo).font(.caption).foregroundStyle(.secondary)
                                    }
                                    Spacer()
                                    Text("\(entry.kind == .income ? "+" : "−")\(formatYen(entry.amount))")
                                        .monospacedDigit()
                                        .foregroundStyle(entry.kind == .income ? OliveGreen.income : OliveGreen.expense)
                                }
                            }
                            .swipeActions(edge: .trailing) {
                                Button(role: .destructive) { pendingDelete = entry } label: {
                                    Label("削除", systemImage: "trash")
                                }
                            }
                        }
                    }
                }
            }
            .listStyle(.insetGrouped)
            .navigationTitle(day.date.description)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("追加", action: onAdd).tint(OliveGreen.primary)
                }
                ToolbarItem(placement: .cancellationAction) {
                    Button("閉じる") { dismiss() }
                }
            }
            .alert(
                "この明細を削除しますか？",
                isPresented: Binding(
                    get: { pendingDelete != nil },
                    set: { if !$0 { pendingDelete = nil } }
                ),
                presenting: pendingDelete
            ) { entry in
                Button("削除", role: .destructive) {
                    onDelete(entry)
                    pendingDelete = nil
                }
                Button("キャンセル", role: .cancel) { pendingDelete = nil }
            } message: { entry in
                Text("\(entry.category?.label ?? "")・\(formatYen(entry.amount))")
            }
        }
    }

    private func formatYen(_ amount: Int64) -> String {
        let f = NumberFormatter()
        f.numberStyle = .decimal
        f.groupingSeparator = ","
        return (f.string(from: NSNumber(value: amount)) ?? "\(amount)") + "円"
    }
}
