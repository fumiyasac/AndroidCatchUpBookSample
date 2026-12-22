import SwiftUI
import Charts
import UIKit
import UniformTypeIdentifiers

/// 月別支出グラフ画面。
/// - 選択月の支出をカテゴリ別のドーナツグラフと一覧で示す
/// - 上部『出力』メニューから CSV 保存（fileExporter）と PDF 印刷（UIPrintInteractionController）
/// - 支出 0 件の月は空状態で、出力操作は無効化
struct ExpenseGraphView: View {
    @Binding var period: MonthPeriod
    @Environment(\.ledgerRepository) private var repository

    @State private var viewModel: ExpenseGraphViewModel?
    @State private var csvExporting = false
    @State private var csvDocument: CsvDocument?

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
            .navigationTitle("月別支出")
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Menu {
                        Button {
                            exportCsv()
                        } label: { Label("CSVで保存", systemImage: "square.and.arrow.down") }
                        Button {
                            printPdf()
                        } label: { Label("PDFを印刷", systemImage: "printer") }
                    } label: {
                        Label("出力", systemImage: "square.and.arrow.up")
                    }
                    .disabled((viewModel?.state.breakdown?.isEmpty ?? true))
                }
            }
            .fileExporter(
                isPresented: $csvExporting,
                document: csvDocument,
                contentType: .commaSeparatedText,
                defaultFilename: viewModel?.csvFilename
            ) { _ in
                csvDocument = nil
            }
        }
        .onAppear { makeViewModelIfNeeded() }
        .onChange(of: period) { _, newValue in
            viewModel?.selectMonth(year: newValue.year, month: newValue.month)
        }
        .onReceive(NotificationCenter.default.publisher(for: .ledgerDidChange)) { _ in
            viewModel?.reload()
        }
    }

    @ViewBuilder
    private func content(viewModel: ExpenseGraphViewModel) -> some View {
        switch viewModel.state {
        case .loading:
            ProgressView()
        case .failed(let message):
            Text(message).padding()
        case .loaded(let breakdown, _):
            VStack(spacing: 12) {
                monthSwitcher(viewModel: viewModel)
                if breakdown.isEmpty {
                    emptyState
                } else {
                    donutChart(breakdown: breakdown)
                    breakdownList(breakdown: breakdown)
                }
                Spacer(minLength: 0)
            }
            .padding()
        }
    }

    private func monthSwitcher(viewModel: ExpenseGraphViewModel) -> some View {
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
            }
            .buttonStyle(.bordered)
        }
    }

    private var emptyState: some View {
        VStack(spacing: 8) {
            Image(systemName: "chart.pie")
                .font(.system(size: 36))
                .foregroundStyle(OliveGreen.selection)
            Text("この月の支出はまだありません。").font(.callout).foregroundStyle(.secondary)
        }
        .padding(.vertical, 24)
    }

    @ViewBuilder
    private func donutChart(breakdown: ExpenseBreakdown) -> some View {
        Chart(breakdown.items, id: \.categoryId) { item in
            SectorMark(
                angle: .value("金額", item.amount),
                innerRadius: .ratio(0.55),
                angularInset: 1.0
            )
            .foregroundStyle(by: .value("カテゴリ", item.label))
            .annotation(position: .overlay) {
                if item.ratioPercent >= 10 {
                    Text(String(format: "%.1f%%", item.ratioPercent))
                        .font(.caption2)
                        .foregroundStyle(.white)
                }
            }
        }
        .frame(height: 260)
        .accessibilityLabel("カテゴリ別の支出構成比")
    }

    private func breakdownList(breakdown: ExpenseBreakdown) -> some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack {
                Text("カテゴリ").font(.caption).foregroundStyle(.secondary)
                Spacer()
                Text("金額").font(.caption).foregroundStyle(.secondary)
                Text("構成比").font(.caption).foregroundStyle(.secondary)
                    .frame(width: 60, alignment: .trailing)
            }
            Divider()
            ForEach(breakdown.items, id: \.categoryId) { item in
                HStack {
                    Text(item.label)
                    Spacer()
                    Text(formatYen(item.amount)).monospacedDigit()
                    Text(String(format: "%.1f%%", item.ratioPercent))
                        .monospacedDigit()
                        .frame(width: 60, alignment: .trailing)
                        .foregroundStyle(OliveGreen.primary)
                }
                .padding(.vertical, 2)
                .accessibilityLabel("\(item.label) \(item.amount)円 構成比 \(item.ratioPercent)パーセント")
            }
        }
    }

    private func exportCsv() {
        guard let viewModel else { return }
        csvDocument = CsvDocument(data: viewModel.csvData())
        csvExporting = true
    }

    private func printPdf() {
        guard let viewModel else { return }
        let data = viewModel.pdfData()
        let info = UIPrintInfo(dictionary: nil)
        info.outputType = .general
        info.jobName = viewModel.pdfFilename

        let controller = UIPrintInteractionController.shared
        controller.printInfo = info
        controller.printingItem = data
        controller.present(animated: true) { _, _, _ in
            // 印刷キャンセル・完了のどちらでも元画面を触れる状態に戻る。
        }
    }

    private func formatYen(_ amount: Int64) -> String {
        let f = NumberFormatter()
        f.numberStyle = .decimal
        f.groupingSeparator = ","
        return (f.string(from: NSNumber(value: amount)) ?? "\(amount)") + "円"
    }

    private func makeViewModelIfNeeded() {
        guard viewModel == nil, let repository else { return }
        let vm = ExpenseGraphViewModel(repository: repository, initialPeriod: period)
        vm.reload()
        viewModel = vm
    }
}

/// SwiftUI の fileExporter に渡す小さな FileDocument。
struct CsvDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.commaSeparatedText] }
    static var writableContentTypes: [UTType] { [.commaSeparatedText] }

    let data: Data

    init(data: Data) { self.data = data }

    init(configuration: ReadConfiguration) throws {
        self.data = configuration.file.regularFileContents ?? Data()
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: data)
    }
}
