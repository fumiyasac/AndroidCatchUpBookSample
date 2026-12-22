import SwiftUI

/// 月別家計簿カレンダー画面。日曜始まり、6行×7列。
/// 日付をタップするとその日の明細シートを開く。「追加」からフォームを開くと取引日が選択日になる。
struct CalendarView: View {
    @Binding var period: MonthPeriod
    @Environment(\.ledgerRepository) private var repository

    @State private var viewModel: CalendarViewModel?
    @State private var selectedDate: YearMonthDay?
    @State private var showingForm = false
    @State private var editingEntry: LedgerEntry?

    private static let weekdayLabels = ["日", "月", "火", "水", "木", "金", "土"]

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
            .navigationTitle("月別家計簿")
            .sheet(item: $selectedDate) { date in
                if let viewModel {
                    DayLedgerSheet(
                        day: viewModel.dayLedger(for: date),
                        onEdit: { entry in
                            editingEntry = entry
                            selectedDate = nil
                            showingForm = true
                        },
                        onAdd: {
                            editingEntry = nil
                            selectedDate = nil
                            showingForm = true
                            // 追加フォームは下の .sheet(isPresented:) が初期日に date を使うので保持しておく
                            pendingInitialDate = date
                        },
                        onDelete: { entry in viewModel.delete(id: entry.id) }
                    )
                }
            }
            .sheet(isPresented: $showingForm) {
                if let viewModel {
                    LedgerEntryFormView(
                        initialDate: pendingInitialDate ?? viewModel.period.startInclusive,
                        editing: editingEntry
                    ) { saved in
                        viewModel.save(saved)
                    }
                }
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

    // 「追加」を押した時の日付プリセットの橋渡し。
    @State private var pendingInitialDate: YearMonthDay?

    @ViewBuilder
    private func content(viewModel: CalendarViewModel) -> some View {
        VStack(spacing: 8) {
            monthSwitcher(viewModel: viewModel)
            weekdayHeader
            calendarGrid(viewModel: viewModel)
            Spacer(minLength: 0)
        }
        .padding(.horizontal)
        .padding(.top, 8)
    }

    private func monthSwitcher(viewModel: CalendarViewModel) -> some View {
        HStack {
            Button {
                viewModel.moveToPreviousMonth()
                period = viewModel.period
            } label: {
                Label("前月", systemImage: "chevron.left").labelStyle(.titleAndIcon)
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
                Label("翌月", systemImage: "chevron.right").labelStyle(.titleAndIcon)
            }
            .buttonStyle(.bordered)
        }
    }

    private var weekdayHeader: some View {
        HStack(spacing: 0) {
            ForEach(Self.weekdayLabels, id: \.self) { w in
                Text(w)
                    .font(.caption)
                    .fontWeight(.semibold)
                    .frame(maxWidth: .infinity)
                    .foregroundStyle(OliveGreen.primary)
            }
        }
    }

    private func calendarGrid(viewModel: CalendarViewModel) -> some View {
        let cells = Self.gridCells(for: viewModel.period)
        let columns = Array(repeating: GridItem(.flexible(), spacing: 2), count: 7)
        return LazyVGrid(columns: columns, spacing: 2) {
            ForEach(cells, id: \.self) { ymd in
                let day = viewModel.dayLedger(for: ymd)
                let isCurrentMonth = viewModel.period.contains(ymd)
                Button {
                    selectedDate = ymd
                } label: {
                    dayCell(day: day, ymd: ymd, isCurrentMonth: isCurrentMonth)
                }
                .disabled(!isCurrentMonth)
            }
        }
    }

    private func dayCell(day: DayLedger, ymd: YearMonthDay, isCurrentMonth: Bool) -> some View {
        VStack(spacing: 2) {
            Text("\(ymd.day)")
                .font(.footnote)
                .foregroundStyle(isCurrentMonth ? .primary : .secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
            Spacer(minLength: 0)
            if isCurrentMonth && day.incomeTotal > 0 {
                Text("+\(shortYen(day.incomeTotal))")
                    .font(.caption2).monospacedDigit()
                    .foregroundStyle(OliveGreen.income)
                    .lineLimit(1).minimumScaleFactor(0.6)
                    .accessibilityLabel("収入 \(day.incomeTotal) 円")
            }
            if isCurrentMonth && day.expenseTotal > 0 {
                Text("−\(shortYen(day.expenseTotal))")
                    .font(.caption2).monospacedDigit()
                    .foregroundStyle(OliveGreen.expense)
                    .lineLimit(1).minimumScaleFactor(0.6)
                    .accessibilityLabel("支出 \(day.expenseTotal) 円")
            }
        }
        .padding(4)
        .frame(height: 68)
        .frame(maxWidth: .infinity)
        .background(isCurrentMonth ? Color.white : Color.white.opacity(0.4))
        .overlay(RoundedRectangle(cornerRadius: 4).strokeBorder(OliveGreen.selection, lineWidth: 1))
        .cornerRadius(4)
    }

    private func shortYen(_ amount: Int64) -> String {
        let f = NumberFormatter()
        f.numberStyle = .decimal
        f.groupingSeparator = ","
        return (f.string(from: NSNumber(value: amount)) ?? "\(amount)") + "円"
    }

    private func makeViewModelIfNeeded() {
        guard viewModel == nil, let repository else { return }
        let vm = CalendarViewModel(repository: repository, initialPeriod: period)
        vm.reload()
        viewModel = vm
    }

    /// 選択月の 1 日を含む「日曜始まり」の 42 マス（6 週 × 7 日）を返す。
    /// 翌月の 1 日未満までで足りなければ 6 週目は翌月の日付で埋める。
    static func gridCells(for period: MonthPeriod) -> [YearMonthDay] {
        var cal = Calendar(identifier: .gregorian)
        cal.firstWeekday = 1 // Sunday
        cal.timeZone = TimeZone.current
        let firstOfMonth = period.startInclusive.toDate()
        let weekday = cal.component(.weekday, from: firstOfMonth) // 1..7 (Sun=1)
        let leading = weekday - 1
        guard let startDate = cal.date(byAdding: .day, value: -leading, to: firstOfMonth) else { return [] }
        return (0..<42).compactMap { offset in
            guard let d = cal.date(byAdding: .day, value: offset, to: startDate) else { return nil }
            return YearMonthDay(date: d)
        }
    }
}

// YearMonthDay をシートの Identifiable として使う。
extension YearMonthDay: Identifiable {
    var id: String { description }
}
