import Foundation
import Security

/// Keychain（`kSecClassGenericPassword`）に対する**生の I/O だけ**を担う DataSource。
/// 平文 PIN は決して書き込まず、保存するのは `{salt, hash}` の JSON バイト列のみ。
/// アクセシビリティは `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly` で、
/// 端末の再起動後、最初にロックを解除してから読み取れる。同期の対象外で、別の端末へ復元しても使えない。
final class KeychainPasscodeDataSource {

    private let service: String
    private let account: String

    init(service: String = "com.fumiyasac.minimumkakeibo.passcode",
         account: String = "primary") {
        self.service = service
        self.account = account
    }

    func read() throws -> PasscodeVerifier? {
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

    func write(_ verifier: PasscodeVerifier) throws {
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

    func delete() throws {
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
