# ミニマム家計簿 — サンプルコード

[![CI](https://github.com/fumiyasac/AndroidCatchUpBookSample/actions/workflows/ci.yml/badge.svg?branch=feat/bootstrap-top)](https://github.com/fumiyasac/AndroidCatchUpBookSample/actions/workflows/ci.yml)

『iOSアプリと比較して学ぶAndroidアプリキャッチアップBook』（2027年4月・技術書典22頒布予定）に掲載する、実際に動く家計簿サンプルのソースコード一式です。

読者が **SwiftUI でひとつの操作を通す → Jetpack Compose で同じ操作を通す → 同じ入力で同じ結果になることを照合する**、という順で学習できるように構成しています。

## リポジトリ構成

```text
SourceCode/
  kakeibo_ios/              Swift + SwiftUI + SwiftData
  kakeibo_android/          Kotlin + Jetpack Compose + Room
  kakeibo_backend/          TypeScript + JSON Server （ミニコラムAPI）
  ledger-test-cases.json    両OSのテストが読む共通の入力と期待値
Memo/                       開発プロンプト・設計メモ（公開しない／.gitignore 対象）
Book/                       書籍原稿・図解（公開しない／.gitignore 対象）
```

## 動作確認済みのツール・SDK（2026-12 時点）

| ツール | バージョン |
| --- | --- |
| macOS | 15 / Darwin 27.2 |
| Xcode | 27.2 (27B52) |
| Swift | 6.4.2 |
| iOS Deployment Target | 17.0 |
| Android Studio | Narwhal 以降 |
| Android SDK | compileSdk 35 / minSdk 26 |
| Kotlin | 2.0.x |
| AGP | 8.x |
| JDK | 17 (Temurin) |
| Node.js | 22.x |
| npm | 10.x |
| XcodeGen | 2.49.1 |

## 初回セットアップ

```bash
# 1. クローン
git clone https://github.com/fumiyasac/AndroidCatchUpBookSample.git
cd AndroidCatchUpBookSample

# 2. ミニコラム API（別ターミナルで起動したまま）
cd SourceCode/kakeibo_backend
npm ci
npm run dev   # http://127.0.0.1:3000/columns などで応答

# 3. iOS（別ターミナル）
cd SourceCode/kakeibo_ios
xcodegen generate              # project.yml から MinimumKakeibo.xcodeproj を生成
open MinimumKakeibo.xcodeproj  # Xcode で Simulator 向けに実行

# 4. Android（別ターミナル）
cd SourceCode/kakeibo_android
./gradlew assembleDebug        # Gradle Wrapper 同梱
# もしくは Android Studio で開いて Emulator で実行
```

### API のベースURL

| 実行環境 | URL |
| --- | --- |
| iOS Simulator | `http://127.0.0.1:3000` |
| Android Emulator（標準 AVD） | `http://10.0.2.2:3000` |
| 実機（iOS/Android）→ 開発機 | `http://<開発機のLAN IP>:3000` |

JSON Server は既定でローカルループバックのみ待受します。実機から接続する場合は `npm run dev -- --host 0.0.0.0` を使い、開発ビルドの接続先ホストに限定してローカルHTTP許可を設定します。

## 進行中のマイルストーン

このリポジトリは書籍サンプルとして **機能単位に小さくコミット** していきます。

- [x] M1: 基盤（3プロジェクト雛形 + 共通テストデータ）+ 収入・支出 TOP 画面
- [x] M2: 月別家計簿カレンダー
- [x] M3: 月別支出グラフ + CSV/PDF 出力
- [x] M4: ミニコラム一覧
- [x] M5: 覗き見防止パスコード
- [x] M6: レシート読み取り（日本語 OCR）

各マイルストーン内では「iOS で機能を通す」→「Android で同じ機能を通す」→「共通テストデータで照合」の順にコミットを並べ、履歴を読むだけで学習順を追えるようにしています。

## 機能と実ファイルの対応表

本表は機能が増えるたびに更新します（M1 時点）。

| 操作 | iOS の実ファイル・型 | Android の実ファイル・型 | 観察できる状態変化 |
| --- | --- | --- | --- |
| 選択月の TOP を表示 | `MonthlyLedgerView` → `MonthlyLedgerViewModel` → `LedgerRepository` → SwiftData `LedgerEntryModel` | `MonthlyLedgerScreen` → `MonthlyLedgerViewModel.uiState: StateFlow` → `LedgerRepository` → Room `LedgerEntryEntity` | 当月の収入合計・支出合計・差額と明細一覧が描画される |
| 明細を追加して保存 | `LedgerEntryFormView.save()` → `LedgerRepository.upsert(_:)` → `modelContext.insert` → `@Query` 購読で ViewModel が再評価 | `LedgerEntryFormScreen` → `LedgerEntryFormViewModel.save()` → `LedgerRepository.upsert()` → Room Flow 更新 → `StateFlow` へ反映 | TOP の合計と明細一覧が更新される |
| カレンダーを開く | `CalendarView` → `CalendarViewModel` → `LedgerRepository.loadMonth(_:)` → `CalendarAggregator.byDay(entries:for:)` | `CalendarScreen` → `CalendarViewModel.uiState: StateFlow` → `LedgerRepository.observeMonth()` → `CalendarAggregator.byDay(entries,period)` | 月内で明細のある日だけが日付昇順で並び、各マスに収入 `+` と支出 `−` の合計が出る |
| 4月3日のマスをタップ→「追加」 | `CalendarView` が `selectedDate = YearMonthDay(2027,4,3)` → `DayLedgerSheet.onAdd` → `LedgerEntryFormView(initialDate: selectedDate, editing: nil)` | `CalendarScreen` が `selectedDate` を更新 → `DayLedgerSheet(onAdd)` → `LedgerEntryFormDialog(initialDate = selectedDate, editing = null)` | フォームの取引日が 2027-04-03 で埋まる。保存すると TOP とグラフにも反映 |
| 月別支出グラフを開く | `ExpenseGraphView` → `ExpenseGraphViewModel` → `LedgerRepository.loadMonth(_:)` → `ExpenseGraphAggregator.breakdown(entries:for:)` → `Chart(SectorMark)` + 一覧 | `ExpenseGraphScreen` → `ExpenseGraphViewModel.uiState: StateFlow` → `LedgerRepository.observeMonth()` → `ExpenseGraphAggregator.breakdown(entries, period)` → `Canvas(drawArc)` + 一覧 | カテゴリ別の金額降順でドーナツと一覧が並び、構成比は小数第1位四捨五入 |
| CSVで保存 / PDFを印刷 | `ExpenseCsvFormatter.render(entries:for:)` → `fileExporter(.commaSeparatedText)` / `ExpensePdfRenderer.render(...)` → `UIPrintInteractionController.shared.present` | `ExpenseCsvFormatter.render(entries, period)` → `ActivityResultContracts.CreateDocument("text/csv")` + `ContentResolver` / `ExpensePdfRenderer.render(snapshot)` → `PdfPrintAdapter` → `PrintManager.print` | 両OSとも UTF-8 BOM + CRLF、`expenses-2027-04.csv`。PDF は A4縦で同じ3件を同じ順序で印字 |
| ミニコラム一覧を開く | `ColumnsListView` → `ColumnsViewModel` → `HttpColumnsRepository` (URLSession + Decodable) → `ColumnsSorter.sortedForDisplay` | `ColumnsScreen` → `ColumnsViewModel.uiState: StateFlow` → `RetrofitColumnsRepository` (Retrofit + kotlinx.serialization) → `ColumnsSorter.sortedForDisplay` | ローディング/0件/失敗/成功を区別し、失敗は『再試行』ボタンから再取得。並びは公開日降順→ID昇順 |
| パスコード有効化（6桁×2） | TOP 歯車 → `PasscodeSettingsSheet` → `PasscodeStore.enable(pin:)` → `KeychainPasscodeStore` (kSecClassGenericPassword, AccessibleAfterFirstUnlockThisDeviceOnly) に salt+hash 保存 | TOP 歯車 → `PasscodeSettingsDialog` → `PasscodeStore.enable(pin)` → `KeystorePasscodeStore` (AES/GCM 鍵 in AndroidKeyStore) で暗号化し `filesDir/passcode.bin` に保存 | 平文PINは一度も保存・ログされず、検証値はソルト付き SHA-256 ハッシュ。両OS同じ `PasscodeHasher` を使う |
| 起動 or バックグラウンドから復帰 | SwiftUI `scenePhase == .background` で `PasscodeGate.lockIfEnabled()`、`.inactive` で PrivacyCurtain を重ねて App スイッチャーに中身を映さない | `ProcessLifecycleOwner` の `ON_START` で `PasscodeGate.lockIfEnabled()`、`FLAG_SECURE` で Recents プレビューを隠す | ロック中は家計簿 UI を完全に覆い、6桁一致で解除。誤入力はロック維持 + エラー文言 |
| 支出フォームでレシートを読む | `LedgerEntryFormView` の『レシート画像を選ぶ』→ `PhotosPicker` → `VisionReceiptOcr.recognizeLines(in:)` → `ReceiptCandidateExtractor.extract(from:)` → 候補カード | `LedgerEntryFormDialog` の『レシート画像を選ぶ』→ `ActivityResultContracts.PickVisualMedia` → `MlKitReceiptOcr.recognizeLines(context, uri)`（on-device JA モデル）→ `ReceiptCandidateExtractor.extract(lines)` | 日付・税込合計・店名の候補が1行ごとに出て、個別に『適用』/『メモに』で反映。本人が『保存』を押すまで明細は作らず、キャンセルや失敗では入力中の値を保つ。画像は端末外へ出ない |

> **よくある疑問 — View の再評価や再コンポーズが起きても、同じ明細が二重に保存されないのはなぜか？**
> 保存を発火するのは「保存」ボタンの `onTap` / `onClick` だけです（例：iOS `LedgerEntryFormView` の Save ボタン、Android `LedgerEntryFormScreen` の Button）。View の再描画はただの再評価であり副作用を持ちません。合計や一覧の変化は、SwiftData の `@Query` と Room の `Flow` が **DB の変更を購読** した結果の読み出しで、保存の多重発火ではありません。

## CI（GitHub Actions）

`.github/workflows/ci.yml` で 3 プロジェクトを並列に検証します。`main` へのプルリクエストと `main` / `feat/**` へのプッシュで走ります。

| ジョブ | ランナー | 内容 |
| --- | --- | --- |
| `backend` | `ubuntu-latest` | Node.js 22 で `npm ci` → `npm run typecheck` → `npm run build:db` → 生成 `db.json` の記事数が 5 件かを確認 |
| `android` | `ubuntu-latest` | JDK 17 (Temurin) + `android-actions/setup-android` で SDK 35 を導入、Gradle キャッシュ付きで `./gradlew testDebugUnitTest assembleDebug` |
| `ios`     | `macos-14`     | `maxim-lobanov/setup-xcode@v1` で Xcode 15.4 を選択、`brew install xcodegen` → `xcodegen generate` → `xcrun simctl` で使える iPhone Simulator の UDID を1つ選び `xcodebuild test` |

- 連続プッシュ時は `concurrency` で古い実行を自動キャンセル。
- テスト失敗時は Android `app/build/reports/tests/`、iOS `build/Logs/Test/` を artifact としてアップロードし、原因調査に使える。
- バッジはこの README 冒頭に貼ってある（`feat/bootstrap-top` ブランチの状態）。

## ライセンス

書籍サンプル用。本文中での引用・改変を想定しています（詳細 LICENSE は別途追加）。
