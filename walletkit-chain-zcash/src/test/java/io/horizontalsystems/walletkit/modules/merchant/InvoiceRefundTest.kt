package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.core.adapters.zcash.IZcashRefundQuoteAdapter
import io.horizontalsystems.walletkit.core.adapters.zcash.ZcashAdapter.ZCashAddressType
import io.horizontalsystems.walletkit.core.storage.SecretString
import io.horizontalsystems.walletkit.modules.merchant.InvoiceRefund.Scope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class InvoiceRefundTest {

    private val wallet = FakeWallet()

    @Test
    fun `the difference comes back less the fee`() {
        // Asked for 0.017, paid 0.03, at a fee of 0.0001.
        val invoice = paid(due = 1_700_000, received = 3_000_000)

        val memo = "Refund INV-AAAA2222\n" +
            "Price: 3000 KZT = 0.017 ZEC\n" +
            "Received: 0.03 ZEC\n" +
            "Returned: 0.0129 ZEC\n" +
            "Network fee: 0.0001 ZEC"
        assertEquals(RefundResult.Ready(BigDecimal("0.0129"), memo), prepare(invoice, Scope.Overpayment))
    }

    @Test
    fun `the whole payment can be returned`() {
        val invoice = paid(due = 1_700_000, received = 1_000_000)

        assertNull(InvoiceRefund.due(invoice, Scope.Overpayment))
        val result = prepare(invoice, Scope.Everything) as RefundResult.Ready
        assertEquals(BigDecimal("0.0099"), result.amount)
        assertTrue(result.memo.endsWith("Received: 0.01 ZEC\nReturned: 0.0099 ZEC\nNetwork fee: 0.0001 ZEC"))
    }

    @Test
    fun `a sale paid in full can be returned, which ends it`() {
        val sale = paid(due = 1_700_000, received = 1_700_000)

        assertNull(InvoiceRefund.due(sale, Scope.Overpayment))
        val result = prepare(sale, Scope.Everything) as RefundResult.Ready
        assertEquals(BigDecimal("0.0169"), result.amount)

        val returned = sale.record.copy(refundedZatoshi = 1_690_000, refundFeeZatoshi = 10_000)
        assertEquals(InvoiceStatus.Refunded, InvoiceStatus.of(returned, NOW, chainTip = null))
    }

    @Test
    fun `the receipt names the item and is still found as the refund of its sale`() {
        val invoice = paid(due = 1_700_000, received = 3_000_000) { it.copy(note = SecretString("Latte")) }

        val memo = (prepare(invoice, Scope.Overpayment) as RefundResult.Ready).memo

        assertEquals("Order: Latte", memo.lines()[1])
        assertEquals("AAAA2222", InvoiceMemo.refundReference(memo))
    }

    @Test
    fun `the receipt shows the tip apart from the price`() {
        val invoice = paid(due = 1_100_000, received = 2_000_000) { it.copy(tipPercent = 10, tipZatoshi = 100_000) }

        val lines = (prepare(invoice, Scope.Overpayment) as RefundResult.Ready).memo.lines()

        assertEquals("Price: 3000 KZT = 0.01 ZEC", lines[1])
        assertEquals("Tip: 300 KZT = 0.001 ZEC", lines[2])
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
    fun `nothing is returned while the payment could still be undone`() {
        // A small price, so one block makes it paid, but it is the rest that would go back.
        val fresh = paid(due = 1_000_000, received = 90_000_000, confirmations = 2)

        assertTrue(fresh.status is InvoiceStatus.Paid)
        assertEquals(89_000_000L, InvoiceRefund.owed(fresh, Scope.Overpayment))
        assertNull(InvoiceRefund.due(fresh, Scope.Overpayment))
        assertNull(InvoiceRefund.due(fresh, Scope.Everything))
        assertEquals(RefundResult.Failed, prepare(fresh, Scope.Overpayment))
        assertEquals(89_000_000L, InvoiceRefund.due(fresh.copy(confirmations = 3), Scope.Overpayment))
    }

    @Test
    fun `a refund does not go to the shop's own address`() {
        wallet.own = "u1customer"

        assertEquals(RefundResult.OwnAddress, prepare(paid(1_000_000, 2_000_000), Scope.Overpayment))
    }

    @Test
    fun `an address of any invoice is the shop's own`() {
        prepare(paid(1_000_000, 2_000_000), Scope.Overpayment)

        assertEquals(setOf("u1invoice"), wallet.handedOut)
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
    fun `a sale tells what was returned for it`() {
        val difference = paid(due = 1_000_000, received = 1_500_000) {
            it.copy(refundedZatoshi = 490_000, refundFeeZatoshi = 10_000)
        }
        val everything = paid(due = 1_000_000, received = 1_000_000) {
            it.copy(refundedZatoshi = 990_000, refundFeeZatoshi = 10_000)
        }

        assertNull(InvoiceRefund.returned(paid(due = 1_000_000, received = 1_500_000)))
        assertEquals(Scope.Overpayment, InvoiceRefund.returned(difference))
        assertEquals(Scope.Everything, InvoiceRefund.returned(everything))
    }

    @Test
    fun `a sale paid again after its refund is not shown as returned`() {
        val again = paid(due = 1_000_000, received = 1_500_000) {
            it.copy(refundedZatoshi = 990_000, refundFeeZatoshi = 10_000)
        }

        assertNull(InvoiceRefund.returned(again))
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
    fun `the address is taken from what was scanned off the customer's phone`() {
        assertEquals("u1abc", InvoiceRefund.scannedAddress(" u1abc\n"))
        assertEquals("u1abc", InvoiceRefund.scannedAddress("zcash:u1abc?amount=1"))
        assertEquals("u1abc", InvoiceRefund.scannedAddress("ZCASH:u1abc"))
        assertEquals("u1abc", InvoiceRefund.scannedAddress("zcash:?address=u1abc&amount=1"))
        assertNull(InvoiceRefund.scannedAddress("zcash:?amount=1"))
        assertNull(InvoiceRefund.scannedAddress("  "))
    }

    private fun prepare(invoice: MerchantInvoice, scope: Scope) =
        runBlocking { InvoiceRefund.prepare(invoice, scope, wallet, "u1customer", setOf("u1invoice")) }

    private class FakeWallet : IZcashRefundQuoteAdapter {
        override var availableBalance = BigDecimal.ONE
        var type = ZCashAddressType.Unified
        var fee = BigDecimal("0.0001")

        var own = "u1shop"
        var handedOut = emptySet<String>()

        override suspend fun isOwnAddress(address: String, handedOut: Set<String>): Boolean {
            this.handedOut = handedOut
            return address == own
        }

        override suspend fun validate(address: String) = type
        override suspend fun fee(amount: BigDecimal, address: String, memo: String) = fee
    }
}
