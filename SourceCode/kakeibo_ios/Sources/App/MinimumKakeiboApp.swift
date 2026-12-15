import SwiftUI
import SwiftData

@main
struct MinimumKakeiboApp: App {
    private let modelContainer: ModelContainer

    init() {
        do {
            modelContainer = try ModelContainer(for: LedgerEntryModel.self)
        } catch {
            fatalError("SwiftData ModelContainer の初期化に失敗しました: \(error)")
        }
    }

    var body: some Scene {
        WindowGroup {
            RootTabView()
                .environment(\.ledgerRepository, SwiftDataLedgerRepository(container: modelContainer))
                .modelContainer(modelContainer)
                .tint(OliveGreen.primary)
        }
    }
}
