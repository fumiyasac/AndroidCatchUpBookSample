import Foundation
import Security

/// Keychain（kSecClassGenericPassword）に `{salt, hash}` を JSON で保存する実装。
/// Keychain 自体が暗号化ストレージなので平文 PIN は決して書き込まない。
final class KeychainPasscodeStore: PasscodeStore {

    private let service: String
    private let account: String

    init(service: String = "com.fumiyasac.minimumkakeibo.passcode",
         account: String = "primary") {
        self.service = service
        self.account = account
    }

    func isEnabled() -> Bool { (try? read()) != nil }

    func enable(pin: String) throws {
        guard PasscodeInputValidator.isValid(pin) else { throw PasscodeStoreError.invalidPin }
        try write(PasscodeVerifier.make(from: pin))
    }

    func disable(currentPin: String) throws {
        let v = try requireVerifier()
        guard v.matches(pin: currentPin) else { throw PasscodeStoreError.wrongCurrentPin }
        try delete()
    }

    func change(currentPin: String, newPin: String) throws {
        let v = try requireVerifier()
        guard v.matches(pin: currentPin) else { throw PasscodeStoreError.wrongCurrentPin }
        guard PasscodeInputValidator.isValid(newPin) else { throw PasscodeStoreError.invalidPin }
        try write(PasscodeVerifier.make(from: newPin))
    }

    func verify(pin: String) -> Bool {
        guard let v = try? read() else { return false }
        return v.matches(pin: pin)
    }

    // MARK: - Keychain primitives

    private func requireVerifier() throws -> PasscodeVerifier {
        guard let v = try read() else { throw PasscodeStoreError.notEnabled }
        return v
    }

    private func read() throws -> PasscodeVerifier? {
        var query = baseQuery()
        query[kSecReturnData as String] = true
        query[kSecMatchLimit as String] = kSecMatchLimitOne

        var item: CFTypeRef?
        let status = SecItemCopyMatching(query as CFDictionary, &item)
        switch status {
        case errSecSuccess:
            guard let data = item as? Data,
                  let payload = try? JSONDecoder().decode(StoredPayload.self, from: data) else {
                return nil
            }
            return PasscodeVerifier(salt: payload.salt, hash: payload.hash)
        case errSecItemNotFound:
            return nil
        default:
            throw PasscodeStoreError.persistence("SecItemCopyMatching=\(status)")
        }
    }

    private func write(_ verifier: PasscodeVerifier) throws {
        let data = try JSONEncoder().encode(StoredPayload(salt: verifier.salt, hash: verifier.hash))
        let addQuery = baseQuery().merging([
            kSecValueData as String: data,
            kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        ]) { _, new in new }

        let status = SecItemAdd(addQuery as CFDictionary, nil)
        switch status {
        case errSecSuccess: return
        case errSecDuplicateItem:
            let updateStatus = SecItemUpdate(baseQuery() as CFDictionary, [kSecValueData as String: data] as CFDictionary)
            if updateStatus != errSecSuccess {
                throw PasscodeStoreError.persistence("SecItemUpdate=\(updateStatus)")
            }
        default:
            throw PasscodeStoreError.persistence("SecItemAdd=\(status)")
        }
    }

    private func delete() throws {
        let status = SecItemDelete(baseQuery() as CFDictionary)
        if status != errSecSuccess && status != errSecItemNotFound {
            throw PasscodeStoreError.persistence("SecItemDelete=\(status)")
        }
    }

    private func baseQuery() -> [String: Any] {
        [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]
    }

    private struct StoredPayload: Codable {
        let salt: String
        let hash: String
    }
}
