# iOS / Android 実装の違い（difference_of_ios_and_android.md）

ミニマム家計簿サンプルは、同じ機能仕様を SwiftUI と Jetpack Compose で並行実装しています。
本書が最も時間を割いて読まれてほしいのはこの差分です。
[`architecture_guidance.md`](architecture_guidance.md) の **4 層 MVVM（View / ViewModel / Repository / DataSource） + 共通ドメイン** の構成と、
[`detail_of_functions.md`](detail_of_functions.md) の機能定義は両 OS で共有したまま、OS ごとに「何が同じで、何が違うか」を正面から比較します。

## 0. 比較の見取り図

どちらの OS も 4 層を同じ順序で組み立てます：

```
View → ViewModel → Repository (interface) → DataSource (生の I/O)
```

ViewModel は Repository の interface / protocol にしか依存せず、テストでは Fake Repository に差し替えます。
Repository が DataSource を受け取って組み立てるのは **Composition Root**（iOS: `MinimumKakeiboApp.init`、Android: `DefaultAppContainer`）だけです。

| 層 | iOS | Android |
| --- | --- | --- |
| View | SwiftUI View + `TabView` + `NavigationStack` | Jetpack Compose Composable + `NavigationBar` + `Scaffold` |
| ViewModel | `@MainActor` の `@Observable` クラス | `ViewModel` + `MutableStateFlow` + `collectAsStateWithLifecycle` |
| Repository | `protocol LedgerRepository` + `SwiftDataLedgerRepository` 等 | `interface LedgerRepository` + `RoomLedgerRepository` 等 |
| DataSource（Ledger） | `LedgerLocalDataSource`（`ModelContext` を保持） | `LedgerEntryDao`（Room DAO） |
| DataSource（Columns） | `ColumnsHttpDataSource`（URLSession + Decodable）／ `BundledColumnsRepository` が読む `mock-columns.json`（バンドル） | `ColumnsHttpDataSource`（Retrofit + kotlinx.serialization）／ `BundledColumnsDataSource`（`assets/mock-columns.json`） |
| Repository（Columns, 合成） | `FallbackColumnsRepository(primary: HttpColumnsRepository, fallback: BundledColumnsRepository)` | `FallbackColumnsRepository(primary = RetrofitColumnsRepository, fallback = BundledColumnsRepository)` |
| DataSource（Passcode） | `KeychainPasscodeDataSource`（Keychain SecItem の生 I/O） | `KeystorePasscodeDataSource`（AES/GCM + filesDir の生 I/O） |
| DataSource（Receipt） | `VisionTextRecognizer`（Vision OCR） | `MlKitTextRecognizer`（ML Kit JA） |
| 非同期 | Swift Concurrency（`async/await`、`Task`） | `viewModelScope` + Kotlin Coroutines |
| 端末 DB | SwiftData（`@Model`, `ModelContext`, `FetchDescriptor`） | Room（`@Entity`, `@Dao`, `@Database`） |
| 変更の配信 | `NotificationCenter` の `.ledgerDidChange` を Repository が post、View が `.onReceive` で `reload()` | Room DAO が返す `Flow<List<Entity>>` が差分を自動 emit、`StateFlow<UiState>` に流し込む |
| アプリ切替画面の目隠し | `scenePhase == .inactive` に `PrivacyCurtain` を上書き | パスコード有効時のみ `FLAG_SECURE` を付与 |
| 通信 | `URLSession` + `Decodable` | Retrofit + kotlinx.serialization |
| ファイル保存 | `fileExporter(.commaSeparatedText)` + `FileDocument` | `ActivityResultContracts.CreateDocument("text/csv")` + `ContentResolver` |
| PDF 組版 | `UIGraphicsPDFRenderer` + `NSAttributedString` | `android.graphics.pdf.PdfDocument` + `StaticLayout` |
| 印刷 | `UIPrintInteractionController` | 自前 `PdfPrintAdapter`（`PrintDocumentAdapter`）→ `PrintManager.print` |
| 画像選択 | SwiftUI `PhotosPicker` + `PhotosUI` | `ActivityResultContracts.PickVisualMedia(ImageOnly)` |
| OCR（日本語） | Vision `VNRecognizeTextRequest(recognitionLanguages: ["ja-JP", "en-US"], .accurate)` | ML Kit `JapaneseTextRecognizerOptions`（on-device, モデル同梱） |
| パスコード保管 | Keychain（`kSecClassGenericPassword` + `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`） | AndroidKeyStore で AES/GCM-256 鍵を生成し、`filesDir/passcode.bin` を暗号化 |
| ロック復帰トリガ | `scenePhase == .background` → `gate.lockIfEnabled()` | `ProcessLifecycleOwner.ON_START` → `gate.lockIfEnabled()` |
| DI | `.environment(\.ledgerRepository, …)` / `.environment(gate)` | `MinimumKakeiboApplication.container`（手書き Composition Root） |

