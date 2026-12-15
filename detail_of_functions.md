# 機能詳細（detail_of_functions.md）

ミニマム家計簿サンプルが備える 6 つの機能の、画面・データの流れ・入力制約・テスト期待値を機能別に整理します。
全ての機能は [`architecture_guidance.md`](architecture_guidance.md) の 4 層構成に沿って実装されています。

## 全体像

| タブ | 画面 | 画面状態 | 使うドメイン | 使うデータソース |
| --- | --- | --- | --- | --- |
| TOP | 収入＆支出 TOP | `MonthlyLedgerUiState` | `LedgerAggregator` / `LedgerAmountValidator` / `LedgerCategories` | SwiftData `LedgerEntryModel` / Room `LedgerEntryEntity` |
| カレンダー | 月別家計簿カレンダー | `CalendarUiState` | `CalendarAggregator`（+ `gridCells` / `CalendarGrid.cells`） | 同上 |
| グラフ | 月別支出グラフ + 出力 | `ExpenseGraphUiState` | `ExpenseGraphAggregator` / `ExpenseCsvFormatter` / `ExpensePdfRenderer` | 同上 |
| コラム | ミニコラム一覧 | `ColumnsUiState` | `ColumnsSorter` | `HttpColumnsRepository` / `RetrofitColumnsRepository` |
| 全画面 | 覗き見防止パスコード | `PasscodeGate.State` | `PasscodeHasher` / `PasscodeInputValidator` | iOS Keychain / AndroidKeyStore + `filesDir/passcode.bin` |
| 支出フォーム内 | レシート読み取り | — | `ReceiptCandidateExtractor` | Vision / ML Kit 日本語モデル |

TOP・カレンダー・グラフは**選択年月（`MonthPeriod`）を共有**します。
iOS は `RootTabView` の `@State var selectedPeriod` を各 View に `@Binding` で渡し、
Android は `RootScaffold` の `period` 変数を各 Screen に `onPeriodChange` コールバックで渡します。

---

## 1. 収入＆支出 TOP（M1）

### 画面要素
- 対象月切替（前月・翌月、年またぎ可）
- 「今月の収支」カード：収入合計 / 支出合計 / 差額
- 明細一覧：日付昇順 → 明細ID昇順
- 右上 `＋` ボタン：追加モードで入力フォームを開く
- 既存明細の行タップ：編集モード
- 削除は確認ダイアログ経由

### データの流れ
```
操作 → MonthlyLedgerView(iOS) / MonthlyLedgerScreen(Android)
     → MonthlyLedgerViewModel
         ├─ 保存: LedgerRepository.upsert(_:)
         ├─ 削除: LedgerRepository.delete(id:)
         └─ 購読: Repository の observeMonth / loadMonth → LedgerAggregator.summarize
                    → MonthlyLedgerUiState.Loaded(summary)
```

### 入力制約
- 金額：半角数字のみ。`1 <= amount <= 9,999,999,999`。全角数字・負数・小数・空欄は拒否。
- 日付：YYYY-MM-DD 形式、グレゴリオ暦の年月日。時刻は持たない。
- カテゴリ：区分（収入/支出）に対応する一覧から選択必須。

### 期待値（`ledger-test-cases.json`）
- `aprilMonthlySummary`：2027年4月 → 収入200,000 / 支出5,000 / 差額195,000 / 明細4件 `[E02, E03, E04, E05]`
- `aprilDay3`：2027-04-03 の支出2,000円 2件 `[E03, E04]`
- `monthBoundary`：当月1日以上・翌月1日未満。E01（3/31）と E06（5/1）は除外
- `editTransportTo600`：E04 を 800→600 編集後、月合計 4,800 / 差額 195,200
- `deleteTransport`：編集後に E04 を削除すると月合計 4,200
- `amountValidation`：invalid=`["", "0", "-100", "1.5", "１２００", "abc", "10000000000"]`

---

## 2. 月別家計簿カレンダー（M2）

### 画面要素
- 日曜始まり 42 マス（6 週 × 7 日）。選択月以外の日は薄く表示
- 各マスに日付と、その日の収入 `+◯円` ・支出 `−◯円` の小計（小さな文字）
- 日タップ → 日別明細シート（当日合計 + 明細一覧 + 「追加」ボタン）
- シート内「追加」→ `LedgerEntryFormView/Dialog` を `initialDate = 選択日` で開く
- 既存行タップで編集モード、「削除」は確認付き

