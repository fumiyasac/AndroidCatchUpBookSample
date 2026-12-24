package com.fumiyasac.minimumkakeibo.data.passcode

import android.content.Context
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeInputValidator
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeStore
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeStoreException
import com.fumiyasac.minimumkakeibo.domain.passcode.PasscodeVerifier

/**
 * パスコードの Repository 実装。4 層 MVVM の Repository 層。
 * 永続化の実体は [KeystorePasscodeDataSource] に委譲し、ここでは
 *  - 入力バリデーション
 *  - 現在 PIN の照合
 *  - 変更／無効化のビジネスルール
 * を担う。`PasscodeGate` と設定画面は、`PasscodeStore` interface を通して利用する。
 *
 * 名前は `PasscodeStore` だが、ほかの `〜Repository` と同じく、
 * 4 層 MVVM の Repository 層に当たる。
 */
class KeystorePasscodeStore(
    private val dataSource: KeystorePasscodeDataSource
) : PasscodeStore {

    constructor(context: Context) : this(KeystorePasscodeDataSource(context))

    override fun isEnabled(): Boolean = dataSource.read() != null

    override fun enable(pin: String) {
        if (!PasscodeInputValidator.isValid(pin)) throw PasscodeStoreException.InvalidPin
        dataSource.write(PasscodeVerifier.make(pin))
    }

    override fun disable(currentPin: String) {
        val v = dataSource.read() ?: throw PasscodeStoreException.NotEnabled
        if (!v.matches(currentPin)) throw PasscodeStoreException.WrongCurrentPin
        dataSource.delete()
    }

    override fun change(currentPin: String, newPin: String) {
        val v = dataSource.read() ?: throw PasscodeStoreException.NotEnabled
        if (!v.matches(currentPin)) throw PasscodeStoreException.WrongCurrentPin
        if (!PasscodeInputValidator.isValid(newPin)) throw PasscodeStoreException.InvalidPin
        dataSource.write(PasscodeVerifier.make(newPin))
    }

    override fun verify(pin: String): Boolean = dataSource.read()?.matches(pin) == true
}
