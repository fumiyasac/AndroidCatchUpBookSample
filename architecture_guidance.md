# アーキテクチャ指針（architecture_guidance.md）

ミニマム家計簿サンプルの iOS / Android 実装が共通で守るアーキテクチャの約束ごとをまとめます。
本ドキュメントを読んだあとに [`detail_of_functions.md`](detail_of_functions.md) で機能別の詳細に、
[`difference_of_ios_and_android.md`](difference_of_ios_and_android.md) で OS 固有の実装差に進むことを想定しています。

## 1. 大枠：4 層 MVVM + 共通ドメイン

本サンプルの基本構成は **MVVM** です。ViewModel の下に Repository と DataSource を足した
**4 層 MVVM（View / ViewModel / Repository / DataSource）** に、両 OS 共通の **ドメイン層** を組み合わせます。

```mermaid
flowchart TB
    subgraph PresentationLayer["プレゼンテーション層"]
        direction TB
        V["View<br/>SwiftUI View / Composable<br/><em>利用者の操作だけを扱う</em>"]
        VM["ViewModel<br/>＠Observable / StateFlow&lt;UiState&gt;<br/><em>画面状態を保持し、下層に委譲する</em>"]
    end

    subgraph DataLayer["データ層"]
        direction TB
        R["Repository（interface + 実装）<br/><em>契約の抽象＋ドメイン型への『翻訳』</em>"]
        DS["DataSource<br/>SwiftData / Room / URLSession / Retrofit /<br/>Keychain / Keystore / Vision / ML Kit<br/><em>端末 API への生 I/O に閉じる</em>"]
    end

    subgraph DomainLayer["共通ドメイン（OS 非依存）"]
        direction LR
        VT["値型<br/>LedgerEntry, YearMonthDay,<br/>MonthPeriod, …"]
        PF["純粋関数<br/>LedgerAggregator, ExpenseCsvFormatter,<br/>ColumnsSorter, ReceiptCandidateExtractor, …"]
    end

    V --> VM
    VM -- "Protocol / interface で注入" --> R
    R -- "具象クラスを注入" --> DS

    V -. "読む" .-> VT
    VM -. "使う" .-> PF
    R -. "変換して返す" .-> VT
    DS -. "永続化型を扱う" .-> VT

    FIX["ledger-test-cases.json<br/>両 OS のテストが参照する唯一の正解表"]
    PF -. "期待値と照合" .-> FIX

    classDef pres fill:#e8f0d8,stroke:#336633,color:#1c1f18
    classDef data fill:#fdf2e9,stroke:#b4651e,color:#1c1f18
    classDef dom  fill:#dbe8cc,stroke:#55904d,color:#1c1f18
    classDef fix  fill:#f5f5dc,stroke:#8b7355,color:#1c1f18
    class V,VM pres
    class R,DS data
    class VT,PF dom
    class FIX fix
```

- **実線の下向き矢印** は実行時の依存方向で、上の層は下の層の抽象にのみ依存します。
- **点線の矢印** は共通ドメインへの参照で、どの層からも直接 import してよい値型・純粋関数です。
- 共通ドメインの関数は `SourceCode/ledger-test-cases.json` の期待値と単体テストで照合され、
  iOS と Android で同じ入力に対して同じ結果になることが継続的に保証されます。

### 各層の責務

| 層 | 責務 | してはいけないこと |
| --- | --- | --- |
| **View** | 画面要素の宣言、ユーザー操作イベントの発火、画面状態（UiState）の購読 | 自分で DB・HTTP・OS API を叩くこと、ビジネスルールを持つこと |
| **ViewModel** | `UiState` の保持、ユースケース単位のメソッド（`save` / `delete` / `reload` 等）、Repository の呼び出し、UiState の差し替え | View への参照、DB・HTTP の直接呼び出し、OS 固有型を UI に漏らすこと |
| **Repository**（interface + 実装） | 永続化 / 通信の契約を抽象化、DataSource を 1〜N 個まとめて使い、**ドメイン型にだけ翻訳して返す** | SwiftData モデルや DTO を上位へ漏らすこと、UI の都合でメソッドを増やすこと |
| **DataSource** | 生の I/O（`ModelContext.fetch` / Room DAO / URLSession / Keychain SecItem / Vision 等）に閉じる | バリデーションやビジネスルール、並び替えなど「翻訳」以上の処理を持つこと |

Repository と DataSource を分けることで、ViewModel のテストは Repository の interface を差し替えるだけで済み、
DataSource のテストはフレームワーク固有の設定が必要だが単独で検証できます。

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

