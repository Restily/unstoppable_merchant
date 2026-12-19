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
        // A payment that was only ever in the mempool can be dropped by the network.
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
        val stored = invoice.refundTxIds.split(",").filter { it.isNotEmpty() }
        if (!refunds.map { it.txId }.containsAll(stored)) return invoice

        val sent = refunds.filterNot { it.isExpired }
        return invoice.copy(
            refundedZatoshi = sent.sumOf { it.zatoshi },
            refundFeeZatoshi = sent.sumOf { it.feeZatoshi },
            refundTxIds = sent.map { it.txId }.sorted().joinToString(","),
        )
    }

    private fun withPayments(
        invoice: MerchantInvoiceRecord,
        payments: List<ZcashIncomingPayment>,
        now: Long,
    ): MerchantInvoiceRecord {
        val mined = payments.filter { it.minedHeight != null }
        return invoice.copy(
            receivedZatoshi = payments.sumOf { it.zatoshi },
            confirmedZatoshi = mined.sumOf { it.zatoshi },
            // The time it was first seen here is kept: the block comes later than the payment.
            firstPaymentAt = listOfNotNull(
                invoice.firstPaymentAt,
                payments.minOf { it.timestamp ?: now },
            ).min(),
            minedHeight = mined.mapNotNull { it.minedHeight }.maxOrNull(),
            txIds = payments.map { it.txId }.sorted().joinToString(","),
        )
    }
}
