package io.horizontalsystems.walletkit.modules.merchant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class InvoiceSplitTest {

    @Test
    fun `one part is the whole sale`() {
        val parts = InvoiceSplit.split(BigDecimal("6000"), 2_000_000, 1)

        assertEquals(listOf(InvoiceSplit.Part(BigDecimal("6000"), 2_000_000)), parts)
    }

    @Test
    fun `equal parts add up to the sale`() {
        val parts = InvoiceSplit.split(BigDecimal("6000"), 2_000_100, 3)!!

        assertEquals(3, parts.size)
        assertEquals(BigDecimal("6000.00"), parts.sumOf { it.fiatAmount })
        assertEquals(2_000_100, parts.sumOf { it.zatoshi })
        assertEquals(listOf(666_700L, 666_700L, 666_700L), parts.map { it.zatoshi })
    }

    @Test
    fun `what does not divide goes to the first part`() {
        val parts = InvoiceSplit.split(BigDecimal("100"), 1_000_000, 3)!!

        assertEquals(listOf("33.34", "33.33", "33.33"), parts.map { it.fiatAmount.toPlainString() })
        assertEquals(listOf(333_400L, 333_300L, 333_300L), parts.map { it.zatoshi })
        assertEquals(BigDecimal("100.00"), parts.sumOf { it.fiatAmount })
        assertEquals(1_000_000, parts.sumOf { it.zatoshi })
    }

    @Test
    fun `parts keep six decimals of ZEC`() {
        val parts = InvoiceSplit.split(BigDecimal("7"), 1_234_500, 4)!!

        parts.forEach { assertEquals(0L, it.zatoshi % 100) }
        assertEquals(1_234_500, parts.sumOf { it.zatoshi })
    }

    @Test
    fun `a part too small to pay is refused`() {
        assertNull(InvoiceSplit.split(BigDecimal("100"), 30_000, 4))
    }

    @Test
    fun `a part below a cent is refused`() {
        assertNull(InvoiceSplit.split(BigDecimal("0.05"), 10_000_000, 10))
    }

    @Test
    fun `the number of parts is limited`() {
        assertNull(InvoiceSplit.split(BigDecimal("100"), 10_000_000, 0))
        assertNull(InvoiceSplit.split(BigDecimal("100"), 10_000_000, InvoiceSplit.MAX_PARTS + 1))
    }
}
