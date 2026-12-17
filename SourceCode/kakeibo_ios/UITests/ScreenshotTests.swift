import XCTest

/// README に貼るスクリーンショットを Simulator から順番に撮影するためのテスト。
/// 失敗を見るための本来の UI テストではなく、「画面を1枚ずつ撮って XCTAttachment として
/// xcresult に添える」ことを目的にしている。取り出しは xcresulttool export attachments で行う。
final class ScreenshotTests: XCTestCase {
    private var app: XCUIApplication!

    override func setUpWithError() throws {
        continueAfterFailure = true
        app = XCUIApplication()
        // デバッグ用フィクスチャを投入して 2027 年 4 月を初期月にする
        app.launchArguments += ["--seed-fixture"]
        app.launch()
    }

    func testCaptureAllScreens() {
        // TOP (起動直後)
        snap(name: "top_ios")

        // パスコード設定（左上の歯車）
        let gear = app.navigationBars.buttons["設定"].firstMatch
        if gear.waitForExistence(timeout: 3) {
            gear.tap()
            Thread.sleep(forTimeInterval: 0.6)
            snap(name: "passcode_settings_ios")
            let close = app.buttons["閉じる"].firstMatch
            if close.waitForExistence(timeout: 2) { close.tap() }
            Thread.sleep(forTimeInterval: 0.3)
        }

        // 明細フォーム（右上の +）
        let add = app.navigationBars.buttons["追加"].firstMatch
        if add.waitForExistence(timeout: 3) {
            add.tap()
            Thread.sleep(forTimeInterval: 0.6)
            snap(name: "entry_form_ios")
            let cancel = app.buttons["キャンセル"].firstMatch
            if cancel.waitForExistence(timeout: 2) { cancel.tap() }
            Thread.sleep(forTimeInterval: 0.3)
        }

        // タブ: カレンダー
        tapTab(label: "カレンダー")
        snap(name: "calendar_ios")

        // タブ: グラフ
        tapTab(label: "グラフ")
        snap(name: "graph_ios")

        // タブ: コラム
        tapTab(label: "コラム")
        Thread.sleep(forTimeInterval: 1.5) // 一覧の読み込み待ち
        snap(name: "columns_ios")

        // TOP に戻す
        tapTab(label: "TOP")
    }

    // MARK: - helpers

    private func tapTab(label: String) {
        let tab = app.tabBars.buttons[label].firstMatch
        if tab.waitForExistence(timeout: 3) {
            tab.tap()
            Thread.sleep(forTimeInterval: 0.6)
        }
    }

    private func snap(name: String) {
        let screenshot = XCUIScreen.main.screenshot()
        let attachment = XCTAttachment(screenshot: screenshot)
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }
}
