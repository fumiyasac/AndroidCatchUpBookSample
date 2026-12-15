import Foundation

/// Keychain / Keystore に入れる検証情報。PIN 平文は含めない。
struct PasscodeVerifier: Equatable, Sendable {
    let salt: String   // 16B hex
    let hash: String   // SHA-256 hex

    func matches(pin: String) -> Bool {
        PasscodeHasher.hash(pin: pin, salt: salt) == hash
    }

    static func make(from pin: String) -> PasscodeVerifier {
        let salt = PasscodeHasher.makeSalt()
        return PasscodeVerifier(salt: salt, hash: PasscodeHasher.hash(pin: pin, salt: salt))
    }
}

/// パスコードの永続化口。本番は Keychain、テストは In-Memory を差す。
protocol PasscodeStore: AnyObject {
    func isEnabled() -> Bool
    func enable(pin: String) throws
    func disable(currentPin: String) throws
    func change(currentPin: String, newPin: String) throws
    func verify(pin: String) -> Bool
}

enum PasscodeStoreError: Error, LocalizedError {
    case invalidPin
    case wrongCurrentPin
    case notEnabled
    case persistence(String)

    var errorDescription: String? {
        switch self {
        case .invalidPin:       return "パスコードは半角数字6桁で入力してください。"
        case .wrongCurrentPin:  return "現在のパスコードが違います。"
        case .notEnabled:       return "パスコードは設定されていません。"
        case .persistence(let m): return "保存に失敗しました: \(m)"
        }
    }
}

/// テスト・プレビュー用のインメモリ実装。
final class InMemoryPasscodeStore: PasscodeStore {
    private var verifier: PasscodeVerifier?

    init(initial: PasscodeVerifier? = nil) {
        self.verifier = initial
    }

    func isEnabled() -> Bool { verifier != nil }

    func enable(pin: String) throws {
        guard PasscodeInputValidator.isValid(pin) else { throw PasscodeStoreError.invalidPin }
        verifier = .make(from: pin)
    }

    func disable(currentPin: String) throws {
        try requireMatch(currentPin)
        verifier = nil
    }

    func change(currentPin: String, newPin: String) throws {
        try requireMatch(currentPin)
        guard PasscodeInputValidator.isValid(newPin) else { throw PasscodeStoreError.invalidPin }
        verifier = .make(from: newPin)
    }

    func verify(pin: String) -> Bool {
        verifier?.matches(pin: pin) ?? false
    }

    private func requireMatch(_ pin: String) throws {
        guard let v = verifier else { throw PasscodeStoreError.notEnabled }
        guard v.matches(pin: pin) else { throw PasscodeStoreError.wrongCurrentPin }
    }
}
