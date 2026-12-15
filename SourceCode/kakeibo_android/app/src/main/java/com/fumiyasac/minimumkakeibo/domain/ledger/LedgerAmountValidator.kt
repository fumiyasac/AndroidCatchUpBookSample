package com.fumiyasac.minimumkakeibo.domain.ledger

/**
 * 金額入力のバリデーション。半角数字・1以上・9,999,999,999 以下の整数のみ受理。
 * ledger-test-cases.json の amountValidation と対応。
 */
object LedgerAmountValidator {

    sealed interface Result {
        data class Success(val value: Long) : Result
        data class Failure(val message: String) : Result
    }

    const val MAX: Long = 9_999_999_999L

    fun validate(raw: String): Result {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return Result.Failure("金額を入力してください")
        if (trimmed.any { !it.isAsciiDigit() }) {
            return Result.Failure("金額は半角の正の整数で入力してください")
        }
        val value = trimmed.toLongOrNull() ?: return Result.Failure("金額の桁数が大きすぎます")
        if (value < 1) return Result.Failure("金額は 1 円以上を入力してください")
        if (value > MAX) return Result.Failure("金額が大きすぎます")
        return Result.Success(value)
    }

    private fun Char.isAsciiDigit(): Boolean = this in '0'..'9'
}
