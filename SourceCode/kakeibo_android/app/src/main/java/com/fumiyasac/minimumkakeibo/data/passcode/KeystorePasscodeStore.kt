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
 * を担う。ViewModel は `PasscodeStore` interface にのみ依存する。
 *
 * 書籍サンプルでは `PasscodeStore` という interface 名を維持しているが、
 * 位置付けは 4 層 MVVM の Repository レイヤである。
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
