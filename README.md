# ミニマム家計簿 — サンプルコード

[![CI](https://github.com/fumiyasac/AndroidCatchUpBookSample/actions/workflows/ci.yml/badge.svg?branch=feat/bootstrap-top)](https://github.com/fumiyasac/AndroidCatchUpBookSample/actions/workflows/ci.yml)

『iOSアプリと比較して学ぶAndroidアプリキャッチアップBook』（2027年4月・技術書典22頒布予定）に掲載する、
実際に動く家計簿サンプルのソースコード一式です。

読者が **SwiftUI でひとつの操作を通す → Jetpack Compose で同じ操作を通す → 同じ入力で同じ結果になることを照合する**、
という順で学習できるように構成しています。

## 目次

- [ドキュメント](#ドキュメント)
- [画面と機能のハイライト（スクリーンショット）](#画面と機能のハイライトスクリーンショット)
- [リポジトリ構成とモジュール分割](#リポジトリ構成とモジュール分割)
- [動作確認済みのツール・SDK](#動作確認済みのツールsdk)
- [初回セットアップ](#初回セットアップ)
- [機能別の実ファイル・型対応表](#機能別の実ファイル型対応表)
- [進行中のマイルストーン](#進行中のマイルストーン)
- [CI（GitHub Actions）](#cigithub-actions)
- [ライセンス](#ライセンス)

## ドキュメント

| ドキュメント | 内容 |
| --- | --- |
| [architecture_guidance.md](architecture_guidance.md) | 4 層構成、feature 分割、feature 間の依存ルール、共通ドメインの「唯一の入口」 |
| [detail_of_functions.md](detail_of_functions.md) | 6 機能の画面・バリデーション・データフロー・期待値（`ledger-test-cases.json`との対応） |
| [difference_of_ios_and_android.md](difference_of_ios_and_android.md) | 同じ仕様に対する SwiftUI vs Compose、SwiftData vs Room、Keychain vs Keystore、Vision vs ML Kit の実装差 |

## 画面と機能のハイライト（スクリーンショット）

スクリーンショットは `docs/screenshots/` に配置します（撮影手順は [`docs/screenshots/README.md`](docs/screenshots/README.md) を参照）。

### 収入＆支出 TOP
同じ年月を 3 タブで共有し、明細の追加・編集・削除が他タブにも即反映される起点の画面。
| iOS | Android |
| --- | --- |
| ![iOS TOP](docs/screenshots/top_ios.png) | ![Android TOP](docs/screenshots/top_android.png) |

### 明細入力フォーム
カテゴリ・金額・メモ・日付を入れて保存。**金額は 1 以上 9,999,999,999 以下の半角整数のみ**受理し、全角数字や負数は拒否します。支出モード時だけ「レシート読み取り」が現れます。
| iOS | Android |
| --- | --- |
| ![iOS form](docs/screenshots/entry_form_ios.png) | ![Android form](docs/screenshots/entry_form_android.png) |

### 月別家計簿カレンダー
日曜始まり 6 週 × 7 日。マスごとに収入 `+◯円` / 支出 `−◯円` を表示。日タップで日別明細シートが開き、「追加」からフォームを **選択日で埋めた状態** で呼び出せます。
| iOS | Android |
| --- | --- |
| ![iOS calendar](docs/screenshots/calendar_ios.png) | ![Android calendar](docs/screenshots/calendar_android.png) |

### 月別支出グラフ + CSV/PDF 出力
金額降順→カテゴリ ID 昇順でドーナツと一覧を描画。右上「出力」から UTF-8 BOM + CRLF の CSV 保存、または A4 縦の PDF を OS の印刷ダイアログに乗せられます。
| iOS | Android |
| --- | --- |
| ![iOS graph](docs/screenshots/graph_ios.png) | ![Android graph](docs/screenshots/graph_android.png) |

### ミニコラム一覧
`kakeibo_backend` から 5 件を取得し公開日降順→ID昇順で表示。**Loading / Loaded / Empty / Failed** の 4 状態を区別して、失敗時は「再試行」で復帰できます。
| iOS | Android |
| --- | --- |
| ![iOS columns](docs/screenshots/columns_ios.png) | ![Android columns](docs/screenshots/columns_android.png) |

### 覗き見防止パスコード（設定画面）
TOP の歯車から有効化。有効時は起動時とバックグラウンド復帰時に全画面ロックし、アプリ切替画面にも家計簿の中身を映しません。**平文 PIN は保存せず、SHA-256 + 16B ソルトのハッシュ**を iOS Keychain / AndroidKeyStore 下で管理します。
| iOS | Android |
| --- | --- |
| ![iOS passcode settings](docs/screenshots/passcode_settings_ios.png) | ![Android passcode settings](docs/screenshots/passcode_settings_android.png) |

> ロック画面（全画面）とレシート読み取りの候補カードは、端末での実操作が必要なため本 README では省略しています。
> 撮影したいときは [`docs/screenshots/README.md`](docs/screenshots/README.md) のコマンドを参考に `passcode_lock_*.png` / `receipt_*.png` を追加してください。

## リポジトリ構成とモジュール分割

### 1. リポジトリの全体構造

リポジトリは **3 つの独立したプロジェクト** と、それらが共通で参照する **1 つのテストデータ** から成ります。
配置と依存関係は次の通りです。

```mermaid
graph TB
    subgraph Root["AndroidCatchUpBookSample/"]
        direction TB

        subgraph Docs["ドキュメント層"]
            README["README.md"]
            ARCH["architecture_guidance.md"]
            DETAIL["detail_of_functions.md"]
            DIFF["difference_of_ios_and_android.md"]
            SHOTS["docs/screenshots/*.png"]
        end

        subgraph Source["SourceCode/"]
            FIXTURE["ledger-test-cases.json<br/>両OSから参照する唯一の正解表"]
            IOS["kakeibo_ios/<br/>Swift + SwiftUI + SwiftData"]
            AND["kakeibo_android/<br/>Kotlin + Compose + Room"]
            BE["kakeibo_backend/<br/>TypeScript + JSON Server"]
        end

        CI[".github/workflows/ci.yml<br/>3ジョブ並列 CI"]
    end

    IOS -. GET /columns .-> BE
    AND -. GET /columns .-> BE
    IOS -. 単体テストが参照 .-> FIXTURE
    AND -. 単体テストが参照 .-> FIXTURE
    CI --> IOS
    CI --> AND
    CI --> BE

    classDef docs fill:#f5f5dc,stroke:#8b7355
    classDef src fill:#e8f0d8,stroke:#336633
    classDef ci fill:#fdf2e9,stroke:#b4651e
    class README,ARCH,DETAIL,DIFF,SHOTS docs
    class FIXTURE,IOS,AND,BE src
    class CI ci
```

> `Memo/` と `Book/` は執筆用で `.gitignore` 対象。公開リポジトリには含まれません。

### 2. アーキテクチャ全体像（4 層 MVVM ＋ 共通ドメイン）

iOS / Android は同一のアーキテクチャに従います。View からの矢印は依存方向を示し、
**上の層は下の層にしか依存しない** ことを保証します。

```mermaid
flowchart TB
    subgraph PresentationLayer["プレゼンテーション層"]
        V[View<br/>SwiftUI View / Composable]
        VM[ViewModel<br/>＠Observable / StateFlow]
    end
    subgraph DataLayer["データ層"]
        R[Repository interface<br/>翻訳者]
        DS[DataSource<br/>生の I/O 境界]
    end
    subgraph DomainLayer["共通ドメイン層"]
        E[値型<br/>LedgerEntry など]
        P[純粋関数<br/>LedgerAggregator など]
    end
    subgraph External["端末外部"]
        DB[(SwiftData / Room)]
        NET[(URLSession / Retrofit)]
        OS[Keychain / Keystore / Vision / ML Kit]
    end

    V --> VM
    VM --> R
    R --> DS
    DS --> DB
    DS --> NET
    DS --> OS

    V -.読む.-> E
    VM -.使う.-> P
    R -.変換する.-> E
    DS -.永続化型を扱う.-> E

    classDef pres fill:#e8f0d8,stroke:#336633
    classDef data fill:#fdf2e9,stroke:#b4651e
    classDef dom fill:#dbe8cc,stroke:#55904d
    classDef ext fill:#f5f5f5,stroke:#999
    class V,VM pres
    class R,DS data
    class E,P dom
    class DB,NET,OS ext
```

| 層 | 役割 | してはいけないこと |
| --- | --- | --- |
| **View** | 画面要素の宣言、ユーザー操作イベントの発火、`UiState` の購読 | 自分で DB・HTTP・OS API を叩くこと |
| **ViewModel** | `UiState` の保持、ユースケース単位のメソッド（`save` / `delete` / `reload` 等）、Repository の呼び出し | View 参照、DB / HTTP 直接呼び、OS 固有型を UI に漏らすこと |
| **Repository** | 永続化・通信の契約を interface / protocol で抽象化し、ドメイン型にだけ翻訳して返す | SwiftData / Room の永続化モデルや DTO を上位へ漏らすこと |
| **DataSource** | 生の I/O（`ModelContext.fetch` / Room DAO / URLSession / Keychain SecItem / Vision 等）に閉じる | バリデーションや並び替えなどビジネスルールを持つこと |
| **共通ドメイン** | OS に依存しない値型（`LedgerEntry` 等）と純粋関数（`LedgerAggregator` 等）。両 OS の実装が同一結果になることをテストで保証 | 端末 API・UI・Repository の実装詳細を知ること |

### 3. Feature × Layer マトリクス

本サンプルはレイヤを固定した上で、**Feature（機能）単位でサブディレクトリに分割** します。
feature 間の依存は原則禁止、共通要素は `shared/` と `domain.ledger`（基底値型）に逃がします。

| Layer \ Feature | `ledger` | `calendar` | `graph` | `columns` | `passcode` | `receipt` | `root/shared` |
| --- | --- | --- | --- | --- | --- | --- | --- |
| **UI** | TOP + 入力フォーム | 月カレンダー + 日別シート | ドーナツ + 出力メニュー | 一覧 + 詳細 | ロック画面 + 設定 | （入力フォーム内に統合） | タブ / テーマ / FormatYen |
| **Domain** | Entity・値型・集計・バリデーション | 日別集計 | カテゴリ別集計・CSV整形 | DTO・並び替え | ハッシュ化・検証値 | 候補抽出 | — |
| **Data** | Room DAO / SwiftData `@Model`＋Repository | （Ledger を再利用） | （Ledger を再利用） | Retrofit API / URLSession ＋ Repository | Keychain / Keystore DataSource ＋ Repository | OCR Recognizer ＋ Repository | AppContainer（DI） |

### 4. iOS 側ディレクトリ構成

```text
SourceCode/kakeibo_ios/
├─ project.yml                     XcodeGen 入力（*.xcodeproj は .gitignore）
├─ Sources/
│  ├─ App/
│  │  └─ MinimumKakeiboApp.swift   @main / ModelContainer / ScenePhase 監視 / Composition Root
│  ├─ Shared/
│  │  └─ OliveGreen.swift          共通カラーパレット
│  ├─ Debug/
│  │  └─ FixtureSeeder.swift       --seed-fixture 起動引数でテスト明細6件を投入
│  ├─ Domain/                      端末 API に依存しない純粋な値型・計算
│  │  ├─ Ledger/                   LedgerEntry, LedgerCategory, YearMonthDay,
│  │  │                            MonthPeriod, MonthlySummary, DayLedger,
│  │  │                            LedgerAggregator, CalendarAggregator, LedgerAmountValidator
│  │  ├─ Graph/                    CategoryExpense, ExpenseBreakdown,
│  │  │                            ExpenseGraphAggregator, ExpenseCsvFormatter,
│  │  │                            ExpensePdfRenderer
│  │  ├─ Columns/                  SavingColumn, ColumnsSorter
│  │  ├─ Passcode/                 PasscodeHasher, PasscodeInputValidator,
│  │  │                            PasscodeStore(protocol), PasscodeVerifier,
│  │  │                            PasscodeStoreError, InMemoryPasscodeStore
│  │  └─ Receipt/                  ReceiptCandidate, ReceiptCandidateExtractor
│  ├─ Data/                        Repository + DataSource を同居させる層
│  │  ├─ Ledger/
│  │  │  ├─ LedgerEntryModel.swift            SwiftData @Model
│  │  │  ├─ LedgerLocalDataSource.swift       DataSource（ModelContext の生 I/O）
│  │  │  └─ LedgerRepository.swift            protocol + SwiftDataLedgerRepository +
│  │  │                                        InMemoryLedgerRepository(Fake)
│  │  ├─ Columns/
│  │  │  ├─ ColumnsHttpDataSource.swift       DataSource（URLSession + Decodable）
│  │  │  └─ ColumnsRepository.swift           protocol + HttpColumnsRepository +
│  │  │                                        FakeColumnsRepository(Fake)
│  │  ├─ Passcode/
│  │  │  ├─ KeychainPasscodeDataSource.swift  DataSource（Keychain SecItem の生 I/O）
│  │  │  └─ KeychainPasscodeStore.swift       PasscodeStore の本番実装（Repository 位置付け）
│  │  └─ Receipt/
│  │     ├─ VisionTextRecognizer.swift        DataSource（Vision OCR）
│  │     └─ ReceiptRepository.swift           protocol + DefaultReceiptRepository
│  └─ UI/                          画面と ViewModel。feature 内で凝集
│     ├─ Root/                     RootTabView
│     ├─ Ledger/                   MonthlyLedgerView, MonthlyLedgerViewModel,
│     │                            LedgerEntryFormView
│     ├─ Calendar/                 CalendarView, CalendarViewModel, DayLedgerSheet
│     ├─ Graph/                    ExpenseGraphView, ExpenseGraphViewModel
│     ├─ Columns/                  ColumnsListView, ColumnsViewModel
│     └─ Passcode/                 PasscodeGate, PasscodeLockView,
│                                  PasscodeSettingsSheet
├─ Tests/                          swift-testing（import Testing）
│                                  共通 JSON と InMemory 実装で ViewModel/ドメインを検証
└─ UITests/
   └─ ScreenshotTests.swift        README 用スクリーンショットを自動撮影
```

### 5. Android 側ディレクトリ構成（パッケージ＝ディレクトリ）

```text
SourceCode/kakeibo_android/
├─ settings.gradle.kts / build.gradle.kts
├─ gradle/libs.versions.toml       依存バージョン集中管理（Version Catalog）
├─ app/
│  ├─ build.gradle.kts
│  └─ src/
│     ├─ main/
│     │  ├─ AndroidManifest.xml
│     │  └─ java/com/fumiyasac/minimumkakeibo/
│     │     ├─ MinimumKakeiboApplication.kt  Application / AppContainer を保持
│     │     ├─ MainActivity.kt               Compose ルート / FLAG_SECURE / seed_fixture 受け
│     │     ├─ shared/
│     │     │  ├─ di/AppContainer.kt         Composition Root（DataSource → Repository を組立）
│     │     │  └─ util/MoneyFormat.kt        共通フォーマッタ fun formatYen(amount)
│     │     ├─ data/
│     │     │  ├─ ledger/                    LedgerEntryEntity(@Entity), LedgerEntryDao,
│     │     │  │                              MinimumKakeiboDatabase, LedgerRepository +
│     │     │  │                              RoomLedgerRepository + InMemoryLedgerRepository
│     │     │  ├─ columns/                   ColumnsApi(Retrofit), ColumnsHttpDataSource,
│     │     │  │                              ColumnsRepository + RetrofitColumnsRepository
│     │     │  ├─ passcode/                  KeystorePasscodeDataSource, KeystorePasscodeStore
│     │     │  ├─ receipt/                   ReceiptTextRecognizer(interface),
│     │     │  │                              MlKitTextRecognizer, ReceiptRepository
│     │     │  │                              + DefaultReceiptRepository
│     │     │  └─ debug/FixtureSeeder.kt     seed_fixture Intent extra 時にテスト明細6件を投入
│     │     ├─ domain/
│     │     │  ├─ ledger/                    LedgerEntry, LedgerCategory, LedgerKind,
│     │     │  │                              YearMonthDay, MonthlySummary, MonthPeriod,
│     │     │  │                              LedgerAggregator, DayLedger,
│     │     │  │                              CalendarAggregator, LedgerAmountValidator
│     │     │  ├─ graph/                     CategoryExpense, ExpenseBreakdown,
│     │     │  │                              ExpenseGraphAggregator, ExpenseCsvFormatter
│     │     │  ├─ columns/                   SavingColumn, ColumnsSorter
│     │     │  ├─ passcode/                  PasscodeHasher, PasscodeInputValidator,
│     │     │  │                              PasscodeStore(interface), PasscodeVerifier,
│     │     │  │                              PasscodeStoreException, InMemoryPasscodeStore
│     │     │  └─ receipt/                   ReceiptCandidate, ReceiptCandidateExtractor
│     │     └─ ui/
│     │        ├─ theme/OliveGreenTheme.kt   カラーパレット + MaterialTheme 定義
│     │        ├─ root/RootScaffold.kt       Scaffold + BottomBar + initialPeriod 受け
│     │        ├─ ledger/                    MonthlyLedgerScreen, MonthlyLedgerViewModel,
│     │        │                              LedgerEntryFormDialog
│     │        ├─ calendar/                  CalendarScreen, CalendarViewModel, DayLedgerSheet
│     │        ├─ graph/                     ExpenseGraphScreen, ExpenseGraphViewModel,
│     │        │                              ExpensePdfRenderer, PdfPrintAdapter
│     │        ├─ columns/                   ColumnsScreen, ColumnsViewModel
│     │        └─ passcode/                  PasscodeGate, PasscodeLockScreen,
│     │                                       PasscodeSettingsScreen
│     ├─ debug/                              開発ビルドのみに取り込む設定
│     │  ├─ AndroidManifest.xml              network_security_config を注入
│     │  └─ res/xml/network_security_config.xml  10.0.2.2 / 127.0.0.1 の平文 HTTP 許可
│     └─ test/java/com/fumiyasac/minimumkakeibo/
│                                            JUnit4 + Turbine + kotlinx.coroutines.test +
│                                            Mockito-core（ReceiptRepository の Uri 用）
```

### 6. バックエンド側ディレクトリ構成

```text
SourceCode/kakeibo_backend/
├─ package.json                     npm run typecheck / dev / dev:lan / build:db
├─ tsconfig.json                    TypeScript 5.4、strict
├─ src/
│  ├─ types.ts                      SavingColumn 型（クライアント側 DTO と一致）
│  ├─ columns.ts                    記事 5 件のインライン定義
│  └─ generate-db.ts                src/columns.ts から db.json を生成
└─ (db.json は .gitignore。npm run build:db で再生成)
```

### 7. feature 間の依存ルール

```mermaid
flowchart LR
    UIF["ui.&lt;feature&gt;"]
    DATAF["data.&lt;feature&gt;"]
    DOMF["domain.&lt;feature&gt;"]
    DOML["domain.ledger<br/>共通値型の置き場"]
    SHARED["shared.util / shared.di / ui.theme"]
    DI["Composition Root<br/>App.init / AppContainer"]

    UIF -->|UiState / ViewModel| DATAF
    UIF --> DOMF
    UIF --> DOML
    UIF --> SHARED

    DATAF --> DOMF
    DATAF --> DOML

    DI --> DATAF
    DI --> DOMF

    classDef ui fill:#dbe8cc,stroke:#55904d
    classDef data fill:#fdf2e9,stroke:#b4651e
    classDef dom fill:#f5f5dc,stroke:#8b7355
    classDef shared fill:#e8f0d8,stroke:#336633
    class UIF ui
    class DATAF data
    class DOMF,DOML dom
    class SHARED,DI shared
```

| 依存元 | 依存してよい | 依存してはいけない |
| --- | --- | --- |
| `ui.<feature>` | 同 feature の `data.<feature>` の Repository interface、同 feature の `domain.<feature>`、`domain.ledger`、`shared/util`、`ui.theme` | 他 feature の内部型、DataSource（必ず Repository 経由） |
| `data.<feature>` | 同 feature の `domain.<feature>`、`domain.ledger`、同 feature 内の DataSource | 他 `data.<Y>`、`ui.*` |
| `domain.<feature>` | `domain.ledger`（共通値型） | 他 feature の `domain`、`data.*`、`ui.*` |
| `shared.di`（Composition Root） | 全 `data.<feature>` の具象、`domain.passcode.PasscodeStore` 等の公開型 | — |

**例外** として許している横断依存:
- `ui.ledger` → `ui.passcode`（TOP の歯車ボタンから設定ダイアログを開くため）
- `ui.ledger` → `data.receipt`（支出フォーム内でレシート読み取り Repository を使うため）
- `ui.calendar` → `ui.ledger`（日別シートから `LedgerEntryFormDialog` を再利用するため）

### 8. 共通ドメインの「唯一の入口」

同じロジックを UI / CSV / PDF / テストで二重実装すると差分が出るため、
以下のドメイン関数を「この結果を使う処理はすべてここを通る」唯一の入口として扱います。
iOS と Android で同名・同シグネチャで並行実装され、
`SourceCode/ledger-test-cases.json` を期待値として両 OS の単体テストが照合します。

| 用途 | 入口（両 OS 共通） |
| --- | --- |
| 月次集計（TOP） | `LedgerAggregator.summarize(entries, period)` |
| 日別集計（カレンダー） | `CalendarAggregator.byDay(entries, period)` |
| カテゴリ別支出（グラフ・CSV・PDF） | `ExpenseGraphAggregator.breakdown(entries, period)` |
| CSV 本文 | `ExpenseCsvFormatter.render(entries, period)` |
| CSV エスケープ単体 | `ExpenseCsvFormatter.escape(raw)` |
| コラム並び | `ColumnsSorter.sortedForDisplay(columns)` |
| OCR 候補抽出 | `ReceiptCandidateExtractor.extract(lines)` |
| パスコード検証値 | `PasscodeHasher.hash(pin, salt)` + `PasscodeVerifier.matches(pin)` |

アーキテクチャ全般は [`architecture_guidance.md`](architecture_guidance.md)、
機能ごとの深掘りは [`detail_of_functions.md`](detail_of_functions.md)、
iOS / Android 固有の違いは [`difference_of_ios_and_android.md`](difference_of_ios_and_android.md) を参照してください。

## 動作確認済みのツール・SDK

| ツール | バージョン |
| --- | --- |
| macOS | 15 / Darwin 27.2 |
| Xcode | 27.2（CI は `latest-stable` = 26.x） |
| Swift | 6.4.2 |
| iOS Deployment Target | 17.0（ローカル検証は iPhone 17 Pro / iOS 26.x Simulator） |
| XcodeGen | 2.49.1 |
| Android Studio | Narwhal 以降 |
| Android SDK | compileSdk 36 / targetSdk 36 / minSdk 26（Google Play の 2025 以降要件に合わせて 36） |
| Kotlin | 2.0.x |
| AGP | 8.9.1 |
| Gradle | 8.11.1 |
| JDK | 17 (Temurin) |
| Node.js | 22.x |
| npm | 10.x |
| Retrofit | 2.11.0（+ `converter-kotlinx-serialization`） |
| ML Kit Text Recognition (JA) | 16.0.1 |

## 初回セットアップ

```bash
# 1. クローン
git clone https://github.com/fumiyasac/AndroidCatchUpBookSample.git
cd AndroidCatchUpBookSample

# 2. ミニコラム API（別ターミナルで起動したまま）
cd SourceCode/kakeibo_backend
npm ci
npm run dev   # http://127.0.0.1:3000/columns などで応答
# （端末実機から当てるときは `npm run dev:lan`）

# 3. iOS（別ターミナル）
cd SourceCode/kakeibo_ios
xcodegen generate              # project.yml から MinimumKakeibo.xcodeproj を生成
open MinimumKakeibo.xcodeproj  # Xcode で iPhone 17 Pro / iOS 26.x Simulator に Run
# コマンドライン検証:
# xcodebuild -scheme MinimumKakeibo -destination 'platform=iOS Simulator,name=iPhone 17 Pro,OS=26.5' test

# 4. Android（別ターミナル）
cd SourceCode/kakeibo_android
./gradlew assembleDebug        # Gradle Wrapper 同梱
./gradlew testDebugUnitTest    # JVM ユニットテスト
# もしくは Android Studio で開いて Emulator で実行
```

### API のベース URL

| 実行環境 | URL |
| --- | --- |
| iOS Simulator | `http://127.0.0.1:3000` |
| Android Emulator（標準 AVD） | `http://10.0.2.2:3000` |
| 実機（iOS/Android）→ 開発機 | `http://<開発機のLAN IP>:3000` |

JSON Server は既定でローカルループバックのみ待受します。実機から接続する場合は
`npm run dev:lan` を使い、開発ビルドの接続先ホストに限定してローカル HTTP 許可を設定します。

## 機能別の実ファイル・型対応表

本節は読者が「ある画面の操作」から対応する **実装ファイル** を 1 分で特定できるようにするための索引です。
各機能について以下 4 つを並べます。

- **概要**：画面要素と操作の要点
- **iOS 実装スタック**：操作 → View → ViewModel → Repository → DataSource の順に実ファイルパスを示す
- **Android 実装スタック**：同じ構造を Kotlin 側で示す
- **シーケンス**：操作から状態更新までの流れを Mermaid 図で示す（主要機能のみ）

> 共通ドメイン（`domain.*`）は両 OS で同一シグネチャの純粋関数です。ViewModel 層から呼び、
> 計算結果の同一性は `ledger-test-cases.json` を期待値とする単体テストで保証されています。

---

### 1. 収入＆支出 TOP（明細一覧・追加・編集・削除）

**概要** — 選択月の収入合計・支出合計・差額、日付昇順 → 明細 ID 昇順の明細一覧、
右下 FAB からの追加、行タップでの編集、確認ダイアログ付き削除。

**iOS 実装スタック**

```
UI/Ledger/MonthlyLedgerView.swift              View（画面描画）
  └─ UI/Ledger/MonthlyLedgerViewModel.swift     @MainActor @Observable
      └─ Data/Ledger/LedgerRepository.swift     protocol / SwiftDataLedgerRepository
          └─ Data/Ledger/LedgerLocalDataSource.swift   ModelContext ラッパー
              └─ Data/Ledger/LedgerEntryModel.swift    SwiftData @Model
  （Domain/Ledger/LedgerAggregator.summarize(entries:for:) で集計）
UI/Ledger/LedgerEntryFormView.swift            明細入力フォーム
```

**Android 実装スタック**

```
ui/ledger/MonthlyLedgerScreen.kt               Composable
  └─ ui/ledger/MonthlyLedgerViewModel.kt        ViewModel + StateFlow<MonthlyLedgerUiState>
      └─ data/ledger/LedgerRepository.kt        interface / RoomLedgerRepository
          └─ data/ledger/LedgerEntryDao.kt      Room @Dao（DataSource）
              └─ data/ledger/LedgerEntryEntity.kt  Room @Entity
  （domain/ledger/MonthlySummary.kt の LedgerAggregator.summarize(entries, period) で集計）
ui/ledger/LedgerEntryFormDialog.kt             明細入力ダイアログ
```

**シーケンス — 明細を保存して TOP / カレンダー / グラフに反映**

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Form as LedgerEntryForm<br/>(View / Dialog)
    participant VM as MonthlyLedgerViewModel
    participant Repo as LedgerRepository<br/>(interface)
    participant DS as DataSource<br/>(SwiftData / Room DAO)
    participant Domain as LedgerAggregator<br/>(純粋関数)
    participant Other as 他タブの ViewModel<br/>(Calendar / Graph)

    User->>Form: 保存ボタンをタップ
    Form->>VM: save(entry)
    VM->>Repo: upsert(entry)
    Repo->>DS: 変換後に書き込み
    DS-->>Repo: 書き込み完了
    Note over Repo,Other: iOS: NotificationCenter に .ledgerDidChange を post<br/>Android: Room DAO の Flow<List<Entity>> が差分 emit
    Repo-->>Other: 変更の通知
    Other->>Repo: loadMonth / observeMonth
    Repo-->>Other: [LedgerEntry]（ドメイン型）
    Other->>Domain: summarize / byDay / breakdown
    Domain-->>Other: UiState
    Other-->>User: TOP / Calendar / Graph を再描画
```

**観察できる状態変化** — 当月の収入合計・支出合計・差額、明細一覧、カレンダーのマス合計、
グラフの構成比すべてが同一トランザクションで更新されます。

---

### 2. 月別家計簿カレンダー（日別集計・日別シート）

**概要** — 日曜始まり 6 週 × 7 日、各マスに `+◯円` / `−◯円` の日別小計。日タップで日別シート、
シート内の「追加」からフォームを **選択日で初期化** して開く。

**iOS 実装スタック**

```
UI/Calendar/CalendarView.swift                 View（LazyVGrid 42 マス）
  └─ UI/Calendar/CalendarViewModel.swift        状態管理 + dayLedger(for:) キャッシュ
      └─ Data/Ledger/LedgerRepository.swift     loadMonth(_:)
  （Domain/Ledger/DayLedger.swift の CalendarAggregator.byDay で集計、
     CalendarView.gridCells(for:) で 42 マスを生成）
UI/Calendar/DayLedgerSheet.swift               日別明細シート（iOS .sheet）
UI/Ledger/LedgerEntryFormView.swift            「追加」で initialDate を渡して再利用
```

**Android 実装スタック**

```
ui/calendar/CalendarScreen.kt                  Composable（LazyVerticalGrid 7 列）
  └─ ui/calendar/CalendarViewModel.kt           StateFlow<CalendarUiState>
      └─ data/ledger/LedgerRepository.kt        observeMonth(period)
  （domain/ledger/DayLedger.kt の CalendarAggregator.byDay で集計、
     CalendarGrid.cells(period) で 42 マスを生成）
ui/calendar/DayLedgerSheet.kt                  日別明細シート（Material3 ModalBottomSheet）
ui/ledger/LedgerEntryFormDialog.kt             「追加」で initialDate を渡して再利用
```

**シーケンス — 日マスをタップして追加フォームへ**

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Cal as CalendarView / Screen
    participant VM as CalendarViewModel
    participant Sheet as DayLedgerSheet
    participant Form as LedgerEntryForm

    User->>Cal: 4/3 マスをタップ
    Cal->>Cal: selectedDate = YearMonthDay(2027,4,3)
    Cal->>VM: dayLedger(for: selectedDate)
    VM-->>Sheet: DayLedger（当日の合計＋明細）
    User->>Sheet: 「追加」ボタンをタップ
    Sheet-->>Cal: onAdd()
    Cal->>Form: initialDate = selectedDate, editing = nil で開く
    Form-->>User: 日付欄が 2027-04-03 で埋まった状態で表示
```

**観察できる状態変化** — 2027 年 4 月のマスは `4/1 +200,000`、`4/3 −2,000`、`4/30 −3,000` に色が入ります。
シートからの追加・編集・削除は TOP とグラフにも即時反映します。

---

### 3. 月別支出グラフ + CSV / PDF 出力

**概要** — 金額降順 → カテゴリ ID 昇順でドーナツと一覧を描画。右上「出力」メニューから
UTF-8 BOM + CRLF の CSV 保存、または A4 縦の PDF を OS の印刷ダイアログに渡す。

**iOS 実装スタック**

```
UI/Graph/ExpenseGraphView.swift                View（Swift Charts SectorMark + 一覧）
  └─ UI/Graph/ExpenseGraphViewModel.swift       状態管理
      └─ Data/Ledger/LedgerRepository.swift     loadMonth(_:)
  （Domain/Graph/ExpenseGraphAggregator.breakdown で集計、
     Domain/Graph/ExpenseCsvFormatter.render で CSV 生成、
     Domain/Graph/ExpensePdfRenderer.render で PDF 生成）
.fileExporter(isPresented:document:contentType:.commaSeparatedText)  CSV 保存ダイアログ
UIPrintInteractionController.shared.present(animated:)              PDF 印刷ダイアログ
```

**Android 実装スタック**

```
ui/graph/ExpenseGraphScreen.kt                 Composable（Canvas.drawArc + LazyColumn）
  └─ ui/graph/ExpenseGraphViewModel.kt          StateFlow<ExpenseGraphUiState>
      └─ data/ledger/LedgerRepository.kt        observeMonth(period)
  （domain/graph/ExpenseBreakdown.kt の ExpenseGraphAggregator.breakdown で集計、
     domain/graph/ExpenseCsvFormatter.kt で CSV 生成、
     ui/graph/ExpensePdfRenderer.kt で PDF 生成）
rememberLauncherForActivityResult(CreateDocument("text/csv"))       CSV 保存ダイアログ
ui/graph/PdfPrintAdapter.kt → PrintManager.print(...)               PDF 印刷ダイアログ
```

**シーケンス — グラフ画面の構築と CSV 出力**

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Screen as ExpenseGraphView / Screen
    participant VM as ExpenseGraphViewModel
    participant Repo as LedgerRepository
    participant Agg as ExpenseGraphAggregator
    participant Fmt as ExpenseCsvFormatter
    participant OS as OS 保存ダイアログ

    User->>Screen: グラフタブを開く
    Screen->>VM: reload / 購読
    VM->>Repo: loadMonth / observeMonth
    Repo-->>VM: [LedgerEntry]
    VM->>Agg: breakdown(entries, period)
    Agg-->>VM: ExpenseBreakdown
    VM-->>Screen: UiState.Loaded(breakdown)
    Screen-->>User: ドーナツ + 一覧を描画

    User->>Screen: 「出力 → CSVで保存」をタップ
    Screen->>VM: csvData() / csvBytes()
    VM->>Fmt: render(entries, period)
    Fmt-->>VM: Data / ByteArray (UTF-8 BOM + CRLF)
    VM-->>Screen: バイト列
    Screen->>OS: fileExporter / CreateDocument
    OS-->>User: 保存先を選択
```

**観察できる状態変化** — テスト明細 6 件のうち 2027 年 4 月分で計算すると
食費 4,200 円（84.0 %）・交通費 800 円（16.0 %）となり、
CSV は 3 行 `expenses-2027-04.csv`、PDF は A4 縦 1 ページで同じ 3 件が印字されます。

---

### 4. ミニコラム一覧

**概要** — `kakeibo_backend`（JSON Server）から 5 記事を取得し、
HTTP が失敗した場合はアプリにバンドルした `mock-columns.json` へ無音で切り替えます。
`Loading` / `Loaded` / `Empty` / `Failed` の 4 状態を区別し、失敗時は「再試行」で復帰可能。

**iOS 実装スタック**

```
UI/Columns/ColumnsListView.swift               View（List + NavigationStack 詳細）
  └─ UI/Columns/ColumnsViewModel.swift          @Observable
      └─ Data/Columns/ColumnsRepository.swift                protocol + Environment キー
          ├─ Data/Columns/FallbackColumnsRepository.swift    Primary 失敗時に Fallback に切替
          ├─ Data/Columns/HttpColumnsRepository (Primary)
          │    └─ Data/Columns/ColumnsHttpDataSource.swift   URLSession（timeout 3秒）+ Decodable
          └─ Data/Columns/BundledColumnsRepository (Fallback)
               └─ Bundle.main の mock-columns.json を読み込む
  （Domain/Columns/SavingColumn.swift の ColumnsSorter.sortedForDisplay で並び替え、
     各 Repository 側で呼ぶ）
```

**Android 実装スタック**

```
ui/columns/ColumnsScreen.kt                    Composable（LazyColumn + AlertDialog 詳細）
  └─ ui/columns/ColumnsViewModel.kt             StateFlow<ColumnsUiState>
      └─ data/columns/ColumnsRepository.kt                  interface
          ├─ data/columns/FallbackColumnsRepository.kt      Primary 失敗時に Fallback に切替
          ├─ data/columns/RetrofitColumnsRepository (Primary)
          │    └─ data/columns/ColumnsHttpDataSource.kt     Retrofit + OkHttp（timeout 3秒）
          │    └─ data/columns/ColumnsApi.kt                Retrofit interface
          └─ data/columns/BundledColumnsRepository (Fallback)
               └─ data/columns/BundledColumnsDataSource.kt  assets/mock-columns.json を読み込む
  （domain/columns/SavingColumn.kt の ColumnsSorter.sortedForDisplay で並び替え）
```

**モックデータの単一ソース**

```mermaid
flowchart LR
    SRC["kakeibo_backend/src/columns.ts<br/>(5 件の記事データ)"]
    GEN["generate-db.ts (npm run build:db)"]
    DB["kakeibo_backend/db.json<br/>JSON Server 用"]
    MOCK["SourceCode/mock-columns.json<br/>配列形式（Git 管理）"]
    IOS["iOS: Bundle.main<br/>(XcodeGen で resources に追加)"]
    AND["Android: assets/mock-columns.json<br/>(Gradle Copy タスクで取り込み)"]

    SRC --> GEN
    GEN --> DB
    GEN --> MOCK
    MOCK --> IOS
    MOCK --> AND

    classDef src fill:#e8f0d8,stroke:#336633
    classDef gen fill:#fdf2e9,stroke:#b4651e
    classDef bundle fill:#dbe8cc,stroke:#55904d
    class SRC,MOCK src
    class GEN gen
    class DB,IOS,AND bundle
```

**UiState と Fallback 挙動**

```mermaid
stateDiagram-v2
    [*] --> Loading : 画面表示 / reload()
    Loading --> Loaded : Primary 成功 または Fallback 成功
    Loading --> Empty  : fetchColumns が空配列
    Loading --> Failed : Primary 失敗 かつ Fallback も失敗
    Failed  --> Loading : ユーザーが「再試行」をタップ
    Loaded  --> Loading : Pull-to-refresh / 画面再表示
    Empty   --> Loading : ユーザーが「再読み込み」をタップ
```

**観察できる状態変化** — 一覧の並びは公開日降順 → ID 昇順、期待順は
`["C001", "C002", "C003", "C004", "C005"]`。Simulator / Emulator で backend を
起動した状態なら HTTP が成功して Primary の結果を、backend 未起動の実機なら
HTTP が 3 秒で打ち切られ Fallback の `mock-columns.json` を返します。利用者には
どちらでも 5 記事が表示され、`Failed` に遷移するのは両方失敗した場合だけです。

**開発ビルドのみの平文 HTTP 許可**

| OS | ファイル | 許可する相手 |
| --- | --- | --- |
| iOS | `Sources/Info.plist` の `NSAppTransportSecurity` | `127.0.0.1` / `localhost` |
| Android | `app/src/debug/res/xml/network_security_config.xml` | `10.0.2.2` / `127.0.0.1` / `localhost` |

---

### 5. 覗き見防止パスコード

**概要** — 初期値は無効。TOP 歯車から 6 桁を 2 回入力して有効化。
有効時は起動時とバックグラウンド復帰時に全画面ロック、アプリ切替画面にも中身を映さない。
平文 PIN は保存せず、SHA-256 + 16 B ソルトのハッシュを Keychain / AndroidKeyStore 下で保管。

**iOS 実装スタック**

```
UI/Passcode/PasscodeSettingsSheet.swift       設定シート（有効化・変更・無効化）
UI/Passcode/PasscodeLockView.swift            全画面ロック（SecureField 6 桁）
UI/Passcode/PasscodeGate.swift                @Observable ロック状態機械
  └─ Data/Passcode/KeychainPasscodeStore.swift   PasscodeStore protocol 実装
      └─ Data/Passcode/KeychainPasscodeDataSource.swift   SecItem の生 I/O
  （Domain/Passcode/PasscodeHasher.swift が SHA-256(salt||PIN) を hex 化）
App/MinimumKakeiboApp.swift
  - ScenePhase .background → PasscodeGate.lockIfEnabled()
  - ScenePhase .inactive → PrivacyCurtain を全面オーバーレイ
```

**Android 実装スタック**

```
ui/passcode/PasscodeSettingsScreen.kt         設定ダイアログ
ui/passcode/PasscodeLockScreen.kt             全画面ロック（OutlinedTextField + PasswordVisualTransformation）
ui/passcode/PasscodeGate.kt                   StateFlow<State> のロック状態機械
  └─ data/passcode/KeystorePasscodeStore.kt     PasscodeStore interface 実装
      └─ data/passcode/KeystorePasscodeDataSource.kt   AES/GCM 鍵 + filesDir/passcode.bin
  （domain/passcode/PasscodeHasher.kt が SHA-256(salt||PIN) を hex 化）
MainActivity.kt
  - ProcessLifecycleOwner.ON_START → PasscodeGate.lockIfEnabled()
  - PasscodeStore.isEnabled() に応じて FLAG_SECURE を付け外し
```

**保護モデルと保存経路**

```mermaid
flowchart LR
    PIN["入力 PIN<br/>(メモリ上のみ)"]
    H["PasscodeHasher<br/>SHA-256(salt + PIN)"]
    V["PasscodeVerifier<br/>{salt: hex, hash: hex}"]
    IOS["Keychain<br/>kSecClassGenericPassword<br/>AccessibleAfterFirstUnlockThisDeviceOnly"]
    AND["AndroidKeyStore 管理の<br/>AES/GCM-256 鍵"]
    FILE["filesDir/passcode.bin<br/>(IV 12B + 暗号文 + 認証タグ)"]

    PIN --> H --> V
    V -->|iOS| IOS
    V -->|Android| AND
    AND -->|暗号化| FILE

    classDef sensitive fill:#ffe5e5,stroke:#b4651e
    classDef store fill:#e8f0d8,stroke:#336633
    class PIN sensitive
    class IOS,AND,FILE store
```

**観察できる状態変化** — 有効化後は次回起動とバックグラウンド復帰時に全画面カバー。
6 桁一致で解除、誤入力はロック維持 + エラー文言、`isEnabled()` 遷移に応じて
Android は `FLAG_SECURE` を同期、iOS は App スイッチャーに `PrivacyCurtain` を被せます。

---

### 6. 支出フォームの簡易レシート読み取り（日本語 OCR）

**概要** — 支出モードの入力フォームから撮影済みレシートを 1 枚選び、端末内で OCR → 候補
（日付・税込合計・店名）を表示。個別に「適用」「メモに」で反映。保存を押すまで明細は作らない。

**iOS 実装スタック**

```
UI/Ledger/LedgerEntryFormView.swift           PhotosPicker を表示
  └─ Data/Receipt/ReceiptRepository.swift     protocol / DefaultReceiptRepository
      └─ Data/Receipt/VisionTextRecognizer.swift   Vision VNRecognizeTextRequest(ja-JP, .accurate)
  （Domain/Receipt/ReceiptCandidate.swift の ReceiptCandidateExtractor.extract で
     文字行 → 候補）
```

**Android 実装スタック**

```
ui/ledger/MonthlyLedgerScreen.kt              ActivityResultContracts.PickVisualMedia（launcher は親画面で remember）
ui/calendar/CalendarScreen.kt                 ActivityResultContracts.PickVisualMedia（同上）
  └─ ui/ledger/LedgerEntryFormDialog.kt       親から渡された Uri を受け取り、LaunchedEffect で OCR を駆動
      └─ data/receipt/ReceiptRepository.kt    interface / DefaultReceiptRepository
          └─ data/receipt/ReceiptOcr.kt       ReceiptTextRecognizer interface /
                                               MlKitTextRecognizer（JapaneseTextRecognizerOptions, withContext(Dispatchers.IO)）
  （domain/receipt/ReceiptCandidate.kt の ReceiptCandidateExtractor.extract で
     文字行 → 候補）
```

> **launcher を Dialog の内側に置かない理由** — Compose の `AlertDialog` は別 Window で描画されるため、その内側で `rememberLauncherForActivityResult` を呼ぶと PhotoPicker の callback が発火しない既知の挙動がある。`MonthlyLedgerScreen` / `CalendarScreen` 側で `rememberLauncherForActivityResult` して選ばれた `Uri` を state 経由で Dialog へ渡す構成にしている。

**責務分離** — 画像入力から候補カードまでを以下 3 段に分け、OS 固有部分と純粋ロジックを分離します。

```mermaid
flowchart LR
    U["ユーザー"]
    P["Photo Picker<br/>PhotosPicker / PickVisualMedia"]
    R["TextRecognizer（DataSource）<br/>VisionTextRecognizer /<br/>MlKitTextRecognizer"]
    E["ReceiptCandidateExtractor<br/>（共通ドメイン・純粋関数）"]
    Repo["DefaultReceiptRepository<br/>（DataSource と Extractor を合成）"]
    C["ReceiptCandidate<br/>（shopName? / date? / amount?）"]
    Card["候補カード<br/>（適用 / メモに）"]

    U --> P --> Repo
    Repo --> R --> Repo
    Repo --> E --> Repo
    Repo --> C --> Card --> U

    classDef os fill:#fdf2e9,stroke:#b4651e
    classDef dom fill:#dbe8cc,stroke:#55904d
    classDef ui fill:#e8f0d8,stroke:#336633
    class P,R os
    class E dom
    class Card ui
```

**観察できる状態変化** — 認識行に `みどり商店 / 2027年4月3日 / 小計 1,091円 / 税込合計 1,200円 / お預り 2,000円 / お釣り 800円` を与えた場合、候補は **店名=みどり商店 / 日付=2027-04-03 / 合計=1,200円**（「小計」「お預り」「お釣り」は除外）。画像は端末外に出ません。

---

### 7. よくある疑問

**Q. View の再評価や再コンポーズが起きても、同じ明細が二重に保存されないのはなぜか？**

保存を発火するのは「保存」ボタンの `onTap` / `onClick` だけです。具体的には:

- iOS `UI/Ledger/LedgerEntryFormView.swift` の `Button("保存", action: handleSave)`
- Android `ui/ledger/LedgerEntryFormDialog.kt` の `confirmButton = { TextButton(onClick = { … }) }`

View の再描画はただの再評価であり副作用を持ちません。
ViewModel が `save` を 1 回呼ぶと Repository → DataSource への書き込みが 1 回走り、そのあと次の仕組みで購読側が反応します:

- **Android**: Room DAO が返す `Flow<List<LedgerEntryEntity>>` が差分を自動 emit → `MonthlyLedger` / `Calendar` / `ExpenseGraph` 各 ViewModel の `StateFlow<UiState>` が更新 → Compose が再コンポーズ。
- **iOS**: `SwiftDataLedgerRepository.upsert` / `delete` が `NotificationCenter.default.post(name: .ledgerDidChange)` を発行 → 各タブ View の `.onReceive(…)` が `viewModel.reload()` を呼び、`loadMonth` → 集計 → UiState 更新。

どちらも **発火元は 1 回の save**で、再描画は購読の結果です。View 側のボタン タップから発火する以外に書き込みが起きないので多重保存にはなりません。

## 進行中のマイルストーン

- [x] M1: 基盤（3プロジェクト雛形 + 共通テストデータ）+ 収入・支出 TOP 画面
- [x] M2: 月別家計簿カレンダー
- [x] M3: 月別支出グラフ + CSV/PDF 出力
- [x] M4: ミニコラム一覧
- [x] M5: 覗き見防止パスコード
- [x] M6: レシート読み取り（日本語 OCR）

各マイルストーン内では「iOS で機能を通す」→「Android で同じ機能を通す」→「共通テストデータで照合」の順にコミットを並べ、
履歴を読むだけで学習順を追えるようにしています。

## CI（GitHub Actions）

`.github/workflows/ci.yml` で 3 プロジェクトを並列に検証します。`main` へのプルリクエストと `main` / `feat/**` へのプッシュで走ります。

| ジョブ | ランナー | 内容 |
| --- | --- | --- |
| `backend` | `ubuntu-latest` | Node.js 22 で `npm ci` → `npm run typecheck` → `npm run build:db` → 生成 `db.json` の記事数が 5 件かを確認 |
| `android` | `ubuntu-latest` | JDK 17 (Temurin) + `android-actions/setup-android` で SDK 36 を導入、Gradle キャッシュ付きで `./gradlew testDebugUnitTest assembleDebug` |
| `ios`     | `macos-latest` | `maxim-lobanov/setup-xcode@v1` で `latest-stable` Xcode を選択、`brew install xcodegen` → `xcodegen generate` → `xcrun simctl` で利用可能な iPhone Simulator の UDID を1つ選び `xcodebuild test` |

- 連続プッシュ時は `concurrency` で古い実行を自動キャンセル。
- テスト失敗時は Android `app/build/reports/tests/`、iOS `build/Logs/Test/` を artifact としてアップロードし、原因調査に使える。
- バッジはこの README 冒頭に貼ってある（`feat/bootstrap-top` ブランチの状態）。

## ライセンス

書籍サンプル用。本文中での引用・改変を想定しています（詳細 LICENSE は別途追加）。
