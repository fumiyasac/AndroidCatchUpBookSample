import XCTest
@testable import MinimumKakeibo

final class PasscodeTests: XCTestCase {

    func test_同じPINと同じソルトは同じハッシュ_異なるソルトなら異なるハッシュ() {
        let salt1 = "00112233445566778899aabbccddeeff"
        let salt2 = "ff112233445566778899aabbccddeeff"
        let h1 = PasscodeHasher.hash(pin: "123456", salt: salt1)
        let h2 = PasscodeHasher.hash(pin: "123456", salt: salt1)
        let h3 = PasscodeHasher.hash(pin: "123456", salt: salt2)
        XCTAssertEqual(h1, h2)
        XCTAssertNotEqual(h1, h3)
        XCTAssertEqual(h1.count, 64) // SHA-256 hex
    }

    func test_PIN入力バリデーションは半角数字6桁のみ受理() {
        XCTAssertTrue(PasscodeInputValidator.isValid("000000"))
        XCTAssertTrue(PasscodeInputValidator.isValid("987654"))
        XCTAssertFalse(PasscodeInputValidator.isValid(""))
        XCTAssertFalse(PasscodeInputValidator.isValid("12345"))
        XCTAssertFalse(PasscodeInputValidator.isValid("1234567"))
        XCTAssertFalse(PasscodeInputValidator.isValid("12345a"))
        XCTAssertFalse(PasscodeInputValidator.isValid("１２３４５６"))
    }

    @MainActor
    func test_初期状態は無効_有効化_検証_変更_無効化が通る() throws {
        let store = InMemoryPasscodeStore()
        XCTAssertFalse(store.isEnabled())

        try store.enable(pin: "123456")
        XCTAssertTrue(store.isEnabled())
        XCTAssertTrue(store.verify(pin: "123456"))
        XCTAssertFalse(store.verify(pin: "000000"))

        try store.change(currentPin: "123456", newPin: "654321")
        XCTAssertTrue(store.verify(pin: "654321"))
        XCTAssertFalse(store.verify(pin: "123456"))

        try store.disable(currentPin: "654321")
        XCTAssertFalse(store.isEnabled())
    }

    @MainActor
    func test_誤ったcurrentPinでは変更も無効化もできない() throws {
        let store = InMemoryPasscodeStore()
        try store.enable(pin: "123456")
        XCTAssertThrowsError(try store.disable(currentPin: "000000")) { e in
            guard case PasscodeStoreError.wrongCurrentPin = e else {
                return XCTFail("想定外のエラー: \(e)")
            }
        }
        XCTAssertThrowsError(try store.change(currentPin: "000000", newPin: "999999")) { e in
            guard case PasscodeStoreError.wrongCurrentPin = e else {
                return XCTFail("想定外のエラー: \(e)")
            }
        }
    }

    @MainActor
    func test_PasscodeGateは初期で未設定なら解除_設定済みならロック() {
        let empty = InMemoryPasscodeStore()
        XCTAssertFalse(PasscodeGate(store: empty).isLocked)

        let enabled = InMemoryPasscodeStore()
        try? enabled.enable(pin: "123456")
        let gate = PasscodeGate(store: enabled)
        XCTAssertTrue(gate.isLocked)

        gate.tryUnlock(with: "000000")
        XCTAssertTrue(gate.isLocked) // 誤入力ではロック維持
        gate.tryUnlock(with: "123456")
        XCTAssertFalse(gate.isLocked)

        gate.lockIfEnabled() // バックグラウンド復帰相当
        XCTAssertTrue(gate.isLocked)
    }

    @MainActor
    func test_Keychain実装の往復_保存_検証_削除() throws {
        // 既存エントリが残らないよう service を一意にする
        let unique = "com.fumiyasac.minimumkakeibo.passcode.test.\(UUID().uuidString)"
        let store = KeychainPasscodeStore(service: unique, account: "test")
        defer { try? store.disable(currentPin: "444444"); try? store.disable(currentPin: "123456") }

        XCTAssertFalse(store.isEnabled())
        try store.enable(pin: "123456")
        XCTAssertTrue(store.isEnabled())
        XCTAssertTrue(store.verify(pin: "123456"))
        XCTAssertFalse(store.verify(pin: "999999"))
        try store.change(currentPin: "123456", newPin: "444444")
        XCTAssertTrue(store.verify(pin: "444444"))
        try store.disable(currentPin: "444444")
        XCTAssertFalse(store.isEnabled())
    }
}
