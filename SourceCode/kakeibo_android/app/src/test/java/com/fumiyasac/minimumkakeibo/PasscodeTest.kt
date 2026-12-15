package com.fumiyasac.minimumkakeibo

import com.fumiyasac.minimumkakeibo.domain.passcode.InMemoryPasscodeStore
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeHasher
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeInputValidator
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeStoreException
import com.fumiyasac.minimumkakeibo.ui.passcode.PasscodeGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Keystore 実装は Android framework stub に依存するため JVM では走らせない。
 * ドメインロジック（ハッシュ化・ストア・ゲート）のみ検証する。
 * iOS 側 PasscodeTests と同じ性質をカバー。
 */
class PasscodeTest {

    @Test
    fun `同じPINと同じソルトは同じハッシュ_異なるソルトなら異なるハッシュ`() {
        val salt1 = "00112233445566778899aabbccddeeff"
        val salt2 = "ff112233445566778899aabbccddeeff"
        val h1 = PasscodeHasher.hash("123456", salt1)
        val h2 = PasscodeHasher.hash("123456", salt1)
        val h3 = PasscodeHasher.hash("123456", salt2)
        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
        assertEquals(64, h1.length)
    }

    @Test
    fun `PIN入力バリデーションは半角数字6桁のみ受理`() {
        assertTrue(PasscodeInputValidator.isValid("000000"))
        assertTrue(PasscodeInputValidator.isValid("987654"))
        assertFalse(PasscodeInputValidator.isValid(""))
        assertFalse(PasscodeInputValidator.isValid("12345"))
        assertFalse(PasscodeInputValidator.isValid("1234567"))
        assertFalse(PasscodeInputValidator.isValid("12345a"))
        assertFalse(PasscodeInputValidator.isValid("１２３４５６"))
    }

    @Test
    fun `初期状態は無効_有効化_検証_変更_無効化が通る`() {
        val store = InMemoryPasscodeStore()
        assertFalse(store.isEnabled())
        store.enable("123456")
        assertTrue(store.isEnabled())
        assertTrue(store.verify("123456"))
        assertFalse(store.verify("000000"))
        store.change("123456", "654321")
        assertTrue(store.verify("654321"))
        assertFalse(store.verify("123456"))
        store.disable("654321")
        assertFalse(store.isEnabled())
    }

    @Test
    fun `誤ったcurrentPinでは変更も無効化もできない`() {
        val store = InMemoryPasscodeStore()
        store.enable("123456")
        try {
            store.disable("000000")
            throw AssertionError("想定外: disable が通った")
        } catch (e: PasscodeStoreException.WrongCurrentPin) { /* OK */ }
        try {
            store.change("000000", "999999")
            throw AssertionError("想定外: change が通った")
        } catch (e: PasscodeStoreException.WrongCurrentPin) { /* OK */ }
    }

    @Test
    fun `PasscodeGateは初期で未設定なら解除_設定済みならロック`() {
        val empty = InMemoryPasscodeStore()
        assertFalse(PasscodeGate(empty).isLocked)

        val enabled = InMemoryPasscodeStore()
        enabled.enable("123456")
        val gate = PasscodeGate(enabled)
        assertTrue(gate.isLocked)

        gate.tryUnlock("000000")
        assertTrue(gate.isLocked) // 誤入力ではロック維持
        gate.tryUnlock("123456")
        assertFalse(gate.isLocked)

        gate.lockIfEnabled() // バックグラウンド復帰相当
        assertTrue(gate.isLocked)
    }
}
