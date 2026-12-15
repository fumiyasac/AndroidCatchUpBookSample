import SwiftUI
import Observation

/// パスコードによる画面ロックの状態機械。
/// - 起動時: ストアが有効なら `.locked`、無効なら `.unlocked`
/// - バックグラウンド復帰時: `.locked` に戻す（アクティブな再入力を強制）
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

    /// 他画面でパスコードの有効/無効やコード変更があった場合に、ロック可否を再評価する。
    func reevaluate() {
        if !store.isEnabled() {
            state = .unlocked
        }
    }

    /// バックグラウンド復帰のたびに呼ぶ。有効ならロック、無効なら解除のまま。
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
