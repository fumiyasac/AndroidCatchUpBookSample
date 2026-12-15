# スクリーンショット配置用ディレクトリ

このディレクトリには README.md やその他のドキュメントから参照するスクリーンショットを配置します。
ファイル名は **操作対象 + OS + サイズ** で統一します。

```
docs/screenshots/
  top_ios.png                 収入＆支出 TOP（iPhone 17 Pro）
  top_android.png             収入＆支出 TOP（Pixel 8）
  entry_form_ios.png          明細入力フォーム
  entry_form_android.png
  calendar_ios.png            月別家計簿カレンダー
  calendar_android.png
  day_sheet_ios.png           日別明細シート
  day_sheet_android.png
  graph_ios.png               月別支出グラフ + 出力メニュー
  graph_android.png
  columns_ios.png             ミニコラム一覧
  columns_android.png
  column_detail_ios.png       記事詳細
  column_detail_android.png
  passcode_lock_ios.png       ロック画面
  passcode_lock_android.png
  passcode_settings_ios.png   パスコード設定
  passcode_settings_android.png
  receipt_ios.png             レシート読み取り候補
  receipt_android.png
```

## 撮り方（iOS）

```bash
# 事前に iPhone 17 Pro / iOS 26.x の Simulator を起動しておく
cd SourceCode/kakeibo_ios
xcodegen generate
open MinimumKakeibo.xcodeproj
# Xcode から Simulator に Run。各画面を開いて Cmd+S または
xcrun simctl io booted screenshot docs/screenshots/<name>_ios.png
```

## 撮り方（Android）

```bash
# Emulator を起動した状態で
cd SourceCode/kakeibo_android
./gradlew installDebug
# Android Studio / adb から各画面を開き
adb exec-out screencap -p > docs/screenshots/<name>_android.png
```

## 注意事項

- 個人情報を含まないよう、`ledger-test-cases.json` の架空データでテスト起動して撮影します。
- カラーテーマを変更した場合は iOS/Android の対になるスクリーンショットを揃えて差し替えてください。
- ファイルサイズを 500KB 以下に収めるため、`pngquant` などで圧縮を推奨します。
