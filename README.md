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

### 覗き見防止パスコード
TOP の歯車から有効化。有効時は起動時とバックグラウンド復帰時に全画面ロック。**平文 PIN は保存せず、SHA-256 + 16B ソルトのハッシュ**を iOS Keychain / AndroidKeyStore 下で管理します。アプリ切替画面にも家計簿の中身を映しません。
| iOS | Android |
| --- | --- |
| ![iOS lock](docs/screenshots/passcode_lock_ios.png) | ![Android lock](docs/screenshots/passcode_lock_android.png) |

### レシート読み取り（日本語 OCR）
支出フォームから撮影済みのレシート画像を 1 枚選び、端末内で OCR → 日付・税込合計・店名の候補を提示。「適用」「メモに」で個別反映でき、保存を押すまで明細は作られません。画像はサーバーに送信しません。
| iOS | Android |
| --- | --- |
| ![iOS receipt](docs/screenshots/receipt_ios.png) | ![Android receipt](docs/screenshots/receipt_android.png) |

## リポジトリ構成とモジュール分割

```
.github/workflows/ci.yml          backend/android/ios の3ジョブ並行 CI
.gitignore                        Memo/ と Book/ を公開対象外にする
README.md                         （このファイル）機能解説と索引
architecture_guidance.md          4層＋feature分割の約束
detail_of_functions.md            機能別の仕様とテスト期待値
difference_of_ios_and_android.md  同じ仕様への iOS/Android 実装差
docs/
  screenshots/                    README から参照する画面キャプチャ

SourceCode/
  ledger-test-cases.json          両OSから参照する「唯一の正解表」

  kakeibo_ios/                    Swift + SwiftUI + SwiftData
    project.yml                   XcodeGen 入力（pbxproj は .gitignore 対象）
    Sources/
      App/                        @main / ModelContainer / ScenePhase 監視
      Shared/                     OliveGreen（共通パレット）
      Domain/{Ledger,Graph,Columns,Passcode,Receipt}/
      Data/{Ledger,Columns,Passcode,Receipt}/
      UI/{Root,Ledger,Calendar,Graph,Columns,Passcode}/
    Tests/                        XCTest（共通JSONで検証）

  kakeibo_android/                Kotlin + Jetpack Compose + Room
    gradle/libs.versions.toml     依存バージョン集中管理
    app/src/main/java/com/fumiyasac/minimumkakeibo/
      MinimumKakeiboApplication.kt
      MainActivity.kt
      shared/{di,util}/           AppContainer / formatYen
      data/{ledger,columns,passcode,receipt}/
      domain/{ledger,graph,columns,passcode,receipt}/
      ui/{theme,root,ledger,calendar,graph,columns,passcode}/
    app/src/debug/                network_security_config.xml（開発用HTTP許可）
    app/src/test/java/…           JUnit + Turbine + kotlinx.coroutines.test

  kakeibo_backend/                TypeScript + JSON Server（ミニコラム配信）
    src/{types,columns,generate-db}.ts
    package.json                  npm run typecheck / dev / build:db

Memo/                             開発プロンプト・設計メモ（.gitignore）
Book/                             書籍原稿・図解（.gitignore）
```

feature 単位のサブパッケージで分割されていて、**feature 間の依存は原則禁止**です。
feature を跨ぐ共通ロジック（`YearMonthDay` / `formatYen` / `OliveGreen` など）は `shared/` や
`domain.ledger` のような共通 feature に置きます。

アーキテクチャは **4 層 MVVM（View / ViewModel / Repository / DataSource）＋共通ドメイン** です。
`data/<feature>/` 配下には各 feature の `*DataSource` と `*Repository` が同居し、
ViewModel は Repository の interface / protocol にのみ依存します。詳細は [`architecture_guidance.md`](architecture_guidance.md) を参照してください。

## 動作確認済みのツール・SDK

