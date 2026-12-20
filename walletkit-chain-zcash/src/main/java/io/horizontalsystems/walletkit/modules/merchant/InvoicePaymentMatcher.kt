package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.core.adapters.zcash.ZcashIncomingPayment
import io.horizontalsystems.walletkit.core.adapters.zcash.ZcashOutgoingPayment
import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord

/**
 * Finds the invoice each received transaction pays.
 *
 * Every invoice has an address of its own, so the address decides. The reference in the memo is
 * the fallback for a transaction whose address the wallet does not know. The wallet knows only
 * the total of a transaction, not the value of each output, so one that names several invoices
 * is counted for none of them rather than for each in full.
 *
 * Money sent back is found by its memo alone.
 */
object InvoicePaymentMatcher {

    fun match(
        invoices: List<MerchantInvoiceRecord>,
        payments: List<ZcashIncomingPayment>,
    ): Map<String, List<ZcashIncomingPayment>> {
        val byAddress = invoices.mapNotNull { invoice -> invoice.address?.value?.let { it to invoice.id } }.toMap()
        val byReference = invoices.associate { it.reference to it.id }

        val result = mutableMapOf<String, MutableList<ZcashIncomingPayment>>()
        for (payment in payments) {
            val named = payment.addresses.mapNotNull(byAddress::get).toSet()
                .ifEmpty { payment.memos.flatMap(InvoiceMemo::references).mapNotNull(byReference::get).toSet() }
            val invoiceId = named.singleOrNull() ?: continue
            result.getOrPut(invoiceId) { mutableListOf() } += payment
        }
        return result
    }

    /**
     * [invoice] with the payments found for it.
     *
     * @param isSynced whether the wallet's list of transactions is complete. Until it is, a
     * payment missing from the list says nothing, and what was stored stays.
     */
    fun apply(
        invoice: MerchantInvoiceRecord,
        payments: List<ZcashIncomingPayment>,
        now: Long,
        isSynced: Boolean,
    ): MerchantInvoiceRecord = when {
        !isSynced && payments.sumOf { it.zatoshi } < invoice.receivedZatoshi -> invoice
        payments.isNotEmpty() -> withPayments(invoice, payments, now)
        // Found missing by a rescan that has not come to its block yet.
        invoice.confirmedZatoshi > 0 -> invoice
        // A payment that was only ever in the mempool can be dropped by the network. When it was
        // seen is kept: the wallet may only have lost sight of it, as after a restart.
        else -> invoice.copy(receivedZatoshi = 0, firstPaymentAt = null, minedHeight = null, txIds = "")
    }

    /**
     * [invoice] with the money sent back for it among [outgoing].
     *
     * A refund once stored goes only when the wallet says that it expired. A wallet that does
     * not know it, as in the middle of a rescan, must not make it look due again.
     */
    fun applyRefunds(invoice: MerchantInvoiceRecord, outgoing: List<ZcashOutgoingPayment>): MerchantInvoiceRecord {
        val refunds = outgoing.filter { payment ->
            payment.memos.any { InvoiceMemo.refundReference(it) == invoice.reference }
        }
        val stored = invoice.refundTxIds.txIdList()
        if (!refunds.map { it.txId }.containsAll(stored)) return invoice

        val sent = refunds.filterNot { it.isExpired }
        return invoice.copy(
            refundedZatoshi = sent.sumOf { it.zatoshi },
            refundFeeZatoshi = sent.sumOf { it.feeZatoshi },
            refundTxIds = sent.map { it.txId }.toTxIdColumn(),
        )
    }

    private fun withPayments(
        invoice: MerchantInvoiceRecord,
        payments: List<ZcashIncomingPayment>,
        now: Long,
    ): MerchantInvoiceRecord {
        val mined = payments.filter { it.minedHeight != null }
        // The time each transaction was first seen here is kept: its block comes later, and a
        // payment sent in time must not turn late when the wallet loses sight of it for a while.
        val seen = PaymentTimes.parse(invoice.paymentsSeenAt).toMutableMap()
        val savedFirstPaymentAt = invoice.firstPaymentAt
        if (seen.isEmpty() && savedFirstPaymentAt != null) {
            // Saved before these times were kept.
            invoice.txIds.txIdList().forEach { seen[it] = savedFirstPaymentAt }
        }
        payments.forEach { seen.putIfAbsent(it.txId, it.timestamp ?: now) }
        return invoice.copy(
            receivedZatoshi = payments.sumOf { it.zatoshi },
            confirmedZatoshi = mined.sumOf { it.zatoshi },
            firstPaymentAt = payments.minOf { seen.getValue(it.txId) },
            minedHeight = mined.mapNotNull { it.minedHeight }.maxOrNull(),
            txIds = payments.map { it.txId }.toTxIdColumn(),
            paymentsSeenAt = PaymentTimes.format(seen),
        )
    }
}

// How the ids of an invoice's transactions are kept in one column: sorted, so that the same
// set always reads the same.
private fun String.txIdList(): List<String> = split(",").filter { it.isNotEmpty() }

private fun List<String>.toTxIdColumn(): String = sorted().joinToString(",")

/** When each transaction of an invoice was first seen, kept as `txId:seconds` pairs. */
internal object PaymentTimes {
    fun parse(text: String): Map<String, Long> = text.split(",").mapNotNull { pair ->
        val txId = pair.substringBefore(":", "")
        val time = pair.substringAfter(":", "").toLongOrNull()
        if (txId.isEmpty() || time == null) null else txId to time
    }.toMap()

    fun format(times: Map<String, Long>): String =
        times.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }
}
