import SwiftUI

/// タブバー。TOP・カレンダー・グラフ・コラムの4画面。
/// TOP・カレンダー・グラフは選択年月を共有する（M1 時点では TOP のみが選択月を変えられる）。
struct RootTabView: View {
    @State private var selectedPeriod: MonthPeriod = {
        let cal = Calendar(identifier: .gregorian)
        let comps = cal.dateComponents([.year, .month], from: Date())
        return MonthPeriod(year: comps.year ?? 2027, month: comps.month ?? 1)
    }()

    var body: some View {
        TabView {
            MonthlyLedgerView(period: $selectedPeriod)
                .tabItem {
                    Label("TOP", systemImage: "yensign.circle")
                }

            PlaceholderView(title: "月別家計簿カレンダー", note: "M2 で実装予定")
                .tabItem {
                    Label("カレンダー", systemImage: "calendar")
                }

            PlaceholderView(title: "月別支出グラフ", note: "M3 で実装予定")
                .tabItem {
                    Label("グラフ", systemImage: "chart.pie")
                }

            PlaceholderView(title: "ミニコラム", note: "M4 で実装予定")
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
