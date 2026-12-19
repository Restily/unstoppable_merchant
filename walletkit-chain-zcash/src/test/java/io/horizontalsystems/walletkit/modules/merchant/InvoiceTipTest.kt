package io.horizontalsystems.walletkit.modules.merchant

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class InvoiceTipTest {

    @Test
    fun `a tip is a share of the price`() {
        assertEquals(0L, InvoiceTip.zatoshi(1_000_000, 0))
        assertEquals(50_000L, InvoiceTip.zatoshi(1_000_000, 5))
        assertEquals(100_000L, InvoiceTip.zatoshi(1_000_000, 10))
    }

    @Test
    fun `a tip keeps six decimals of ZEC and is rounded up`() {
        assertEquals(100_100L, InvoiceTip.zatoshi(1_000_100, 10))
        assertEquals(50_100L, InvoiceTip.zatoshi(1_000_100, 5))
    }

    @Test
    fun `a tip in the currency of the price has cents`() {
        assertEquals(BigDecimal("300.00"), InvoiceTip.fiat(BigDecimal("3000"), 10))
        assertEquals(BigDecimal("16.67"), InvoiceTip.fiat(BigDecimal("333.33"), 5))
        assertEquals(BigDecimal("0.00"), InvoiceTip.fiat(BigDecimal("3000"), 0))
    }

    @Test
    fun `the price is what is asked for without the tip`() {
        val record = invoice(zatoshi = 1_100_000).copy(tipPercent = 10, tipZatoshi = 100_000)

        assertEquals(1_000_000L, record.priceZatoshi)
        assertEquals(BigDecimal("3300.00"), record.totalFiat)
    }

    @Test
    fun `a typed tip is a whole percent up to a hundred`() {
        assertEquals(15, InvoiceTip.parsePercent("15"))
        assertEquals(0, InvoiceTip.parsePercent("0"))
        assertEquals(100, InvoiceTip.parsePercent("100"))
        assertEquals(null, InvoiceTip.parsePercent("101"))
        assertEquals(null, InvoiceTip.parsePercent("-5"))
        assertEquals(null, InvoiceTip.parsePercent("7.5"))
        assertEquals(null, InvoiceTip.parsePercent(""))
    }

    @Test
    fun `a typed tip is rounded up like the others`() {
        // 7% of 1,000,050 zatoshi is 70,003.5, rounded up to the next 100.
        assertEquals(70_100L, InvoiceTip.zatoshi(1_000_050, 7))
        assertEquals(1_000_000L, InvoiceTip.zatoshi(1_000_000, 100))
    }
}
