package io.horizontalsystems.walletkit.modules.merchant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import kotlin.random.Random

class InvoiceAmountTest {

    @Test
    fun `a price is converted and rounded up`() {
        // 1500 / 318392 = 0.0047111736...
        assertEquals(471_200L, zatoshi("1500", "318392"))
        assertEquals(1_000_000L, zatoshi("3000", "300000"))
    }

    @Test
    fun `the merchant is never asked to take less than the price`() {
        for (price in listOf("0.99", "3.50", "19.99", "1234.56", "99999.99")) {
            val rate = BigDecimal("683.75")
            val paid = InvoiceAmount.zec(InvoiceAmount.zatoshi(BigDecimal(price), rate)!!) * rate

            assertTrue("$price became $paid", paid >= BigDecimal(price))
        }
    }

    @Test
    fun `amounts that cannot be paid are refused`() {
        assertNull(zatoshi("0", "683.75"))
        assertNull(zatoshi("-1", "683.75"))
        assertNull(zatoshi("10", "0"))
        // Less than the fee to spend it
        assertNull(zatoshi("0.01", "683.75"))
        // More ZEC than there will ever be
        assertNull(zatoshi("999999999999", "0.01"))
    }

    @Test
    fun `a comma is a decimal point`() {
        assertTrue(NewSaleViewModel.isAmountInput("12,5"))
        assertFalse(NewSaleViewModel.isAmountInput("12,555"))
        assertFalse(NewSaleViewModel.isAmountInput("-1"))
        assertFalse(NewSaleViewModel.isAmountInput("1e9"))
        assertEquals(BigDecimal("12.5"), NewSaleViewModel.parseAmount("12,5"))
        assertNull(NewSaleViewModel.parseAmount(""))
        assertNull(NewSaleViewModel.parseAmount("."))
    }

    @Test
    fun `the amount is never worth less than the price`() {
        val random = Random(seed = 321)
        repeat(200_000) {
            // Prices up to a hundred million with cents, rates of a few to a million per ZEC.
            val price = BigDecimal.valueOf(random.nextLong(1, 10_000_000_000), 2)
            val rate = BigDecimal.valueOf(random.nextLong(100, 100_000_000), 2)
            val zatoshi = InvoiceAmount.zatoshi(price, rate) ?: return@repeat

            assertTrue("$price at $rate", InvoiceAmount.zec(zatoshi) * rate >= price)
        }
    }

    @Test
    fun `a cent past a whole amount is not lost to rounding`() {
        // 1,000,000 ZEC and a cent: the cent is past the 16th digit of the quotient.
        val price = BigDecimal("30000000000000.01")
        val rate = BigDecimal("30000000")

        assertEquals(100_000_000_000_100, InvoiceAmount.zatoshi(price, rate))
    }

    private fun zatoshi(price: String, rate: String) = InvoiceAmount.zatoshi(BigDecimal(price), BigDecimal(rate))
}
