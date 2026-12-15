# アーキテクチャ指針（architecture_guidance.md）

ミニマム家計簿サンプルの iOS / Android 実装が共通で守るアーキテクチャの約束ごとをまとめます。
本ドキュメントを読んだあとに [`detail_of_functions.md`](detail_of_functions.md) で機能別の詳細に、
[`difference_of_ios_and_android.md`](difference_of_ios_and_android.md) で OS 固有の実装差に進むことを想定しています。

## 1. 大枠：4 層 + 共通テストデータ

```
 ┌──────────────────────────────────────────────┐
 │ UI (View/Composable)                         │ ← 利用者の操作だけを扱う
 │  └─ ViewModel (@Observable / StateFlow)     │ ← 画面状態を保持し、下層に委譲する
 └──────────────────────────────────────────────┘
                   │ Protocol / interface で注入
                   ▼
 ┌──────────────────────────────────────────────┐
 │ Repository                                   │ ← 永続化/通信を抽象化
 └──────────────────────────────────────────────┘
                   │
                   ▼
 ┌──────────────────────────────────────────────┐
 │ DataSource (SwiftData / Room / URLSession等)│ ← 実際の DB・HTTP・OS API
 └──────────────────────────────────────────────┘
```

- **View / ViewModel** は Repository の *interface / protocol* にしか依存しません。
  テストでは `InMemoryLedgerRepository` / `FakeColumnsRepository` に差し替え可能です。
- **Repository** は永続化モデル（Room の `@Entity`、SwiftData の `@Model`）やネットワーク DTO を
  **ドメイン Entity に変換してから** View に渡します。View は DB・HTTP・OS SDK の型を知りません。
- **DataSource** は端末 API に密接（SwiftData / Room / Keychain / Keystore / Vision / ML Kit）。
  テストしづらいので、ロジックは極力ドメイン層に逃がします。
- **共通テストデータ** `SourceCode/ledger-test-cases.json` は iOS/Android 両方のユニットテストから
  参照する、1 つしかない「正解表」です。計算ロジックが両 OS で同じ結果になることを保証します。

## 2. モジュール分割（Feature × Layer）

Layer（domain / data / ui）**の中を**、機能（ledger / calendar / graph / columns / passcode / receipt）で分割しています。
feature 間の依存は原則禁止で、必要なときだけ domain / shared 経由で参照します。

### iOS（`SourceCode/kakeibo_ios/Sources/`）

```
App/
  MinimumKakeiboApp.swift            ← @main / ModelContainer / ScenePhase 監視

Shared/
  OliveGreen.swift                   ← 共通カラーパレット

Domain/                              ← 端末 API に依存しない純粋な値型・計算
  Ledger/                            LedgerEntry / LedgerCategory / MonthPeriod /
                                     MonthlySummary / DayLedger / LedgerAggregator /
                                     CalendarAggregator / YearMonthDay
  Graph/                             CategoryExpense / ExpenseBreakdown /
                                     ExpenseGraphAggregator / ExpenseCsvFormatter /
                                     ExpensePdfRenderer
  Columns/                           SavingColumn / ColumnsSorter
  Passcode/                          PasscodeHasher / PasscodeVerifier / PasscodeStore
  Receipt/                           ReceiptCandidate / ReceiptCandidateExtractor

Data/                                ← 端末 API に接する境界
  Ledger/                            LedgerEntryModel(@Model) / LedgerRepository /
                                     SwiftDataLedgerRepository / InMemoryLedgerRepository
  Columns/                           ColumnsRepository(protocol) /
                                     HttpColumnsRepository / FakeColumnsRepository
  Passcode/                          KeychainPasscodeStore
  Receipt/                           ReceiptOcr(protocol) / VisionReceiptOcr

UI/                                  ← 画面と ViewModel。feature 内で凝集
  Root/                              RootTabView
  Ledger/                            MonthlyLedgerView / MonthlyLedgerViewModel /
                                     LedgerEntryFormView
  Calendar/                          CalendarView / CalendarViewModel / DayLedgerSheet
  Graph/                             ExpenseGraphView / ExpenseGraphViewModel
  Columns/                           ColumnsListView / ColumnsViewModel
  Passcode/                          PasscodeGate / PasscodeLockView /
                                     PasscodeSettingsSheet
```

