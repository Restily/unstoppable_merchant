package io.horizontalsystems.walletkit.modules.merchant

import org.junit.Assert.assertEquals
import org.junit.Test

class PaidInvoiceWatcherTest {

    private val watcher = PaidInvoiceWatcher()

    @Test
    fun `sales paid before the screen opened are not announced`() {
        assertEquals(emptyList<MerchantInvoice>(), watcher.newlyPaid(listOf(sale("a", paid = true))))
    }

    @Test
    fun `a sale is announced once, when it becomes paid`() {
        watcher.newlyPaid(listOf(sale("a", paid = false)))

        val paid = sale("a", paid = true)
        assertEquals(listOf(paid), watcher.newlyPaid(listOf(paid)))
        assertEquals(emptyList<MerchantInvoice>(), watcher.newlyPaid(listOf(paid)))
    }

    @Test
    fun `each part of a split is announced when it is paid`() {
        watcher.newlyPaid(listOf(sale("a", paid = false), sale("b", paid = false)))

        val first = sale("a", paid = true)
        assertEquals(listOf(first), watcher.newlyPaid(listOf(first, sale("b", paid = false))))

        val second = sale("b", paid = true)
        assertEquals(listOf(second), watcher.newlyPaid(listOf(first, second)))
    }

    @Test
    fun `an underpayment the merchant accepted is no news`() {
        watcher.newlyPaid(listOf(sale("a", paid = false)))

        val accepted = MerchantInvoice(invoice(id = "a"), InvoiceStatus.Paid(1, forgivenZatoshi = 100_000))
        assertEquals(emptyList<MerchantInvoice>(), watcher.newlyPaid(listOf(accepted)))
    }

    private fun sale(id: String, paid: Boolean) = MerchantInvoice(
        invoice(id = id),
        if (paid) InvoiceStatus.Paid(confirmations = 1) else InvoiceStatus.Waiting(600),
    )
}