| ツール | バージョン |
| --- | --- |
| macOS | 15 / Darwin 27.2 |
| Xcode | 27.2（CI は `latest-stable` = 26.x） |
| Swift | 6.4.2 |
| iOS Deployment Target | 17.0（ローカル検証は iPhone 17 Pro / iOS 26.x Simulator） |
| XcodeGen | 2.49.1 |
| Android Studio | Narwhal 以降 |
| Android SDK | compileSdk 35 / minSdk 26 |
| Kotlin | 2.0.x |
| AGP | 8.5.2 |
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

| 操作 | iOS の実ファイル・型 | Android の実ファイル・型 | 観察できる状態変化 |
| --- | --- | --- | --- |
| 選択月の TOP を表示 | `UI/Ledger/MonthlyLedgerView` → `MonthlyLedgerViewModel` → `Data/Ledger/LedgerRepository` → SwiftData `LedgerEntryModel` | `ui/ledger/MonthlyLedgerScreen` → `ui/ledger/MonthlyLedgerViewModel.uiState: StateFlow` → `data/ledger/LedgerRepository` → Room `LedgerEntryEntity` | 当月の収入合計・支出合計・差額と明細一覧が描画される |
| 明細を追加して保存 | `LedgerEntryFormView.save()` → `LedgerRepository.upsert(_:)` → `modelContext.insert` → `@Query` 購読で ViewModel が再評価 | `LedgerEntryFormDialog` の確定 → `MonthlyLedgerViewModel.save()` → `LedgerRepository.upsert()` → Room Flow 更新 → `StateFlow` へ反映 | TOP の合計と明細一覧、カレンダー、グラフが更新される |
| カレンダーを開く | `UI/Calendar/CalendarView` → `CalendarViewModel` → `LedgerRepository.loadMonth(_:)` → `CalendarAggregator.byDay(entries:for:)` | `ui/calendar/CalendarScreen` → `CalendarViewModel.uiState: StateFlow` → `LedgerRepository.observeMonth()` → `CalendarAggregator.byDay(entries, period)` | 月内で明細のある日だけが日付昇順で並び、各マスに収入 `+` と支出 `−` の合計が出る |
| 4月3日のマスをタップ→「追加」 | `CalendarView` が `selectedDate = YearMonthDay(2027,4,3)` → `DayLedgerSheet.onAdd` → `LedgerEntryFormView(initialDate: selectedDate, editing: nil)` | `CalendarScreen` が `selectedDate` を更新 → `DayLedgerSheet(onAdd)` → `LedgerEntryFormDialog(initialDate = selectedDate, editing = null)` | フォームの取引日が 2027-04-03 で埋まる。保存すると TOP とグラフにも反映 |
| 月別支出グラフを開く | `UI/Graph/ExpenseGraphView` → `ExpenseGraphViewModel` → `LedgerRepository.loadMonth(_:)` → `ExpenseGraphAggregator.breakdown(entries:for:)` → `Chart(SectorMark)` + 一覧 | `ui/graph/ExpenseGraphScreen` → `ExpenseGraphViewModel.uiState: StateFlow` → `LedgerRepository.observeMonth()` → `ExpenseGraphAggregator.breakdown(entries, period)` → `Canvas(drawArc)` + 一覧 | カテゴリ別の金額降順でドーナツと一覧が並び、構成比は小数第1位四捨五入 |
| CSVで保存 / PDFを印刷 | `ExpenseCsvFormatter.render(entries:for:)` → `fileExporter(.commaSeparatedText)` / `ExpensePdfRenderer.render(...)` → `UIPrintInteractionController.shared.present` | `ExpenseCsvFormatter.render(entries, period)` → `ActivityResultContracts.CreateDocument("text/csv")` + `ContentResolver` / `ExpensePdfRenderer.render(snapshot)` → `PdfPrintAdapter` → `PrintManager.print` | 両OSとも UTF-8 BOM + CRLF、`expenses-2027-04.csv`。PDF は A4縦で同じ3件を同じ順序で印字 |
| ミニコラム一覧を開く | `UI/Columns/ColumnsListView` → `ColumnsViewModel` → `Data/Columns/HttpColumnsRepository` (URLSession + Decodable) → `ColumnsSorter.sortedForDisplay` | `ui/columns/ColumnsScreen` → `ColumnsViewModel.uiState: StateFlow` → `data/columns/RetrofitColumnsRepository` (Retrofit + kotlinx.serialization) → `ColumnsSorter.sortedForDisplay` | Loading/Empty/Failed/Loaded を区別し、失敗は『再試行』ボタンから再取得。並びは公開日降順→ID昇順 |
| パスコード有効化（6桁×2） | TOP 歯車 → `PasscodeSettingsSheet` → `PasscodeStore.enable(pin:)` → `KeychainPasscodeStore` (`kSecClassGenericPassword`, `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`) に `{salt, hash}` 保存 | TOP 歯車 → `PasscodeSettingsDialog` → `PasscodeStore.enable(pin)` → `KeystorePasscodeStore` (AES/GCM 鍵 in AndroidKeyStore) で暗号化し `filesDir/passcode.bin` に保存 | 平文PINは一度も保存・ログされず、検証値はソルト付き SHA-256 ハッシュ。両OS同じ `PasscodeHasher` を使う |
| 起動 or バックグラウンドから復帰 | SwiftUI `scenePhase == .background` で `PasscodeGate.lockIfEnabled()`、`.inactive` で `PrivacyCurtain` を重ねて App スイッチャーに中身を映さない | `ProcessLifecycleOwner` の `ON_START` で `PasscodeGate.lockIfEnabled()`、`FLAG_SECURE` で Recents プレビューを隠す | ロック中は家計簿 UI を完全に覆い、6桁一致で解除。誤入力はロック維持 + エラー文言 |
| 支出フォームでレシートを読む | `LedgerEntryFormView` の『レシート画像を選ぶ』→ `PhotosPicker` → `VisionReceiptOcr.recognizeLines(in:)` → `ReceiptCandidateExtractor.extract(from:)` → 候補カード | `LedgerEntryFormDialog` の『レシート画像を選ぶ』→ `ActivityResultContracts.PickVisualMedia` → `MlKitReceiptOcr.recognizeLines(context, uri)`（on-device JA モデル）→ `ReceiptCandidateExtractor.extract(lines)` | 日付・税込合計・店名の候補が1行ごとに出て、個別に『適用』/『メモに』で反映。本人が『保存』を押すまで明細は作らず、キャンセルや失敗では入力中の値を保つ。画像は端末外へ出ない |

