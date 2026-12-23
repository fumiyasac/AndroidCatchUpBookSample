import SwiftUI
import SwiftData

@main
struct MinimumKakeiboApp: App {
    private let modelContainer: ModelContainer
    private let ledgerRepository: any LedgerRepository
    private let columnsRepository: any ColumnsRepository
    /// 初期月。通常は nil（＝起動時点の年月）だが、`--seed-fixture` 起動時は 2027 年 4 月に揃える。
    private let initialPeriod: MonthPeriod?
    @State private var gate: PasscodeGate
    @Environment(\.scenePhase) private var scenePhase

    /// 4 層 MVVM の Composition Root。
    /// ここで DataSource → Repository の順に組み立て、Environment で下位 View に注入する。
    init() {
        let container: ModelContainer
        do {
            container = try ModelContainer(for: LedgerEntryModel.self)
        } catch {
            fatalError("SwiftData ModelContainer の初期化に失敗しました: \(error)")
        }
        self.modelContainer = container

        // DataSource → Repository
        let ledgerDataSource = LedgerLocalDataSource(container: container)
        let repository = SwiftDataLedgerRepository(dataSource: ledgerDataSource)
        self.ledgerRepository = repository

        // 開発時のスクリーンショット収集用フィクスチャ投入（本番起動では何もしない）
        if FixtureSeeder.isRequested {
            FixtureSeeder.seed(into: repository)
            self.initialPeriod = FixtureSeeder.initialPeriod
        } else {
            self.initialPeriod = nil
        }

        let passcodeDataSource = KeychainPasscodeDataSource()
        let passcodeStore = KeychainPasscodeStore(dataSource: passcodeDataSource)
        _gate = State(initialValue: PasscodeGate(store: passcodeStore))

        // Columns: HTTP を本命、mock-columns.json を予備にしたフォールバック構成。
        // backend が立っていない実機でも 5 件のコラムが表示される。
        let httpColumns = HttpColumnsRepository(
            dataSource: ColumnsHttpDataSource(baseURL: URL(string: "http://127.0.0.1:3000")!)
        )
        let bundledColumns = BundledColumnsRepository()
        self.columnsRepository = FallbackColumnsRepository(primary: httpColumns, fallback: bundledColumns)
    }

    var body: some Scene {
        WindowGroup {
            ZStack {
                RootTabView(initialPeriod: initialPeriod)
                    .environment(\.ledgerRepository, ledgerRepository)
                    .environment(\.columnsRepository, columnsRepository)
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
