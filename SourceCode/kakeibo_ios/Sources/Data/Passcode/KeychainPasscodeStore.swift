import Foundation

/// パスコードの Repository 層の本番実装。`PasscodeGate` は、`PasscodeStore` protocol を通して利用する。
/// 永続化の実体は `KeychainPasscodeDataSource` に委譲し、ここでは入力バリデーションと
/// 「現在 PIN の照合」などのビジネスルールを担う。
///
/// 名前は `PasscodeStore` だが、ほかの `〜Repository` と同じく、
/// 4 層 MVVM の Repository 層に当たる。
final class KeychainPasscodeStore: PasscodeStore {

    private let dataSource: KeychainPasscodeDataSource

    init(dataSource: KeychainPasscodeDataSource) {
        self.dataSource = dataSource
    }

    /// サービス名を既定にしたショートカット（App init で使う）。
    convenience init(
        service: String = "com.fumiyasac.minimumkakeibo.passcode",
        account: String = "primary"
    ) {
        self.init(dataSource: KeychainPasscodeDataSource(service: service, account: account))
    }

    func isEnabled() -> Bool { (try? dataSource.read()) != nil }

    func enable(pin: String) throws {
        guard PasscodeInputValidator.isValid(pin) else { throw PasscodeStoreError.invalidPin }
        try dataSource.write(PasscodeVerifier.make(from: pin))
    }

    func disable(currentPin: String) throws {
        let v = try requireVerifier()
        guard v.matches(pin: currentPin) else { throw PasscodeStoreError.wrongCurrentPin }
        try dataSource.delete()
    }

    func change(currentPin: String, newPin: String) throws {
        let v = try requireVerifier()
        guard v.matches(pin: currentPin) else { throw PasscodeStoreError.wrongCurrentPin }
        guard PasscodeInputValidator.isValid(newPin) else { throw PasscodeStoreError.invalidPin }
        try dataSource.write(PasscodeVerifier.make(from: newPin))
    }

    func verify(pin: String) -> Bool {
        guard let v = try? dataSource.read() else { return false }
        return v.matches(pin: pin)
    }

    private func requireVerifier() throws -> PasscodeVerifier {
        guard let v = try dataSource.read() else { throw PasscodeStoreError.notEnabled }
        return v
    }
}