### よくある疑問 — View の再評価や再コンポーズが起きても、同じ明細が二重に保存されないのはなぜか？

保存を発火するのは「保存」ボタンの `onTap` / `onClick` だけです
（iOS `LedgerEntryFormView` の `Button("保存", action: handleSave)`、Android `LedgerEntryFormDialog` の `confirmButton`）。
View の再描画はただの再評価であり副作用を持ちません。
合計や一覧の変化は、SwiftData の `@Query` と Room の `Flow` が **DB の変更を購読**した結果の読み出しで、保存の多重発火ではありません。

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
| `android` | `ubuntu-latest` | JDK 17 (Temurin) + `android-actions/setup-android` で SDK 35 を導入、Gradle キャッシュ付きで `./gradlew testDebugUnitTest assembleDebug` |
| `ios`     | `macos-latest` | `maxim-lobanov/setup-xcode@v1` で `latest-stable` Xcode を選択、`brew install xcodegen` → `xcodegen generate` → `xcrun simctl` で利用可能な iPhone Simulator の UDID を1つ選び `xcodebuild test` |

- 連続プッシュ時は `concurrency` で古い実行を自動キャンセル。
- テスト失敗時は Android `app/build/reports/tests/`、iOS `build/Logs/Test/` を artifact としてアップロードし、原因調査に使える。
- バッジはこの README 冒頭に貼ってある（`feat/bootstrap-top` ブランチの状態）。

## ライセンス

書籍サンプル用。本文中での引用・改変を想定しています（詳細 LICENSE は別途追加）。
