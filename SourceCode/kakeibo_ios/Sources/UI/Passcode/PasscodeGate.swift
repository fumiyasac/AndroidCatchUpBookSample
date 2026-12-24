import SwiftUI
import Observation

/// パスコードによる画面ロックの状態機械。
/// - 起動時: ストアが有効なら `.locked`、無効なら `.unlocked`
/// - バックグラウンドへ移ったとき: 有効なら `.locked` にする（戻ったときに再入力を求める）
/// - 誤入力: `.locked` のまま（エラーメッセージを表示）
@MainActor
@Observable
final class PasscodeGate {
    enum State: Equatable {
        case unlocked
        case locked(attemptMessage: String?)
    }

    let store: PasscodeStore
    private(set) var state: State

    init(store: PasscodeStore) {
        self.store = store
        self.state = store.isEnabled() ? .locked(attemptMessage: nil) : .unlocked
    }

    /// 入力PINの検証。成功すれば `.unlocked`、失敗すればロックを維持してメッセージを更新。
    func tryUnlock(with pin: String) {
        if !PasscodeInputValidator.isValid(pin) {
            state = .locked(attemptMessage: "半角数字6桁で入力してください。")
            return
        }
        if store.verify(pin: pin) {
            state = .unlocked
        } else {
            state = .locked(attemptMessage: "パスコードが違います。")
        }
    }

    /// 設定を変更した後に呼ぶ。無効になっていればロックを解除する（有効化しても、その場ではロックしない）。
    func reevaluate() {
        if !store.isEnabled() {
            state = .unlocked
        }
    }

    /// アプリがバックグラウンドへ移ったときに呼ぶ。有効ならロックし、無効ならロックしない。
    func lockIfEnabled() {
        if store.isEnabled() {
            state = .locked(attemptMessage: nil)
        } else {
            state = .unlocked
        }
    }

    var isLocked: Bool {
        if case .locked = state { return true }
        return false
    }
}
