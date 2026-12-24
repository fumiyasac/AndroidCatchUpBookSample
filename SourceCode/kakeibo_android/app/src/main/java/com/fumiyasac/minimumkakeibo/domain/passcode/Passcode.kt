package com.fumiyasac.minimumkakeibo.domain.passcode

/** AndroidKeyStore の鍵で暗号化して保存する検証情報。PIN 平文は含めない。 */
data class PasscodeVerifier(val salt: String, val hash: String) {
    fun matches(pin: String): Boolean =
        PasscodeHasher.hash(pin, salt) == hash

    companion object {
        fun make(pin: String): PasscodeVerifier {
            val salt = PasscodeHasher.makeSalt()
            return PasscodeVerifier(salt = salt, hash = PasscodeHasher.hash(pin, salt))
        }
    }
}

/** パスコードの永続化口。本番は Keystore 実装、テストは InMemory 実装を差す。 */
interface PasscodeStore {
    fun isEnabled(): Boolean
    fun enable(pin: String)
    fun disable(currentPin: String)
    fun change(currentPin: String, newPin: String)
    fun verify(pin: String): Boolean
}

sealed class PasscodeStoreException(msg: String) : Exception(msg) {
    data object InvalidPin : PasscodeStoreException("パスコードは半角数字6桁で入力してください。")
    data object WrongCurrentPin : PasscodeStoreException("現在のパスコードが違います。")
    data object NotEnabled : PasscodeStoreException("パスコードは設定されていません。")
    data class Persistence(val reason: String) : PasscodeStoreException("保存に失敗しました: $reason")
}

/** 単体テスト用のインメモリ実装。 */
class InMemoryPasscodeStore(initial: PasscodeVerifier? = null) : PasscodeStore {
    private var verifier: PasscodeVerifier? = initial

    override fun isEnabled(): Boolean = verifier != null

    override fun enable(pin: String) {
        if (!PasscodeInputValidator.isValid(pin)) throw PasscodeStoreException.InvalidPin
        verifier = PasscodeVerifier.make(pin)
    }

    override fun disable(currentPin: String) {
        requireMatch(currentPin)
        verifier = null
    }

    override fun change(currentPin: String, newPin: String) {
        requireMatch(currentPin)
        if (!PasscodeInputValidator.isValid(newPin)) throw PasscodeStoreException.InvalidPin
        verifier = PasscodeVerifier.make(newPin)
    }

    override fun verify(pin: String): Boolean = verifier?.matches(pin) == true

    private fun requireMatch(pin: String) {
        val v = verifier ?: throw PasscodeStoreException.NotEnabled
        if (!v.matches(pin)) throw PasscodeStoreException.WrongCurrentPin
    }
}