### データの流れ
```
操作 → CalendarView / CalendarScreen
     → CalendarViewModel
         └─ 購読: Repository → CalendarAggregator.byDay
                   → CalendarUiState.Loaded(days, byDate)
            (グリッド42マスは View/UI 側で生成)
```

### 42 マスの生成ロジック
- 対象月 1 日の曜日を取り、日曜までさかのぼった日付を先頭にする
- そこから連続する 42 日を `YearMonthDay` として返す
- iOS は `Calendar(identifier: .gregorian, firstWeekday: 1)`
- Android は `java.time.LocalDate.dayOfWeek.value % 7`（Sunday=0）

### 期待値
- `aprilCalendar.daySummaries`：
  - 2027-04-01：収入 200,000 / 支出 0 / `[E02]`
  - 2027-04-03：収入 0 / 支出 2,000 / `[E03, E04]`
  - 2027-04-30：収入 0 / 支出 3,000 / `[E05]`
- 4月のグリッド先頭：`2027-03-28`（日曜）

---

## 3. 月別支出グラフ + CSV/PDF 出力（M3）

### 画面要素
- ドーナツグラフ（iOS: `Chart(SectorMark)` / Android: `Canvas.drawArc`）
- 一覧（カテゴリ・金額・構成比）：金額降順 → 同額ならカテゴリ ID 昇順
- 構成比：分母は選択月の支出合計、小数第 1 位に四捨五入
- 右上「出力」メニュー → CSV 保存 / PDF 印刷の2択
- 支出 0 件の月は空状態で、出力メニューは無効化

### CSV 仕様
- 列：`日付,カテゴリ,金額,メモ`（ヘッダ無し）
- 並び：日付昇順 → 明細 ID 昇順
- 文字コード：UTF-8 **BOM 付き**
- 行末：**CRLF**
- エスケープ：カンマ・改行・引用符を含むセルを `"..."` で囲み、`"` を `""` に二重化
- ファイル名：`expenses-YYYY-MM.csv`（例: `expenses-2027-04.csv`）

### PDF 仕様
- A4 縦（595 × 842 pt）
- 1 ページ目先頭に対象月と支出合計
- 明細の並びは CSV と同じ
- 長文メモは折り返し、多件数で改ページ
- 印刷ダイアログに乗せるのは iOS: `UIPrintInteractionController.shared.present`、
  Android: 自前 `PdfPrintAdapter` 経由で `PrintManager.print`

### 期待値
- `aprilCategoryExpense`：
  - 食費 4,200 円（84.0%）
  - 交通費 800 円（16.0%）
- `aprilCsv.rows`：3 件
  - `2027-04-03,食費,1200,八百屋`
  - `2027-04-03,交通費,800,往復`
  - `2027-04-30,食費,3000,月末の買い物`
- `csvEscapeCases`：
  - `八百屋` → そのまま
  - `カンマ,を含む` → `"カンマ,を含む"`
  - `"引用"を含む` → `"""引用""を含む"`
  - `改行\nを含む` → `"改行\nを含む"`

---

## 4. ミニコラム一覧（M4）

### 画面要素
- 一覧：公開日降順 → 同日なら ID 昇順
- 各行：タイトル / 要約 / 公開日
- タップで詳細画面（本文のプレーンテキスト）
- `Loading` / `Loaded` / `Empty` / `Failed` の 4 状態を区別
- `Failed` 時は「再試行」ボタンでリロード
- iOS は Pull-to-refresh も対応

### 通信
- エンドポイント：`GET /columns` / `GET /columns/{id}`
- ベースURL：
  - iOS Simulator → `http://127.0.0.1:3000`
  - Android Emulator → `http://10.0.2.2:3000`
  - 実機 → 開発機の LAN IP
- クライアント側でも `ColumnsSorter.sortedForDisplay` で再ソートし、サーバ返却順に依存しない

### 開発ビルドだけの平文 HTTP 許可
- iOS: `Info.plist` の `NSAppTransportSecurity` に `NSAllowsLocalNetworking` と `NSExceptionDomains`
- Android: `app/src/debug/res/xml/network_security_config.xml` + `app/src/debug/AndroidManifest.xml`

