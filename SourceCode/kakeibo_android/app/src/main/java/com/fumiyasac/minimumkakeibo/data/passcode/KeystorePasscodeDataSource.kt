package com.fumiyasac.minimumkakeibo.data.passcode

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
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
 * AndroidKeyStore の AES/GCM 鍵で `{salt, hash}` を暗号化し、
 * アプリ専用領域の `filesDir/passcode.bin` に読み書きする DataSource。
 * 4 層 MVVM の最下層で、ビジネスルール（PIN バリデーション・現在 PIN 照合）は上位の Repository に委ねる。
 *
 * 平文 PIN は書き込まない。鍵は AndroidKeyStore が保持し、アプリへは取り出せない（TEE などに置かれるかは端末による）。
 */
class KeystorePasscodeDataSource(context: Context) {

    private val storageFile: File = File(context.applicationContext.filesDir, "passcode.bin")
    private val keyAlias = "minimum_kakeibo_passcode_key_v1"
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class StoredPayload(val salt: String, val hash: String)

    /** 暗号化された検証情報を復号して返す。無ければ null。復号や変換に失敗した場合は例外を投げる。 */
    fun read(): PasscodeVerifier? {
        if (!storageFile.exists()) return null
        return try {
            val raw = storageFile.readBytes()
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

    /** 検証情報を AES/GCM で暗号化し、先頭 12B IV + 暗号文+認証タグ の形で保存する。 */
    fun write(verifier: PasscodeVerifier) {
        try {
            val plain = json.encodeToString(
                StoredPayload.serializer(),
                StoredPayload(verifier.salt, verifier.hash)
            ).toByteArray(Charsets.UTF_8)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val cipherText = cipher.doFinal(plain)
            val iv = cipher.iv
            val out = ByteArray(iv.size + cipherText.size)
            System.arraycopy(iv, 0, out, 0, iv.size)
            System.arraycopy(cipherText, 0, out, iv.size, cipherText.size)
            storageFile.writeBytes(out)
        } catch (e: Throwable) {
            throw PasscodeStoreException.Persistence(e.message ?: "encrypt failed")
        }
    }

    /** 保存された検証情報を消す。存在しなければ何もしない。 */
    fun delete() {
        if (storageFile.exists()) storageFile.delete()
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