## 1. 状態と再評価の違い

- SwiftUI の `@Observable` は、`var` プロパティへの書き込みを**自動で**依存トラッキングします。
  View は読んだプロパティだけに依存し、他の書き換えでは再評価されません。
  ```swift
  @MainActor @Observable
  final class MonthlyLedgerViewModel {
      private(set) var period: MonthPeriod
      private(set) var state: MonthlyLedgerUiState = .loading
      func reload() { … }
  }
  ```
- Compose は `State<T>` / `StateFlow<T>` を **collect**（`collectAsStateWithLifecycle()`）することで、
  Composable に再構成のトリガを与えます。
  ```kotlin
  class MonthlyLedgerViewModel(…) : ViewModel() {
      val uiState: StateFlow<MonthlyLedgerUiState> = _period.flatMapLatest { … }.stateIn(…)
  }
  ```
- どちらも「書き換えは ViewModel の 1 箇所に閉じ、View は読むだけ」です。
  View の再評価・再コンポーズで二重保存にならないのは、副作用を起こすのは onTap / onClick だけで、
  再評価は単なる値の読み直しに過ぎないためです。

## 2. ドメイン（純粋ロジック）の対称性

iOS Swift と Android Kotlin で、同じ名前・同じシグネチャ・同じ結果を持つ関数を**唯一の入口**として実装しています。

| ロジック | iOS | Android |
| --- | --- | --- |
| 月次集計 | `LedgerAggregator.summarize(entries:for:)` | `LedgerAggregator.summarize(entries, period)` |
| 日別集計 | `CalendarAggregator.byDay(entries:for:)` | `CalendarAggregator.byDay(entries, period)` |
| カテゴリ別集計 | `ExpenseGraphAggregator.breakdown(entries:for:)` | `ExpenseGraphAggregator.breakdown(entries, period)` |
| CSV 本文 | `ExpenseCsvFormatter.render(entries:for:) -> Data` | `ExpenseCsvFormatter.render(entries, period): ByteArray` |
| CSV エスケープ | `ExpenseCsvFormatter.escape(_:)` | `ExpenseCsvFormatter.escape(raw)` |
| コラム並び替え | `ColumnsSorter.sortedForDisplay(_:)` | `ColumnsSorter.sortedForDisplay(columns)` |
| OCR 候補抽出 | `ReceiptCandidateExtractor.extract(from:)` | `ReceiptCandidateExtractor.extract(lines)` |
| パスコードハッシュ | `PasscodeHasher.hash(pin:salt:)` | `PasscodeHasher.hash(pin, salt)` |

共通テスト（`SourceCode/ledger-test-cases.json`）が両 OS から参照されることで、
「同じ入力に対して同じ出力になる」ことを自動テストで維持しています。

## 3. 永続化の差

### SwiftData（iOS）

- モデル宣言：`@Model final class LedgerEntryModel { @Attribute(.unique) var id: String; … }`
- 保存：`modelContext.insert(_:)` / `modelContext.save()`
- 取得：`FetchDescriptor<LedgerEntryModel>(predicate: #Predicate { $0.transactionDate >= start && $0.transactionDate < end })`
- マイグレーション：モデルを増やしたら `ModelContainer` のスキーマ更新で基本的に自動