Data/                                ← Repository + DataSource を同居させるレイヤ
  Ledger/
    LedgerLocalDataSource.swift      ← DataSource（SwiftData の生 I/O）
    LedgerEntryModel.swift           ← SwiftData `@Model`
    LedgerRepository.swift           ← Repository protocol +
                                       SwiftDataLedgerRepository(具象)
                                       InMemoryLedgerRepository(Fake)
  Columns/
    ColumnsHttpDataSource.swift      ← DataSource（URLSession + Decodable）
    ColumnsRepository.swift          ← Repository protocol +
                                       HttpColumnsRepository(具象)
                                       FakeColumnsRepository(Fake)
  Passcode/
    KeychainPasscodeDataSource.swift ← DataSource（Keychain SecItem の生 I/O）
    KeychainPasscodeStore.swift      ← Repository 実装（`PasscodeStore` protocol）
  Receipt/
    VisionTextRecognizer.swift       ← DataSource（Vision OCR の生実行）
    ReceiptRepository.swift          ← Repository protocol +
                                       DefaultReceiptRepository（OCR + 候補抽出の合成）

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
  ledger/
    LedgerEntryEntity.kt             ← Room `@Entity`
    LedgerEntryDao.kt                ← DataSource（Room DAO）
    MinimumKakeiboDatabase.kt        ← Room の @Database
    LedgerRepository.kt              ← Repository interface + RoomLedgerRepository /
                                       InMemoryLedgerRepository
  columns/
    ColumnsApi.kt                    ← DataSource（Retrofit interface）
    ColumnsHttpDataSource.kt         ← DataSource（Retrofit のビルド + 実行）
    ColumnsRepository.kt             ← Repository interface + RetrofitColumnsRepository
  passcode/
    KeystorePasscodeDataSource.kt    ← DataSource（AES/GCM + filesDir の生 I/O）
    KeystorePasscodeStore.kt         ← Repository 実装（`PasscodeStore` interface）
  receipt/
    ReceiptOcr.kt                    ← DataSource interface（`ReceiptTextRecognizer`） +
                                       MlKitTextRecognizer
    ReceiptRepository.kt             ← Repository interface + DefaultReceiptRepository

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
| `ui.<feature>`（View / ViewModel） | 同 feature の `domain.<feature>` と `data.<feature>` の Repository interface / `shared/util` / `ui.theme` |
| `ui.ledger` | `ui.passcode`（設定モーダルの呼び出し）/ `data.receipt`（レシート Repository） |
| `ui.calendar` | `ui.ledger`（入力フォームの再利用）|
| `data.<feature>` | 同 feature の `domain.<feature>` と、同 feature 内の DataSource / Repository のみ |
| `domain.<feature>` | 他 feature には **非依存**。共通の値型（`YearMonthDay` 等）は `domain.ledger` に置き、他 feature が読み込む |
| `shared/di` | 全 `data.<feature>` と `domain.passcode`（`PasscodeStore` 型だけを公開） |

**禁止** ：
- `data.<X>` が `data.<Y>` を直接読む
- `domain.<X>` が `data.<X>` を読む
- `domain.<X>` が `ui.<X>` を読む
- ViewModel が **DataSource を直接参照** する（必ず Repository を間に挟む）
- View が Repository / DataSource を直接参照する（ViewModel 経由）

## 3. 状態と購読の形

- **iOS**: `@MainActor @Observable` の ViewModel が `state: UiState` を保持します。
  View は `@Bindable var viewModel` 経由で状態を購読し、`onAppear` と `onChange` で副作用を発火させます。
- **Android**: `ViewModel()` + `StateFlow<UiState>` を公開し、Composable は
  `collectAsStateWithLifecycle()` で購読します。
- UiState は常に 3〜4 状態を持ちます：
  `Loading` / `Loaded(summary)` / `Empty`（コラムのみ）/ `Failed(message)`。
- 書き込み系メソッド（`save` / `delete` / `reload`）は ViewModel に閉じ、View からの呼び出しのみを受け付けます。
  View の再評価・再コンポーズで二重発火しないのは、「保存ボタンの `onTap` / `onClick` だけが書き込みを呼ぶ」からです。
  集計は購読の結果として計算されます:
  - **Android**: Room DAO の `Flow<List<Entity>>` が差分を emit → `MutableStateFlow` 経由で UiState が更新
  - **iOS**: `SwiftDataLedgerRepository.upsert` / `delete` が `NotificationCenter` に `.ledgerDidChange` を post し、各タブ View の `.onReceive` が `viewModel.reload()` を呼ぶ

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

4 層 MVVM の **Composition Root**（= 具象クラスを生成する唯一の場所）はアプリ起動側に置きます。
ここで **DataSource → Repository → ViewModel 用の環境値** という順に組み立てます。

- **iOS**: `MinimumKakeiboApp.init` で:
  1. `ModelContainer` から `LedgerLocalDataSource` を作り、`SwiftDataLedgerRepository(dataSource:)` に渡す
  2. `KeychainPasscodeDataSource` を作り、`KeychainPasscodeStore(dataSource:)` に渡す
  3. SwiftUI の `.environment(\.ledgerRepository, …)` と `.environment(gate)` で子ビューに流す
- **Android**: `MinimumKakeiboApplication.container` に `DefaultAppContainer` を 1 つ持ち、
  コンストラクタで DataSource → Repository を順に生成。Composable は
  `LocalContext.current.applicationContext as MinimumKakeiboApplication` から参照します。
  Hilt は本サンプルでは使いません（素朴な手書き DI で 4 層の組み立てを可視化するため）。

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
