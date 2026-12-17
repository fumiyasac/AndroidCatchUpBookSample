import SwiftUI

/// タブバー。TOP・カレンダー・グラフ・コラムの4画面。
/// TOP・カレンダー・グラフは選択年月を共有する（M1 時点では TOP のみが選択月を変えられる）。
struct RootTabView: View {
    @State private var selectedPeriod: MonthPeriod

    /// `initialPeriod` を渡すと起動時の月をそれで固定できる（開発時の seed 用途）。
    /// nil なら実行時点の年月を既定にする。
    init(initialPeriod: MonthPeriod? = nil) {
        if let initialPeriod {
            _selectedPeriod = State(initialValue: initialPeriod)
        } else {
            let cal = Calendar(identifier: .gregorian)
            let comps = cal.dateComponents([.year, .month], from: Date())
            _selectedPeriod = State(initialValue: MonthPeriod(year: comps.year ?? 2027, month: comps.month ?? 1))
        }
    }

    var body: some View {
        TabView {
            MonthlyLedgerView(period: $selectedPeriod)
                .tabItem {
                    Label("TOP", systemImage: "yensign.circle")
                }

            CalendarView(period: $selectedPeriod)
                .tabItem {
                    Label("カレンダー", systemImage: "calendar")
                }

            ExpenseGraphView(period: $selectedPeriod)
                .tabItem {
                    Label("グラフ", systemImage: "chart.pie")
                }

            ColumnsListView()
                .tabItem {
                    Label("コラム", systemImage: "newspaper")
                }
        }
    }
}

struct PlaceholderView: View {
    let title: String
    let note: String

    var body: some View {
        NavigationStack {
            VStack(spacing: 16) {
                Image(systemName: "hammer")
                    .font(.system(size: 48))
                    .foregroundStyle(OliveGreen.primary)
                Text(title).font(.title2).fontWeight(.semibold)
                Text(note).font(.callout).foregroundStyle(.secondary)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(OliveGreen.background)
            .navigationTitle(title)
        }
    }
}
