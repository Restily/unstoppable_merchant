package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.core.adapters.zcash.ZcashIncomingPayment
import io.horizontalsystems.walletkit.core.adapters.zcash.ZcashOutgoingPayment
import io.horizontalsystems.walletkit.core.storage.SecretString
import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class InvoicePaymentMatcherTest {

    private val coffee = invoice("coffee", reference = "AAAA2222", address = "u1coffee")
    private val cake = invoice("cake", reference = "BBBB3333", address = "u1cake")

    @Test
    fun `a payment belongs to the invoice whose address it paid`() {
        val payment = payment("tx", addresses = setOf("u1cake"))

        assertEquals(mapOf("cake" to listOf(payment)), match(payment))
    }

    @Test
    fun `the address decides over the memo`() {
        val payment = payment("tx", addresses = setOf("u1cake"), memo = "INV-AAAA2222")

        assertEquals(setOf("cake"), match(payment).keys)
    }

    @Test
    fun `the memo names the invoice when the address is not known`() {
        val payment = payment("tx", memo = "INV-AAAA2222 Latte")

        assertEquals(setOf("coffee"), match(payment).keys)
    }

    @Test
    fun `a payment that names no invoice is left alone`() {
        assertTrue(match(payment("tx", addresses = setOf("u1friend"), memo = "Happy birthday")).isEmpty())
    }

    @Test
    fun `a payment to two invoices is counted for neither`() {
        assertTrue(match(payment("tx", addresses = setOf("u1coffee", "u1cake"))).isEmpty())
    }

    @Test
    fun `a payment in the mempool is received but not confirmed`() {
        val updated = apply(coffee, listOf(payment("tx", zatoshi = 1_000_000)))

        assertEquals(1_000_000, updated.receivedZatoshi)
        assertEquals(0, updated.confirmedZatoshi)
        assertNull(updated.minedHeight)
        assertEquals(NOW, updated.firstPaymentAt)
    }

    @Test
    fun `several payments add up, and only mined ones are confirmed`() {
        val updated = apply(
            coffee,
            listOf(payment("b", zatoshi = 400_000, minedHeight = 100), payment("a", zatoshi = 600_000)),
        )

        assertEquals(1_000_000, updated.receivedZatoshi)
        assertEquals(400_000, updated.confirmedZatoshi)
        assertEquals("a,b", updated.txIds)
    }

    @Test
    fun `the time a payment was first seen outlives its block time`() {
        val seen = apply(coffee, listOf(payment("tx")))
        val mined = apply(seen, listOf(payment("tx", minedHeight = 100, timestamp = NOW + 500)), now = NOW + 600)

        assertEquals(NOW, mined.firstPaymentAt)
    }

    @Test
    fun `a payment dropped from the mempool is taken back`() {
        val seen = apply(coffee, listOf(payment("tx")))
        val dropped = apply(seen, emptyList())

        assertEquals(0, dropped.receivedZatoshi)
        assertNull(dropped.firstPaymentAt)
        assertEquals("", dropped.txIds)
    }

    @Test
    fun `a payment sent in time stays in time when the wallet lost sight of it`() {
        // Seen in the mempool in time, gone from the list after a restart, then in a block late.
        val seen = apply(coffee, listOf(payment("tx")))
        val lost = apply(seen, emptyList(), now = NOW + 10)
        val mined = apply(
            lost,
            listOf(payment("tx", minedHeight = 100, timestamp = coffee.closesAt + 60)),
            now = coffee.closesAt + 70,
        )

        assertEquals(NOW, mined.firstPaymentAt)
        assertFalse(mined.isPaidLate)
    }

    @Test
    fun `a dropped payment does not make another one in time`() {
        val seen = apply(coffee, listOf(payment("dropped")))
        val lost = apply(seen, emptyList(), now = NOW + 10)
        val late = apply(lost, listOf(payment("other")), now = coffee.closesAt + 5)

        assertEquals(coffee.closesAt + 5, late.firstPaymentAt)
        assertTrue(late.isPaidLate)
    }

    @Test
    fun `an invoice saved before the times were kept keeps its first payment time`() {
        val saved = coffee.copy(receivedZatoshi = 1_000_000, firstPaymentAt = NOW - 30, txIds = "tx")
        val mined = apply(saved, listOf(payment("tx", minedHeight = 100, timestamp = NOW + 500)), now = NOW + 600)

        assertEquals(NOW - 30, mined.firstPaymentAt)
    }

    @Test
    fun `payment times are read back as they were written`() {
        val times = mapOf("b" to 20L, "a" to 10L)

        assertEquals("a:10,b:20", PaymentTimes.format(times))
        assertEquals(times, PaymentTimes.parse(PaymentTimes.format(times)))
        assertEquals(emptyMap<String, Long>(), PaymentTimes.parse(""))
        assertEquals(mapOf("a" to 10L), PaymentTimes.parse("a:10,broken,:5,b:x"))
    }

    @Test
    fun `nothing is taken back while the wallet is syncing`() {
        val seen = apply(coffee, listOf(payment("a", zatoshi = 600_000), payment("b", zatoshi = 400_000)))

        assertSame(seen, apply(seen, emptyList(), isSynced = false))
        assertSame(seen, apply(seen, listOf(payment("a", zatoshi = 600_000)), isSynced = false))
    }

    @Test
    fun `a confirmed payment stays when a rescan has not found it yet`() {
        val paid = apply(coffee, listOf(payment("tx", minedHeight = 100)))

        assertSame(paid, apply(paid, emptyList()))
    }

    @Test
    fun `a payment is late from the moment the invoice closed`() {
        assertFalse(coffee.isPaidLate)
        assertFalse(coffee.copy(firstPaymentAt = coffee.expiresAt - 1).isPaidLate)
        // Sent in time, but in a block after the time to pay.
        assertFalse(coffee.copy(firstPaymentAt = coffee.expiresAt + 60).isPaidLate)
        assertFalse(coffee.copy(firstPaymentAt = coffee.closesAt - 1).isPaidLate)
        assertTrue(coffee.copy(firstPaymentAt = coffee.closesAt).isPaidLate)
        assertTrue(coffee.copy(canceledAt = NOW + 10, firstPaymentAt = NOW + 20).isPaidLate)
    }

    @Test
    fun `money sent back is found by the memo of the refund`() {
        val updated = InvoicePaymentMatcher.applyRefunds(
            coffee,
            listOf(
                refund("mine", "Refund INV-AAAA2222"),
                refund("other", "Refund INV-BBBB3333"),
                refund("mention", "About INV-AAAA2222"),
            ),
        )

        assertEquals(490_000, updated.refundedZatoshi)
        assertEquals(10_000, updated.refundFeeZatoshi)
        assertEquals("mine", updated.refundTxIds)
    }

    @Test
    fun `an expired refund is due again`() {
        val memo = "Refund INV-AAAA2222"
        val sent = InvoicePaymentMatcher.applyRefunds(coffee, listOf(refund("tx", memo)))
        val expired = InvoicePaymentMatcher.applyRefunds(sent, listOf(refund("tx", memo, isExpired = true)))

        assertEquals(coffee, expired)
    }

    @Test
    fun `a refund the wallet does not know after a rescan is kept`() {
        val sent = InvoicePaymentMatcher.applyRefunds(coffee, listOf(refund("tx", "Refund INV-AAAA2222")))

        assertSame(sent, InvoicePaymentMatcher.applyRefunds(sent, emptyList()))
    }

    private fun match(vararg payments: ZcashIncomingPayment) =
        InvoicePaymentMatcher.match(listOf(coffee, cake), payments.toList())

    private fun apply(
        invoice: MerchantInvoiceRecord,
        payments: List<ZcashIncomingPayment>,
        now: Long = NOW,
        isSynced: Boolean = true,
    ) = InvoicePaymentMatcher.apply(invoice, payments, now, isSynced)
}