### Android（`SourceCode/kakeibo_android/app/src/main/java/com/fumiyasac/minimumkakeibo/`）

Kotlin のパッケージ名が物理ディレクトリと 1 対 1 に対応します。

```
MinimumKakeiboApplication.kt         ← Application / AppContainer を保持
MainActivity.kt                      ← FLAG_SECURE / PasscodeGate 連結

shared/
  di/AppContainer.kt                 ← 全 Repository を束ねる Composition Root
  util/MoneyFormat.kt                ← 共通の formatYen(amount)

data/
  ledger/                            LedgerEntryEntity(@Entity) / LedgerEntryDao /
                                     MinimumKakeiboDatabase / LedgerRepository /
                                     RoomLedgerRepository / InMemoryLedgerRepository
  columns/                           ColumnsApi(Retrofit) / ColumnsRepository /
                                     RetrofitColumnsRepository / toColumnsErrorMessage
  passcode/                          KeystorePasscodeStore
  receipt/                           ReceiptOcr(interface) / MlKitReceiptOcr

domain/
  ledger/                            LedgerCategory / LedgerKind / LedgerEntry /
                                     YearMonthDay / MonthlySummary / MonthPeriod /
                                     LedgerAggregator / DayLedger / CalendarAggregator /
                                     LedgerAmountValidator
  graph/                             CategoryExpense / ExpenseBreakdown /
                                     ExpenseGraphAggregator / ExpenseCsvFormatter
  columns/                           SavingColumn / ColumnsSorter
  passcode/                          PasscodeHasher / PasscodeInputValidator /
                                     PasscodeStore / PasscodeVerifier /
                                     PasscodeStoreException / InMemoryPasscodeStore
  receipt/                           ReceiptCandidate / ReceiptCandidateExtractor

ui/
  theme/                             OliveGreenTheme
  root/                              RootScaffold
  ledger/                            MonthlyLedgerScreen / MonthlyLedgerViewModel /
                                     LedgerEntryFormDialog
  calendar/                          CalendarScreen / CalendarViewModel / DayLedgerSheet
  graph/                             ExpenseGraphScreen / ExpenseGraphViewModel /
                                     ExpensePdfRenderer / PdfPrintAdapter
  columns/                           ColumnsScreen / ColumnsViewModel
  passcode/                          PasscodeGate / PasscodeLockScreen /
                                     PasscodeSettingsDialog
```

### feature 間の許される依存

| 依存元 | 許される依存先 |
| --- | --- |
| `ui.<feature>` | 同 feature の `domain.<feature>` と `data.<feature>` / `shared/util` / `ui.theme` |
| `ui.ledger` | `ui.passcode`（設定モーダルの呼び出し）/ `ui.receipt` 相当（本サンプルでは `ui.ledger` 内に取り込む）|
| `ui.calendar` | `ui.ledger`（入力フォームの再利用）|
| `data.<feature>` | 同 feature の `domain.<feature>` のみ |
| `domain.<feature>` | 他 feature には **非依存**。共通の値型（`YearMonthDay` 等）は `domain.ledger` に置き、他 feature が読み込む |
| `shared/di` | 全 `data.<feature>` と `domain.passcode`（`PasscodeStore` 型だけを公開） |

**禁止** ： `data.<X>` が `data.<Y>` を直接読む／`domain.<X>` が `data.<X>` を読む／`domain.<X>` が `ui.<X>` を読む。

## 3. 状態と購読の形

