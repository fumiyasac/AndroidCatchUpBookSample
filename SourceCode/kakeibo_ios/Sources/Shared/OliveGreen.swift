import SwiftUI

/// オリーブグリーン基調のカラーパレット。`accent`・`surface`・`divider`・`muted` は、現在の画面では使っていない。
/// - `primary`: 主要操作（保存ボタン、タブ・ナビの選択色）
/// - `accent`:  強めの差し色（ハイライト・リンクなど）
/// - `selection`: 淡い緑（カレンダーのマスの枠線、空状態のアイコン）
/// - `surface`: カード面
/// - `background`: 画面地色
/// - `divider`: セパレータ
/// - `muted`: 補助テキスト
/// - `income` / `expense`: 符号・記号と合わせて使う収支の色
enum OliveGreen {
    static let primary    = Color(red: 0.20, green: 0.40, blue: 0.20)
    static let accent     = Color(red: 0.34, green: 0.56, blue: 0.30)
    static let selection  = Color(red: 0.86, green: 0.91, blue: 0.80)
    static let surface    = Color.white
    static let background = Color(red: 0.97, green: 0.97, blue: 0.94)
    static let divider    = Color(red: 0.88, green: 0.90, blue: 0.84)
    static let muted      = Color(red: 0.44, green: 0.47, blue: 0.40)
    static let income     = Color(red: 0.11, green: 0.37, blue: 0.13)
    static let expense    = Color(red: 0.49, green: 0.20, blue: 0.20)
}
