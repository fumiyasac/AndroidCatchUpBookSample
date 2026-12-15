import SwiftUI

/// オリーブグリーン基調のカラーパレット。深い緑を主要操作に、淡い緑を選択状態に使う。
enum OliveGreen {
    /// 主要操作（保存ボタン、タブバー選択色など）
    static let primary = Color(red: 0.20, green: 0.40, blue: 0.20)
    /// 選択中の明細行の背景など
    static let selection = Color(red: 0.86, green: 0.91, blue: 0.80)
    /// 画面背景
    static let background = Color(red: 0.97, green: 0.97, blue: 0.94)
    /// 支出（視覚だけで区別しないよう文字と符号でも区別する）
    static let expense = Color(red: 0.49, green: 0.20, blue: 0.20)
    /// 収入
    static let income = Color(red: 0.11, green: 0.37, blue: 0.13)
}
