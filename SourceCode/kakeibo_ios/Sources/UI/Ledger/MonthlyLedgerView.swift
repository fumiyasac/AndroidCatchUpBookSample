import SwiftUI

/// 収入＆支出 TOP 画面。
struct MonthlyLedgerView: View {
    @Binding var period: MonthPeriod
    @Environment(\.ledgerRepository) private var repository

    @Environment(PasscodeGate.self) private var gate
    @State private var viewModel: MonthlyLedgerViewModel?
    @State private var showingForm = false
    @State private var editingEntry: LedgerEntry?
    @State private var pendingDelete: LedgerEntry?
    @State private var showingPasscodeSettings = false

    var body: some View {
        NavigationStack {
            Group {
                if let viewModel {
                    content(viewModel: viewModel)
                } else {
                    ProgressView()
                }
            }
            .background(OliveGreen.background)
            .navigationTitle("収入＆支出")
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button {
                        showingPasscodeSettings = true
                    } label: {
                        Label("設定", systemImage: "gearshape")
                    }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        editingEntry = nil
                        showingForm = true
                    } label: {
                        Label("追加", systemImage: "plus.circle.fill")
                    }
                    .disabled(viewModel == nil)
                }
            }
            .sheet(isPresented: $showingPasscodeSettings) {
                PasscodeSettingsSheet(gate: gate)
            }
            .sheet(isPresented: $showingForm) {
                if let viewModel {
                    LedgerEntryFormView(
                        initialDate: viewModel.period.startInclusive,
                        editing: editingEntry
                    ) { saved in
                        viewModel.save(saved)
                    }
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
                    viewModel?.delete(id: entry.id)
                    pendingDelete = nil
                }
                Button("キャンセル", role: .cancel) { pendingDelete = nil }
            } message: { entry in
                Text("\(entry.date.description)・\(entry.category?.label ?? "")・\(formatYen(entry.amount))")
            }
        }
        .onAppear { makeViewModelIfNeeded() }
        .onChange(of: period) { _, newValue in
            viewModel?.selectMonth(year: newValue.year, month: newValue.month)
        }
        // 他タブでの upsert/delete も含む全変更を購読して合計・一覧を自動更新する。
        .onReceive(NotificationCenter.default.publisher(for: .ledgerDidChange)) { _ in
            viewModel?.reload()
        }
    }

    @ViewBuilder
    private func content(viewModel: MonthlyLedgerViewModel) -> some View {
        switch viewModel.state {
        case .loading:
            ProgressView()
        case .failed(let message):
            VStack(spacing: 12) {
                Text("読み込みに失敗しました").font(.headline)
                Text(message).font(.caption).foregroundStyle(.secondary)
                Button("再試行") { viewModel.reload() }
                    .buttonStyle(.borderedProminent)
                    .tint(OliveGreen.primary)
            }
            .padding()
        case .loaded(let summary):
            List {
                monthSwitcher(viewModel: viewModel)
                summarySection(summary: summary)
                entriesSection(summary: summary)
            }
            .listStyle(.insetGrouped)
            .scrollContentBackground(.hidden)
        }
    }

    private func monthSwitcher(viewModel: MonthlyLedgerViewModel) -> some View {
        Section {
            HStack {
                Button {
                    viewModel.moveToPreviousMonth()
                    period = viewModel.period
                } label: {
                    Label("前月", systemImage: "chevron.left")
                }
                .buttonStyle(.bordered)

                Spacer()
                Text(String(format: "%d年 %d月", viewModel.period.year, viewModel.period.month))
                    .font(.title3).fontWeight(.semibold)
                Spacer()

                Button {
                    viewModel.moveToNextMonth()
                    period = viewModel.period
                } label: {
                    Label("翌月", systemImage: "chevron.right")
                        .labelStyle(.titleAndIcon)
                }
                .buttonStyle(.bordered)
            }
        }
        .listRowBackground(OliveGreen.background)
    }

    private func summarySection(summary: MonthlySummary) -> some View {
        Section("今月の収支") {
            summaryRow(label: "収入合計", value: summary.incomeTotal, sign: "+", color: OliveGreen.income)
            summaryRow(label: "支出合計", value: summary.expenseTotal, sign: "−", color: OliveGreen.expense)
            summaryRow(
                label: "差額",
                value: summary.difference,
                sign: summary.difference < 0 ? "−" : "+",
                color: summary.difference < 0 ? OliveGreen.expense : OliveGreen.income
            )
            .fontWeight(.semibold)
        }
    }

    private func summaryRow(label: String, value: Int64, sign: String, color: Color) -> some View {
        HStack {
            Text(label)
            Spacer()
            Text("\(sign)\(formatYen(abs(value)))")
                .monospacedDigit()
                .foregroundStyle(color)
                .accessibilityLabel("\(label) \(value < 0 ? "マイナス" : "プラス") \(abs(value))円")
        }
    }

    @ViewBuilder
    private func entriesSection(summary: MonthlySummary) -> some View {
        Section("明細 (\(summary.entryCount)件)") {
            if summary.entries.isEmpty {
                Text("この月の明細はまだありません。右上の『＋』から追加してください。")
                    .foregroundStyle(.secondary)
                    .font(.callout)
            } else {
                ForEach(summary.entries) { entry in
                    Button {
                        editingEntry = entry
                        showingForm = true
                    } label: {
                        entryRow(entry: entry)
                    }
                    .swipeActions(edge: .trailing) {
                        Button(role: .destructive) {
                            pendingDelete = entry
                        } label: {
                            Label("削除", systemImage: "trash")
                        }
                    }
                }
            }
        }
    }

    private func entryRow(entry: LedgerEntry) -> some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(entry.date.description).font(.caption).foregroundStyle(.secondary)
                HStack(spacing: 6) {
                    Text(entry.category?.label ?? "―").font(.body)
                    Text("(\(entry.kind.label))").font(.caption2).foregroundStyle(.secondary)
                }
                if !entry.memo.isEmpty {
                    Text(entry.memo).font(.caption).foregroundStyle(.secondary)
                }
            }
            Spacer()
            Text("\(entry.kind == .income ? "+" : "−")\(formatYen(entry.amount))")
                .monospacedDigit()
                .foregroundStyle(entry.kind == .income ? OliveGreen.income : OliveGreen.expense)
        }
        .contentShape(Rectangle())
    }

    private func formatYen(_ amount: Int64) -> String {
        let f = NumberFormatter()
        f.numberStyle = .decimal
        f.groupingSeparator = ","
        return (f.string(from: NSNumber(value: amount)) ?? "\(amount)") + "円"
    }

    private func makeViewModelIfNeeded() {
        guard viewModel == nil, let repository else { return }
        let vm = MonthlyLedgerViewModel(repository: repository, initialPeriod: period)
        vm.reload()
        viewModel = vm
    }
}
