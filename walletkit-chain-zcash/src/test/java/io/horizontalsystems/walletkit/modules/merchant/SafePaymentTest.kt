package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class SafePaymentTest {

    private val defaults = SafePayment.DEFAULT_THRESHOLDS

    @Test
    fun `a sale from the threshold on waits for three blocks`() {
        assertEquals(1, SafePayment.confirmations(BigDecimal("24999.99"), MerchantCurrency.KZT, defaults))
        assertEquals(3, SafePayment.confirmations(BigDecimal("25000"), MerchantCurrency.KZT, defaults))
        assertEquals(3, SafePayment.confirmations(BigDecimal("50"), MerchantCurrency.USD, defaults))
        assertEquals(1, SafePayment.confirmations(BigDecimal("49.99"), MerchantCurrency.EUR, defaults))
    }

    @Test
    fun `the owner's thresholds are read back as they were written`() {
        val thresholds = defaults + (MerchantCurrency.USD to BigDecimal("250.50"))

        assertEquals("KZT=25000;USD=250.5;EUR=50", SafePayment.format(thresholds))
        assertEquals(
            BigDecimal("250.5"),
            SafePayment.parse(SafePayment.format(thresholds))[MerchantCurrency.USD]!!.stripTrailingZeros(),
        )
    }

    @Test
    fun `a missing or broken threshold falls back to its default`() {
        assertEquals(defaults, SafePayment.parse(null))
        assertEquals(defaults, SafePayment.parse("KZT=0;USD=x;GBP=5;broken"))
        assertEquals(BigDecimal("1000"), SafePayment.parse("KZT=1000")[MerchantCurrency.KZT])
    }
}
