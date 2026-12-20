package io.horizontalsystems.walletkit.modules.merchant

import org.junit.Assert.assertEquals
import org.junit.Test

class PaymentWatcherTest {

    private val watcher = PaymentWatcher()

    @Test
    fun `sales paid before the screen opened are not announced`() {
        assertEquals(emptyList<MerchantInvoice>(), watcher.news(listOf(sale("a", paid = true))))
    }

    @Test
    fun `a sale is announced once, when it becomes paid`() {
        watcher.news(listOf(sale("a", paid = false)))

        val paid = sale("a", paid = true)
        assertEquals(listOf(paid), watcher.news(listOf(paid)))
        assertEquals(emptyList<MerchantInvoice>(), watcher.news(listOf(paid)))
    }

    @Test
    fun `each part of a split is announced when it is paid`() {
        watcher.news(listOf(sale("a", paid = false), sale("b", paid = false)))

        val first = sale("a", paid = true)
        assertEquals(listOf(first), watcher.news(listOf(first, sale("b", paid = false))))

        val second = sale("b", paid = true)
        assertEquals(listOf(second), watcher.news(listOf(first, second)))
    }

    @Test
    fun `an underpayment the merchant accepted is no news`() {
        watcher.news(listOf(sale("a", paid = false)))

        val accepted = MerchantInvoice(invoice(id = "a"), InvoiceStatus.Paid(1, forgivenZatoshi = 100_000))
        assertEquals(emptyList<MerchantInvoice>(), watcher.news(listOf(accepted)))
    }

    @Test
    fun `an underpayment is announced when it comes, and again when more comes`() {
        watcher.news(listOf(sale("a", paid = false)))

        val part = underpaid(received = 400_000)
        assertEquals(listOf(part), watcher.news(listOf(part)))
        assertEquals(emptyList<MerchantInvoice>(), watcher.news(listOf(part)))

        val more = underpaid(received = 700_000)
        assertEquals(listOf(more), watcher.news(listOf(more)))

        val paid = sale("a", paid = true)
        assertEquals(listOf(paid), watcher.news(listOf(paid)))
    }

    @Test
    fun `an underpayment from before the screen opened, or its refund, is no news`() {
        val part = underpaid(received = 400_000)
        assertEquals(emptyList<MerchantInvoice>(), watcher.news(listOf(part)))

        val refunded = part.copy(
            record = part.record.copy(refundedZatoshi = 200_000),
            status = InvoiceStatus.Underpaid(missingZatoshi = 800_000),
        )
        assertEquals(emptyList<MerchantInvoice>(), watcher.news(listOf(refunded)))
    }

    @Test
    fun `a paid sale that goes back to confirming is not announced again`() {
        watcher.news(listOf(sale("a", paid = false)))

        val paid = sale("a", paid = true)
        assertEquals(listOf(paid), watcher.news(listOf(paid)))

        // The wallet rewinds and scans the block again.
        val confirming = MerchantInvoice(invoice(id = "a"), InvoiceStatus.Confirming(confirmations = 1, required = 3))
        assertEquals(emptyList<MerchantInvoice>(), watcher.news(listOf(confirming)))
        assertEquals(emptyList<MerchantInvoice>(), watcher.news(listOf(paid)))
    }

    private fun underpaid(received: Long) = MerchantInvoice(
        invoice(id = "a").copy(receivedZatoshi = received),
        InvoiceStatus.Underpaid(missingZatoshi = 1_000_000 - received),
    )

    private fun sale(id: String, paid: Boolean) = MerchantInvoice(
        invoice(id = id),
        if (paid) InvoiceStatus.Paid(confirmations = 1) else InvoiceStatus.Waiting(600),
    )
}