### 期待値
- `columnsOrder.expectedIdsInDisplayOrder`：`[C001, C002, C003, C004, C005]`（公開日降順）

---

## 5. 覗き見防止パスコード（M5）

### 画面要素
- TOP タブ左上の歯車ボタン → 設定画面（`PasscodeSettingsSheet` / `PasscodeSettingsDialog`）
- 初期値は **無効**
- 有効化：6 桁を 2 回入力して一致したら設定
- 変更：「現在のパスコード」が必要
- 無効化：「現在のパスコード」が必要
- 有効時は起動時 & バックグラウンド復帰時に `PasscodeLockView` / `PasscodeLockScreen` で全画面カバー
- 誤入力：ロック維持 + エラー文言表示（半角数字6桁かのバリデーションも区別して表示）

### 検証値の保存
- アルゴリズム：SHA-256(16B ランダムソルト || PIN) を hex 文字列化
- **平文 PIN はどこにも保存・ログ出力しない**
- iOS: `kSecClassGenericPassword` に `{salt, hash}` JSON を `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly` で保存
- Android: AndroidKeyStore で AES/GCM-256 鍵を生成し、`filesDir/passcode.bin` に IV 12B + 暗号文+認証タグを保存

### アプリ切替画面のプライバシー
- iOS: `scenePhase == .inactive` 時に `PrivacyCurtain` を全面にオーバーレイ
- Android: `MainActivity.onCreate` で `WindowManager.LayoutParams.FLAG_SECURE` をセット

### 復帰トリガ
- iOS: `scenePhase == .background` で `gate.lockIfEnabled()`
- Android: `ProcessLifecycleOwner.ON_START` で `gate.lockIfEnabled()`

---

## 6. 支出フォームの簡易レシート読み取り（M6）

### 画面要素
- 支出モード時のみ、入力フォーム末尾に「レシート画像を選ぶ」セクションが現れる
- 画像選択 → 端末内で OCR → 日付・税込合計・店名の**候補**が並ぶ
- 候補の各行に「適用」「メモに」ボタン → 個別にフォームの対応欄へ反映
- 本人が「保存」を押すまで**明細は作られない**
- 選択キャンセル・読み取り失敗では入力中の値をそのまま保つ
- 「画像はサーバーへ送信しない」ことを UI でも明示

### OCR の切り分け
- 「画像 → 認識済み文字行」までを `VisionReceiptOcr` / `MlKitReceiptOcr`（OS 固有）が担当
- 「文字行 → 候補」は共通の `ReceiptCandidateExtractor.extract(lines)`（純粋関数）
- テストは後者だけを共通 JSON で検証（Vision / ML Kit の実動作は手動確認）

### 候補抽出のルール
- 日付：`YYYY年M月D日` / `YYYY/MM/DD` / `YYYY-MM-DD` のいずれか最初の一致
- 金額：`税込合計` → `合計` → `計` の順で優先、該当があればそこから円数値を取る
  - 「お預り」「お釣り」「小計」を含む行は候補から除外
  - `¥` prefix または `円` suffix を必須にすることで、日付中の `2027` 等を誤採用しない
- 店名：日付・金額・除外キーワードを含まない短い先頭行

### 期待値（`ocrReceiptParse`）
```
recognizedLines:
  みどり商店
  2027年4月3日
  小計 1,091円
  税込合計 1,200円
  お預り 2,000円
  お釣り 800円
→ shopName = "みどり商店"
   date     = "2027-04-03"
   amount   = 1200
   excludedKeywords = [お預り, お釣り, 小計]
```

---

## 入力バリデーションまとめ

| 項目 | 有効 | 無効 |
| --- | --- | --- |
| 金額 | `1`, `100`, `1200`, `9999999999` | `""`, `"0"`, `"-100"`, `"1.5"`, `"１２００"`, `"abc"`, `"10000000000"` |
| パスコード | `000000`〜`999999`（6 桁の半角数字） | 空 / 5 桁以下 / 7 桁以上 / 英字 / 全角 |
| 取引日 | グレゴリオ暦の年月日（`YYYY-MM-DD` パース可能） | 日付として parse できない文字列 |

全て `ledger-test-cases.json` に期待値が入っていて、両 OS で同じ振る舞いを単体テストで保証します。
