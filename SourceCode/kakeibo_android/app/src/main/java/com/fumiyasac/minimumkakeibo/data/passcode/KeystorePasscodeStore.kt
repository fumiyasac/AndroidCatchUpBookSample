package com.fumiyasac.minimumkakeibo.data.passcode

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeInputValidator
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeStore
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeStoreException
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeVerifier
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AndroidKeyStore 管理の AES/GCM 鍵で検証情報 {salt, hash} を暗号化し、
 * アプリ専用領域（filesDir/passcode.bin）に書き込む実装。
 *
 * 平文の PIN は決して保存しない。ログにも出さない。鍵は AndroidKeyStore の
 * TEE 領域で管理され、鍵マテリアルは端末外に出ない。
 */
class KeystorePasscodeStore(context: Context) : PasscodeStore {

    private val filesDir: File = context.applicationContext.filesDir
    private val storageFile: File = File(filesDir, "passcode.bin")
    private val keyAlias = "minimum_kakeibo_passcode_key_v1"

    override fun isEnabled(): Boolean = loadVerifier() != null

    override fun enable(pin: String) {
        if (!PasscodeInputValidator.isValid(pin)) throw PasscodeStoreException.InvalidPin
        saveVerifier(PasscodeVerifier.make(pin))
    }

    override fun disable(currentPin: String) {
        val v = loadVerifier() ?: throw PasscodeStoreException.NotEnabled
        if (!v.matches(currentPin)) throw PasscodeStoreException.WrongCurrentPin
        if (storageFile.exists()) storageFile.delete()
    }

    override fun change(currentPin: String, newPin: String) {
        val v = loadVerifier() ?: throw PasscodeStoreException.NotEnabled
        if (!v.matches(currentPin)) throw PasscodeStoreException.WrongCurrentPin
        if (!PasscodeInputValidator.isValid(newPin)) throw PasscodeStoreException.InvalidPin
        saveVerifier(PasscodeVerifier.make(newPin))
    }

    override fun verify(pin: String): Boolean = loadVerifier()?.matches(pin) == true

    // -------- internals --------

    @Serializable
    private data class StoredPayload(val salt: String, val hash: String)

    private val json = Json { ignoreUnknownKeys = true }

    private fun loadVerifier(): PasscodeVerifier? {
        if (!storageFile.exists()) return null
        return try {
            val raw = storageFile.readBytes()
            // 先頭 12B は IV、残りが暗号文 + 認証タグ
            if (raw.size <= GCM_IV_LENGTH) return null
            val iv = raw.copyOfRange(0, GCM_IV_LENGTH)
            val cipherText = raw.copyOfRange(GCM_IV_LENGTH, raw.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
            val plain = cipher.doFinal(cipherText)
            val payload = json.decodeFromString(StoredPayload.serializer(), String(plain, Charsets.UTF_8))
            PasscodeVerifier(payload.salt, payload.hash)
        } catch (e: Throwable) {
            throw PasscodeStoreException.Persistence(e.message ?: "decrypt failed")
        }
    }

    private fun saveVerifier(verifier: PasscodeVerifier) {
        try {
            val plain = json.encodeToString(
                StoredPayload.serializer(),
                StoredPayload(verifier.salt, verifier.hash)
            ).toByteArray(Charsets.UTF_8)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val cipherText = cipher.doFinal(plain)
            val iv = cipher.iv // 12B
            val out = ByteArray(iv.size + cipherText.size)
            System.arraycopy(iv, 0, out, 0, iv.size)
            System.arraycopy(cipherText, 0, out, iv.size, cipherText.size)
            storageFile.writeBytes(out)
        } catch (e: Throwable) {
            throw PasscodeStoreException.Persistence(e.message ?: "encrypt failed")
        }
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_IV_LENGTH = 12
        const val GCM_TAG_LENGTH_BITS = 128
    }
}
