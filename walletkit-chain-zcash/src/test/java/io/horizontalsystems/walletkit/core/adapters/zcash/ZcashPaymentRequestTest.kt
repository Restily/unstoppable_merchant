package io.horizontalsystems.walletkit.core.adapters.zcash

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class ZcashPaymentRequestTest {

    @Test
    fun `the request names the address in the path and the memo in base64url`() {
        assertEquals(
            "zcash:u1abc?amount=0.004712&memo=SU5WLUFBQUEyMjIy",
            zcashPaymentRequest("u1abc", BigDecimal("0.00471200"), "INV-AAAA2222"),
        )
    }

    @Test
    fun `no exponent in the amount and no empty memo`() {
        assertEquals("zcash:u1abc?amount=100", zcashPaymentRequest("u1abc", BigDecimal("100.00000000"), ""))
    }

    @Test
    fun `the memo has neither padding nor characters of plain base64`() {
        assertEquals("zcash:u1abc?amount=1&memo=Pz8_Pj4-fg", zcashPaymentRequest("u1abc", BigDecimal.ONE, "???>>>~"))
    }
}
