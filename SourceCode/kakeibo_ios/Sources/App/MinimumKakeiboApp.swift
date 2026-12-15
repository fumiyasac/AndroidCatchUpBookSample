import SwiftUI
import SwiftData

@main
struct MinimumKakeiboApp: App {
    private let modelContainer: ModelContainer
    @State private var gate: PasscodeGate
    @Environment(\.scenePhase) private var scenePhase

    init() {
        do {
            modelContainer = try ModelContainer(for: LedgerEntryModel.self)
        } catch {
            fatalError("SwiftData ModelContainer の初期化に失敗しました: \(error)")
        }
        _gate = State(initialValue: PasscodeGate(store: KeychainPasscodeStore()))
    }

    var body: some Scene {
        WindowGroup {
            ZStack {
                RootTabView()
                    .environment(\.ledgerRepository, SwiftDataLedgerRepository(container: modelContainer))
                    .environment(gate)
                    .modelContainer(modelContainer)
                    .tint(OliveGreen.primary)

                // ロック中は家計簿の内容を覆い隠す（App スイッチャーのプレビューでも中身を出さない）
                if gate.isLocked {
                    PasscodeLockView(gate: gate)
                        .transition(.opacity)
                }
                // Inactive の瞬間（App スイッチャーが開くとき）に一時的に目隠しを出す
                if scenePhase == .inactive && !gate.isLocked {
                    PrivacyCurtain()
                        .transition(.opacity)
                }
            }
            .animation(.easeInOut(duration: 0.15), value: gate.isLocked)
            .onChange(of: scenePhase) { _, phase in
                switch phase {
                case .background:
                    gate.lockIfEnabled()
                case .active, .inactive:
                    break
                @unknown default:
                    break
                }
            }
        }
    }
}

/// App スイッチャー・サスペンド時に家計簿の内容を覆うカーテン。
private struct PrivacyCurtain: View {
    var body: some View {
        OliveGreen.background.ignoresSafeArea()
            .overlay(
                VStack(spacing: 12) {
                    Image(systemName: "lock").font(.system(size: 40)).foregroundStyle(OliveGreen.primary)
                    Text("ミニマム家計簿").font(.headline)
                }
            )
    }
}