- **iOS**: `@MainActor @Observable` の ViewModel が `state: UiState` を保持します。
  View は `@Bindable var viewModel` 経由で状態を購読し、`onAppear` と `onChange` で副作用を発火させます。
- **Android**: `ViewModel()` + `StateFlow<UiState>` を公開し、Composable は
  `collectAsStateWithLifecycle()` で購読します。
- UiState は常に 3〜4 状態を持ちます：
  `Loading` / `Loaded(summary)` / `Empty`（コラムのみ）/ `Failed(message)`。
- 書き込み系メソッド（`save` / `delete` / `reload`）は ViewModel に閉じ、View からの呼び出しのみを受け付けます。
  View の再評価・再コンポーズで二重発火しないのは、「保存ボタンの `onTap` / `onClick` だけが呼ぶ」から、
  と「集計は Flow / @Query の購読結果から都度計算する」からです。

## 4. 共通ドメインの“唯一の入口”

同じロジックを UI / CSV / PDF / テストで二重実装すると差分が出るため、以下のドメイン関数を
「この結果を使う処理はすべてここを通る」唯一の入口として扱います。

| 用途 | 入口 |
| --- | --- |
| 月次集計（TOP） | `LedgerAggregator.summarize(entries, period)` |
| 日別集計（カレンダー） | `CalendarAggregator.byDay(entries, period)` |
| カテゴリ別支出（グラフ・一覧・CSV・PDF） | `ExpenseGraphAggregator.breakdown(entries, period)` |
| CSV 本文 | `ExpenseCsvFormatter.render(entries, period)` |
| CSV エスケープ単体 | `ExpenseCsvFormatter.escape(raw)` |
| コラム並び | `ColumnsSorter.sortedForDisplay(columns)` |
| OCR 候補抽出 | `ReceiptCandidateExtractor.extract(lines)` |
| パスコード検証値 | `PasscodeHasher.hash(pin, salt)` + `PasscodeVerifier.matches(pin)` |

## 5. テスト戦略

- **ドメインの純粋関数**は共通 JSON を期待値として両 OS で検証します（M1〜M6 で合計 iOS 27 / Android 25）。
- **ViewModel** は InMemory / Fake の Repository を差し込み、状態遷移を検証します（iOS: XCTest + `@MainActor`、Android: JUnit + Turbine + `kotlinx.coroutines.test`）。
- **OS 固有の実 API**（Vision / ML Kit / 印刷ダイアログ / Keystore）は**手動確認**として `README.md` の「未検証項目」に残します。ユニットテストでは呼び出しません。

## 6. DI（Composition Root）

- **iOS**: `MinimumKakeiboApp.init` で `ModelContainer` を作り、`SwiftDataLedgerRepository` と
  `KeychainPasscodeStore` を生成。SwiftUI の `.environment(\.ledgerRepository, …)` と
  `.environment(gate)` を経由して注入します。
- **Android**: `MinimumKakeiboApplication.container` に `AppContainer` を1つ持ち、
  Composable は `LocalContext.current.applicationContext as MinimumKakeiboApplication` から参照します。
  Hilt は本サンプルでは使いません（素朴な手書き DI で意図を見せるため）。

## 7. バックエンドとの関係

`kakeibo_backend` は TypeScript + JSON Server のモックで、**コラムのみ**を配信します。
家計簿の収支データは**全て端末ローカル DB** にあり、通信が無くても登録・編集・削除・集計・出力は動きます。
`ColumnsRepository` がベース URL を抽象化し、iOS は `127.0.0.1:3000`、Android は `10.0.2.2:3000` を既定値にします。

---

書籍本文からは「このファイルを開けば境界が追える」ように、
- 画面 = `ui/<feature>/`
- 画面状態 = `ui/<feature>/<Feature>ViewModel`
- データの正本 = `data/<feature>/`
- 計算の正本 = `domain/<feature>/`

の 4 箇所を指すだけで読者を迷子にさせないことを目標にしています。