internal const val NOW = 1_800_000_000L

internal fun invoice(
    id: String = "id",
    reference: String = "AAAA2222",
    address: String = "u1",
    zatoshi: Long = 1_000_000,
) = MerchantInvoiceRecord(
    id = id,
    accountId = "account",
    reference = reference,
    address = SecretString(address),
    note = null,
    zatoshi = zatoshi,
    fiatCode = "KZT",
    fiatAmount = BigDecimal("3000"),
    rate = BigDecimal("300000"),
    rateIsManual = false,
    createdAt = NOW,
    expiresAt = NOW + MerchantInvoiceService.LIFETIME_SECONDS,
)

internal fun payment(
    txId: String,
    zatoshi: Long = 1_000_000,
    addresses: Set<String> = emptySet(),
    memo: String? = null,
    minedHeight: Long? = null,
    timestamp: Long? = null,
) = ZcashIncomingPayment(txId, zatoshi, addresses, listOfNotNull(memo), minedHeight, timestamp)

internal fun refund(txId: String, memo: String, zatoshi: Long = 490_000, isExpired: Boolean = false) =
    ZcashOutgoingPayment(txId, zatoshi, feeZatoshi = 10_000, memos = listOf(memo), isExpired = isExpired)

/** An invoice for [due] that was paid [received], all of it in a block, [confirmations] deep. */
internal fun paid(
    due: Long,
    received: Long,
    confirmations: Long = 3,
    change: (MerchantInvoiceRecord) -> MerchantInvoiceRecord = { it },
): MerchantInvoice {
    val record = change(
        invoice(zatoshi = due).copy(receivedZatoshi = received, confirmedZatoshi = received, minedHeight = 100)
    )
    return MerchantInvoice(record, InvoiceStatus.of(record, NOW, chainTip = 99 + confirmations), confirmations)
}
