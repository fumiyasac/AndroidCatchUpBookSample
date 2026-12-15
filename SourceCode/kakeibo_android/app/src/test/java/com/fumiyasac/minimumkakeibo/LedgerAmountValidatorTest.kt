package com.fumiyasac.minimumkakeibo

import com.fumiyasac.minimumkakeibo.domain.ledger.LedgerAmountValidator
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class LedgerAmountValidatorTest {

    @Test
    fun `空_ゼロ_負数_小数_全角_英字_範囲外は拒否される`() {
        val invalids = listOf("", "0", "-100", "1.5", "１２００", "abc", "10000000000")
        for (raw in invalids) {
            when (val r = LedgerAmountValidator.validate(raw)) {
                is LedgerAmountValidator.Result.Success -> fail("$raw は不正のはずだが ${r.value} として受理された")
                is LedgerAmountValidator.Result.Failure -> assertTrue(r.message.isNotEmpty())
            }
        }
    }

    @Test
    fun `1以上の整数は受理される`() {
        for (raw in listOf("1", "100", "1200", "9999999999")) {
            val r = LedgerAmountValidator.validate(raw)
            if (r !is LedgerAmountValidator.Result.Success) fail("$raw は有効のはずだが拒否された: $r")
        }
    }
}
