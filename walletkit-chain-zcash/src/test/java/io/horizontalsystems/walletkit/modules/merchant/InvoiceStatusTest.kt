package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord
import org.junit.Assert.assertEquals
import org.junit.Test

class InvoiceStatusTest {

    private val invoice = invoice(zatoshi = 1_000_000)

    @Test
    fun `waits for a payment sent in time a while after the time to pay`() {
        assertEquals(InvoiceStatus.Waiting(900), status(invoice, NOW))
        assertEquals(InvoiceStatus.Waiting(1), status(invoice, invoice.expiresAt - 1))
        assertEquals(InvoiceStatus.Waiting(0), status(invoice, invoice.expiresAt))
        assertEquals(InvoiceStatus.Waiting(0), status(invoice, invoice.closesAt - 1))
        assertEquals(InvoiceStatus.Expired, status(invoice, invoice.closesAt))
        assertEquals(20 * 60L, invoice.closesAt - invoice.createdAt)
    }

    @Test
    fun `does not expire while the wallet catches up`() {
        val later = invoice.closesAt + 3_600

        assertEquals(InvoiceStatus.Waiting(0), status(invoice, later, isSynced = false))
        assertEquals(InvoiceStatus.Expired, status(invoice, later, isSynced = true))
    }

    @Test
    fun `canceled while nothing has arrived`() {
        assertEquals(InvoiceStatus.Canceled, status(invoice.copy(canceledAt = NOW)))
    }

    @Test
    fun `part of the price is an underpayment, also after the expiry`() {
        val part = invoice.copy(receivedZatoshi = 999_999, confirmedZatoshi = 999_999, minedHeight = 100)

        assertEquals(InvoiceStatus.Underpaid(1, canPayRest = true), status(part))
        assertEquals(InvoiceStatus.Underpaid(1, canPayRest = true), status(part, invoice.expiresAt - 1))
        assertEquals(InvoiceStatus.Underpaid(1, canPayRest = false), status(part, invoice.expiresAt))
        assertEquals(InvoiceStatus.Underpaid(1, canPayRest = false), status(part, invoice.closesAt + 1))
    }

    @Test
    fun `a canceled invoice does not ask for the rest of a payment`() {
        val part = invoice.copy(
            receivedZatoshi = 400_000,
            confirmedZatoshi = 400_000,
            minedHeight = 100,
            canceledAt = NOW + 60,
        )

        assertEquals(InvoiceStatus.Underpaid(600_000, canPayRest = false), status(part, NOW + 90))
    }

    @Test
    fun `the full price in the mempool is seen, not paid`() {
        assertEquals(InvoiceStatus.Seen, status(invoice.copy(receivedZatoshi = 1_000_000)))
    }

    @Test
    fun `not paid while a part of the price is unconfirmed`() {
        val partlyMined = invoice.copy(receivedZatoshi = 1_000_000, confirmedZatoshi = 999_999, minedHeight = 100)

        assertEquals(InvoiceStatus.Seen, status(partlyMined))
    }

    @Test
    fun `paid once the price is in a block`() {
        val paid = invoice.copy(receivedZatoshi = 1_000_000, confirmedZatoshi = 1_000_000, minedHeight = 100)

        assertEquals(InvoiceStatus.Paid(confirmations = 1, overpaidZatoshi = 0), status(paid, chainTip = 100))
        assertEquals(InvoiceStatus.Paid(confirmations = 10, overpaidZatoshi = 0), status(paid, chainTip = 109))
        assertEquals(InvoiceStatus.Paid(confirmations = 1, overpaidZatoshi = 0), status(paid, chainTip = null))
    }

    @Test
    fun `a large sale is paid only three blocks deep`() {
        val paid = invoice.copy(
            receivedZatoshi = 1_000_000,
            confirmedZatoshi = 1_000_000,
            minedHeight = 100,
            requiredConfirmations = 3,
        )

        assertEquals(InvoiceStatus.Confirming(confirmations = 1, required = 3), status(paid, chainTip = 100))
        assertEquals(InvoiceStatus.Confirming(confirmations = 2, required = 3), status(paid, chainTip = 101))
        assertEquals(InvoiceStatus.Paid(confirmations = 3), status(paid, chainTip = 102))
        // Until the chain tip is known, one block is all that can be told.
        assertEquals(InvoiceStatus.Confirming(confirmations = 1, required = 3), status(paid, chainTip = null))
    }

    @Test
    fun `money that arrived is shown on a canceled or expired invoice`() {
        val paid = invoice.copy(
            canceledAt = NOW,
            receivedZatoshi = 1_500_000,
            confirmedZatoshi = 1_500_000,
            minedHeight = 100,
        )

        assertEquals(
            InvoiceStatus.Paid(confirmations = 1, overpaidZatoshi = 500_000),
            status(paid, invoice.expiresAt + 1, chainTip = 100),
        )
    }

    @Test
    fun `an accepted underpayment is paid once it is in a block`() {
        val accepted = invoice.copy(receivedZatoshi = 900_000, acceptedAt = NOW, acceptedZatoshi = 900_000)

        assertEquals(InvoiceStatus.Seen, status(accepted))
        assertEquals(
            InvoiceStatus.Paid(confirmations = 1, forgivenZatoshi = 100_000),
            status(accepted.copy(confirmedZatoshi = 900_000, minedHeight = 100)),
        )
    }

    @Test
    fun `returning the difference leaves the sale paid with nothing more to return`() {
        val returned = invoice.copy(
            receivedZatoshi = 1_500_000,
            confirmedZatoshi = 1_500_000,
            minedHeight = 100,
            refundedZatoshi = 490_000,
            refundFeeZatoshi = 10_000,
        )

        assertEquals(InvoiceStatus.Paid(confirmations = 1), status(returned))
    }

    @Test
    fun `returning everything ends the sale`() {
        val underpaid = invoice.copy(receivedZatoshi = 500_000, confirmedZatoshi = 500_000, minedHeight = 100)
        val returned = underpaid.copy(refundedZatoshi = 490_000, refundFeeZatoshi = 10_000)

        assertEquals(InvoiceStatus.Refunded, status(returned))
        assertEquals(InvoiceStatus.Refunded, status(returned.copy(acceptedAt = NOW, acceptedZatoshi = returned.receivedZatoshi)))
    }

    @Test
    fun `a customer who pays again after a refund is not lost sight of`() {
        val again = invoice.copy(
            receivedZatoshi = 1_000_000,
            confirmedZatoshi = 1_000_000,
            minedHeight = 100,
            refundedZatoshi = 490_000,
            refundFeeZatoshi = 10_000,
        )

        assertEquals(InvoiceStatus.Underpaid(490_000), status(again))
    }

    private fun status(
        invoice: MerchantInvoiceRecord,
        now: Long = NOW,
        chainTip: Long? = null,
        isSynced: Boolean = true,
    ) = InvoiceStatus.of(invoice, now, chainTip, isSynced)
}
