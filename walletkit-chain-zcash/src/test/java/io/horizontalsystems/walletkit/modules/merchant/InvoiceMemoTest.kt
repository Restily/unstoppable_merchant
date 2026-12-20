package io.horizontalsystems.walletkit.modules.merchant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InvoiceMemoTest {

    @Test
    fun `a refund names its invoice, and a payment is not taken for one`() {
        assertEquals("AAAA2222", InvoiceMemo.refundReference(InvoiceMemo.composeRefund("AAAA2222")))
        assertNull(InvoiceMemo.refundReference(InvoiceMemo.compose("AAAA2222", "Refund")))
        assertNull(InvoiceMemo.refundReference("No Refund INV-AAAA2222"))
    }

    @Test
    fun `a composed memo names its invoice`() {
        val reference = InvoiceMemo.newReference()

        assertEquals(setOf(reference), InvoiceMemo.references(InvoiceMemo.compose(reference, null)))
        assertEquals(setOf(reference), InvoiceMemo.references(InvoiceMemo.compose(reference, "Латте, 2 шт.")))
    }

    @Test
    fun `a reference is found inside a text of the payer`() {
        assertEquals(setOf("AAAA2222"), InvoiceMemo.references("Thanks! INV-AAAA2222, keep the change"))
    }

    @Test
    fun `text that only looks like a reference is not one`() {
        assertTrue(InvoiceMemo.references("INV-AAAA222 INV-AAAA22223 INV-AAAA222O aaaa2222").isEmpty())
    }

    @Test
    fun `a memo fits the field and no character is cut in half`() {
        val memo = InvoiceMemo.compose("AAAA2222", "☕".repeat(400) + "😀".repeat(400))

        assertTrue(memo.toByteArray().size <= 512)
        assertEquals(memo, String(memo.toByteArray()))
    }

    @Test
    fun `a refund receipt fits the field and keeps the line that names the sale`() {
        val memo = InvoiceMemo.composeRefund("AAAA2222", listOf("Order: " + "☕".repeat(400), "Returned: 1 ZEC"))

        assertTrue(memo.toByteArray().size <= 512)
        assertTrue(memo.startsWith("Refund INV-AAAA2222\n"))
        assertEquals("AAAA2222", InvoiceMemo.refundReference(memo))
    }

    @Test
    fun `references do not repeat`() {
        assertEquals(1_000, List(1_000) { InvoiceMemo.newReference() }.toSet().size)
    }
}
