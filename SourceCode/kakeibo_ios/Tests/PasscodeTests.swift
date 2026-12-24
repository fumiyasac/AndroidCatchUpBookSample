import Foundation
import Testing
@testable import MinimumKakeibo

@Suite("パスコードの検証とストア")
struct PasscodeTests {

    @Test("同じPINと同じソルトは同じハッシュ_異なるソルトなら異なるハッシュ")
    func hasher_is_deterministic_and_salt_dependent() {
        let salt1 = "00112233445566778899aabbccddeeff"
        let salt2 = "ff112233445566778899aabbccddeeff"
        let h1 = PasscodeHasher.hash(pin: "123456", salt: salt1)
        let h2 = PasscodeHasher.hash(pin: "123456", salt: salt1)
        let h3 = PasscodeHasher.hash(pin: "123456", salt: salt2)
        #expect(h1 == h2)
        #expect(h1 != h3)
        #expect(h1.count == 64) // SHA-256 hex
    }

    @Test("PIN入力バリデーションは半角数字6桁のみ受理")
    func input_validator_only_six_digits() {
        #expect(PasscodeInputValidator.isValid("000000"))
        #expect(PasscodeInputValidator.isValid("987654"))
        #expect(!PasscodeInputValidator.isValid(""))
        #expect(!PasscodeInputValidator.isValid("12345"))
        #expect(!PasscodeInputValidator.isValid("1234567"))
        #expect(!PasscodeInputValidator.isValid("12345a"))
        #expect(!PasscodeInputValidator.isValid("１２３４５６"))
    }

    @MainActor
    @Test("初期状態は無効_有効化_検証_変更_無効化が通る")
    func store_lifecycle() throws {
        let store = InMemoryPasscodeStore()
        #expect(!store.isEnabled())

        try store.enable(pin: "123456")
        #expect(store.isEnabled())
        #expect(store.verify(pin: "123456"))
        #expect(!store.verify(pin: "000000"))

        try store.change(currentPin: "123456", newPin: "654321")
        #expect(store.verify(pin: "654321"))
        #expect(!store.verify(pin: "123456"))

        try store.disable(currentPin: "654321")
        #expect(!store.isEnabled())
    }

    @MainActor
    @Test("誤ったcurrentPinでは変更も無効化もできない")
    func wrong_current_pin_rejects_change_and_disable() throws {
        let store = InMemoryPasscodeStore()
        try store.enable(pin: "123456")

        // disable: PasscodeStoreError.wrongCurrentPin が投げられること
        do {
            try store.disable(currentPin: "000000")
            Issue.record("disable がエラーなしで通った")
        } catch PasscodeStoreError.wrongCurrentPin {
            // expected
        } catch {
            Issue.record("想定外のエラー: \(error)")
        }

        // change: 同じエラーが投げられること
        do {
            try store.change(currentPin: "000000", newPin: "999999")
            Issue.record("change がエラーなしで通った")
        } catch PasscodeStoreError.wrongCurrentPin {
            // expected
        } catch {
            Issue.record("想定外のエラー: \(error)")
        }
    }

    @MainActor
    @Test("PasscodeGateは初期で未設定なら解除_設定済みならロック")
    func gate_initial_and_relock() {
        let empty = InMemoryPasscodeStore()
        #expect(!PasscodeGate(store: empty).isLocked)

        let enabled = InMemoryPasscodeStore()
        try? enabled.enable(pin: "123456")
        let gate = PasscodeGate(store: enabled)
        #expect(gate.isLocked)

        gate.tryUnlock(with: "000000")
        #expect(gate.isLocked) // 誤入力ではロック維持
        gate.tryUnlock(with: "123456")
        #expect(!gate.isLocked)

        gate.lockIfEnabled() // バックグラウンドへの移行に相当
        #expect(gate.isLocked)
    }

    @MainActor
    @Test("Keychain実装の往復_保存_検証_削除")
    func keychain_roundtrip() throws {
        // 既存エントリが残らないよう service を一意にする
        let unique = "com.fumiyasac.minimumkakeibo.passcode.test.\(UUID().uuidString)"
        let store = KeychainPasscodeStore(service: unique, account: "test")
        defer { try? store.disable(currentPin: "444444"); try? store.disable(currentPin: "123456") }

        #expect(!store.isEnabled())
        try store.enable(pin: "123456")
        #expect(store.isEnabled())
        #expect(store.verify(pin: "123456"))
        #expect(!store.verify(pin: "999999"))
        try store.change(currentPin: "123456", newPin: "444444")
        #expect(store.verify(pin: "444444"))
        try store.disable(currentPin: "444444")
        #expect(!store.isEnabled())
    }
}
