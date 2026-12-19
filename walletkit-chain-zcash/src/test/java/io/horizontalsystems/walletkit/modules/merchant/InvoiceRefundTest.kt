package io.horizontalsystems.walletkit.modules.merchant

import cash.z.ecc.android.sdk.model.Proposal
import io.horizontalsystems.walletkit.core.adapters.zcash.ISendZcashAdapter
import io.horizontalsystems.walletkit.core.adapters.zcash.ZcashAdapter.ZCashAddressType
import io.horizontalsystems.walletkit.modules.merchant.InvoiceRefund.Scope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class InvoiceRefundTest {

    private val wallet = FakeWallet()

    @Test
    fun `the difference comes back less the fee`() {
        // Asked for 0.017, paid 0.03, at a fee of 0.0001.
        val invoice = paid(due = 1_700_000, received = 3_000_000)

        assertEquals(
            RefundResult.Ready(BigDecimal("0.0129"), "Refund INV-AAAA2222"),
            prepare(invoice, Scope.Overpayment),
        )
    }

    @Test
    fun `the whole payment can be returned`() {
        val invoice = paid(due = 1_700_000, received = 1_000_000)

        assertNull(InvoiceRefund.due(invoice, Scope.Overpayment))
        assertEquals(RefundResult.Ready(BigDecimal("0.0099"), "Refund INV-AAAA2222"), prepare(invoice, Scope.Everything))
    }

    @Test
    fun `an overpayment the fee would eat is not returned`() {
        assertNull(InvoiceRefund.due(paid(due = 1_000_000, received = 1_010_000), Scope.Overpayment))

        wallet.fee = BigDecimal("0.0002")
        assertEquals(
            RefundResult.TooSmall,
            prepare(paid(due = 1_000_000, received = 1_015_000), Scope.Overpayment),
        )
    }

    @Test
    fun `nothing is returned before it is in a block`() {
        val invoice = paid(due = 1_000_000, received = 2_000_000)
        val pending = invoice.copy(record = invoice.record.copy(confirmedZatoshi = 1_000_000))

        assertNull(InvoiceRefund.due(pending, Scope.Overpayment))
        assertNull(InvoiceRefund.due(pending, Scope.Everything))
    }

    @Test
    fun `nothing is returned twice`() {
        val invoice = paid(due = 1_000_000, received = 2_000_000) {
            it.copy(refundedZatoshi = 990_000, refundFeeZatoshi = 10_000)
        }

        assertNull(InvoiceRefund.due(invoice, Scope.Overpayment))
        assertEquals(1_000_000L, InvoiceRefund.due(invoice, Scope.Everything))
    }

    @Test
    fun `a refund goes to shielded addresses only`() {
        wallet.type = ZCashAddressType.Transparent

        assertEquals(RefundResult.NotShielded, prepare(paid(1_000_000, 2_000_000), Scope.Overpayment))
    }

    @Test
    fun `a refund waits until the money can be spent`() {
        wallet.availableBalance = BigDecimal("0.00999999")

        assertEquals(RefundResult.NotSpendable, prepare(paid(1_000_000, 2_000_000), Scope.Overpayment))
    }

    @Test
    fun `the reply address is taken only when there is exactly one`() {
        val address = "u1" + "q".repeat(100)
        val other = "utest1" + "z".repeat(100)

        assertEquals(address, InvoiceRefund.replyAddress(listOf("INV-AAAA2222", "Reply-To:\n$address")))
        assertEquals(other, InvoiceRefund.replyAddress(listOf(other, other)))
        assertNull(InvoiceRefund.replyAddress(listOf("$address $other")))
        assertNull(InvoiceRefund.replyAddress(listOf("INV-AAAA2222 u1 t1abc")))
    }

    private fun prepare(invoice: MerchantInvoice, scope: Scope) =
        runBlocking { InvoiceRefund.prepare(invoice, scope, wallet, "u1customer") }

    private class FakeWallet : ISendZcashAdapter {
        override var availableBalance = BigDecimal.ONE
        var type = ZCashAddressType.Unified
        var fee = BigDecimal("0.0001")

        override suspend fun validate(address: String) = type
        override suspend fun fee(amount: BigDecimal, address: String, memo: String) = fee
        override suspend fun proposeTransfer(amount: BigDecimal, address: String, memo: String): Proposal =
            error("A refund is sent from the send screen")
        override suspend fun sendProposal(proposal: Proposal): String = error("A refund is sent from the send screen")
    }
}
