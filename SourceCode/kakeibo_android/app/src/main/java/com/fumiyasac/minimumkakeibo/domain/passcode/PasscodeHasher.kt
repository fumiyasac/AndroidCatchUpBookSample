package com.fumiyasac.minimumkakeibo.domain.passcode

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * パスコードのソルト付きハッシュ。iOS 側 PasscodeHasher と同じ仕様。
 * - ハッシュ: SHA-256(salt || pin) → hex 文字列
 * - ソルト: 16 バイトのランダム値 → hex 文字列
 *
 * PIN 平文は保存しない。暗号化して保存するのはこのハッシュと salt だけで、有効かどうかは保存された値の有無で判定する。
 */
object PasscodeHasher {

    const val SALT_BYTE_LENGTH = 16

    fun makeSalt(): String {
        val bytes = ByteArray(SALT_BYTE_LENGTH)
        SecureRandom().nextBytes(bytes)
        return bytes.toHex()
    }

    fun hash(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val saltBytes = salt.hexToBytes()
        digest.update(saltBytes)
        digest.update(pin.toByteArray(Charsets.UTF_8))
        return digest.digest().toHex()
    }

    private fun ByteArray.toHex(): String =
        joinToString("") { "%02x".format(it) }

    private fun String.hexToBytes(): ByteArray {
        require(length % 2 == 0) { "hex length must be even" }
        val result = ByteArray(length / 2)
        for (i in indices step 2) {
            val hi = Character.digit(this[i], 16)
            val lo = Character.digit(this[i + 1], 16)
            require(hi >= 0 && lo >= 0) { "invalid hex" }
            result[i / 2] = ((hi shl 4) or lo).toByte()
        }
        return result
    }
}

object PasscodeInputValidator {
    const val DIGITS = 6
    fun isValid(raw: String): Boolean =
        raw.length == DIGITS && raw.all { it in '0'..'9' }
}