### Room（Android）

- エンティティ：`@Entity data class LedgerEntryEntity(@PrimaryKey val id: String, …)`
- DAO：`@Insert(onConflict = REPLACE) suspend fun upsert(entity: LedgerEntryEntity)` と
  `@Query("SELECT * FROM ledger_entries WHERE transaction_date >= :start AND transaction_date < :end ORDER BY transaction_date ASC, id ASC") fun observeMonth(…): Flow<List<LedgerEntryEntity>>`
- データベース：`@Database(entities = [LedgerEntryEntity::class], version = 1)` + `Room.databaseBuilder(...)`

いずれの場合も、永続化モデル（`@Model` / `@Entity`）は Data 層に閉じ、View/ViewModel 側では
ドメイン Entity（`LedgerEntry`）に変換してから受け渡します。

## 4. 通信の差

| 項目 | iOS | Android |
| --- | --- | --- |
| HTTP | `URLSession.shared.data(from:)` | Retrofit `suspend fun fetchColumns(): List<SavingColumn>` |
| JSON | `Decodable` + `JSONDecoder` | `@Serializable data class` + `converter-kotlinx-serialization` |
| エラー | `URLResponse` が `HTTPURLResponse` にキャストできない / 404 / その他を場合分け | `HttpException.code()` を 404 とそれ以外で場合分け |
| 平文HTTP許可 | `Info.plist`：`NSAllowsLocalNetworking` + `NSExceptionDomains`（`127.0.0.1` / `localhost`） | `app/src/debug/res/xml/network_security_config.xml` + `app/src/debug/AndroidManifest.xml` |

> iOS 側の例外は Info.plist なのでデバッグ/本番関係なく効きます。
> Android 側は `src/debug/` に閉じているので release ビルドには一切含まれません。

## 5. 画面遷移・ナビゲーション

- iOS：`TabView` + `NavigationStack`。詳細画面は `NavigationLink(value:)` と `.navigationDestination(for:)` で型ベース遷移。
- Android：`Scaffold` + 自前 `NavigationBar`。本サンプルは画面数が少ないため Navigation Compose は**使わず**、
  `RootScaffold` のステートで選択タブを切り替えています。画面間遷移が増えたら NavigationCompose に置き換える想定です。
- コラム詳細：
  - iOS は `NavigationStack` で遷移
  - Android は `AlertDialog` で本文を重ねて見せる（画面遷移を増やさない設計選択）

## 6. 出力（CSV / PDF）

- CSV は両 OS で完全に同じバイト列を生成するため、テストで**バイナリ一致**を見ています。
- PDF の見た目は OS のフォントが違うため完全一致にはしていません。代わりに
  - 明細の並びが同じ（日付昇順 → ID 昇順）
  - PDF シグネチャ `%PDF` から始まる
  - 500 バイト超
  を単体テストで検証しています。
- 印刷：
  - iOS は `UIPrintInteractionController.shared.present(animated:true)` → キャンセル・完了のどちらでも元画面が触れる状態に戻る
  - Android は `PdfPrintAdapter` を `PrintManager.print(name, adapter, attrs)` に渡し、OS の印刷ダイアログを出す

## 7. パスコード周り

| 観点 | iOS | Android |
| --- | --- | --- |
| 鍵マテリアル | Keychain 自体が暗号化ストレージ | AndroidKeyStore の AES/GCM-256 鍵（TEE 外に出ない） |
| 保存媒体 | `kSecClassGenericPassword` の `kSecValueData`（JSON） | アプリ専用領域 `filesDir/passcode.bin`（12B IV + 暗号文 + GCM タグ） |
| アクセシビリティ | `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly` | ユーザー認証要求フラグは付けず、起動時のパスコード検証に一元化 |
| ロック中の目隠し | `PrivacyCurtain`（SwiftUI の全面オーバーレイ） | `FLAG_SECURE`（Recents のサムネイルを黒塗り） |
| 復帰トリガ | `ScenePhase` の `background` | `ProcessLifecycleOwner` の `ON_START` |

共通化：**平文 PIN は決して保存・ログ出力しない**。SHA-256(16B ソルト || PIN) の hex 文字列を
`PasscodeVerifier{salt, hash}` として保存し、入力ごとにハッシュ化して定数時間比較はせず単純比較しています
（PIN 自体が 6 桁の限られた空間であり、Keychain / Keystore で保護されているため）。

## 8. OCR の差（M6）

「画像 → 認識済み文字行」のみ OS に任せ、「文字行 → 候補」は**同じ純粋関数**で吸収しています。

- iOS：
  ```swift
  let request = VNRecognizeTextRequest { request, error in … }
  request.recognitionLanguages = ["ja-JP", "en-US"]
  request.recognitionLevel = .accurate
  request.usesLanguageCorrection = true
  try VNImageRequestHandler(cgImage: cgImage, options: [:]).perform([request])
  ```
- Android：
  ```kotlin
  val input = InputImage.fromFilePath(context, uri)
  val recognizer = TextRecognition.getClient(JapaneseTextRecognizerOptions.Builder().build())
  val result = recognizer.process(input).await()
  val lines = result.textBlocks.flatMap { it.lines.map { line -> line.text } }
  ```
- 両者とも **オンデバイス実行**。画像を外に出さないという共通契約です。

## 9. DI（依存注入）と 4 層の組み立て

どちらの OS も Composition Root で **DataSource → Repository → ViewModel 用の環境値** の順に手で組み立てます。

- iOS：`MinimumKakeiboApp.init` が Composition Root。以下を順に生成：
  1. `LedgerLocalDataSource(container:)` → `SwiftDataLedgerRepository(dataSource:)`
  2. `KeychainPasscodeDataSource()` → `KeychainPasscodeStore(dataSource:)` → `PasscodeGate(store:)`
  3. `ColumnsHttpDataSource(baseURL:)` → `HttpColumnsRepository(dataSource:)`（primary）と `BundledColumnsRepository()`（fallback）を `FallbackColumnsRepository(primary:fallback:)` で合成
  4. `.environment(\.ledgerRepository, …)` / `.environment(\.columnsRepository, …)` / `.environment(gate)` で子ビューに流す
  - なお `DefaultReceiptRepository` は Composition Root を通さず、`LedgerEntryFormView` 内で直接 `let repository: ReceiptRepository = DefaultReceiptRepository()` と生成している（下の Android とここだけ非対称）。
- Android：`MinimumKakeiboApplication.container` に `DefaultAppContainer` を 1 つ持つ。
  コンストラクタで以下を順に組み立てる：
  1. `MinimumKakeiboDatabase.build(context)` → `LedgerEntryDao`（DataSource）→ `RoomLedgerRepository(dao)`
  2. `ColumnsHttpDataSource()` → `RetrofitColumnsRepository(dataSource)`（primary）と `BundledColumnsDataSource(context)` → `BundledColumnsRepository(dataSource)`（fallback）を `FallbackColumnsRepository(primary, fallback)` で合成
  3. `KeystorePasscodeDataSource(context)` → `KeystorePasscodeStore(dataSource)`
  4. `MlKitTextRecognizer(context.applicationContext)` → `DefaultReceiptRepository(recognizer)`
- どちらも Hilt / @Inject のような DI コンテナは使っていません。**4 層の組み立て順を素朴なコードで見せる**ことを優先した構造です。

## 10. 書き手の感想と注意点

- SwiftUI の `@Observable` と Compose の `StateFlow` は、「どこで状態が変わるか」の責務分離が
  驚くほど似た形に落ちます。どちらも「ViewModel が唯一の書き換え主体」という原則が効いています。
- 一方、ロック / 印刷 / 画像ピッカーなど OS 境界に近い API は**別物**です。
  本サンプルではそれらを「Data 層の protocol / interface に挟む」ことで、
  ロジック側に OS 固有の型を漏らさないようにしています。
- 共通テストデータ 1 本と、同名のドメイン関数ペアがあれば、
  「同じ入力で同じ結果」が自動テストで維持されます。ここが書籍で最も見せたい肝です。
