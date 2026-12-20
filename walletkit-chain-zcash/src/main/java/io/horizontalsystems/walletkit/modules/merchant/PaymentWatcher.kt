package io.horizontalsystems.walletkit.modules.merchant

/**
 * Tells which invoices the cashier has to hear of, once each: those that have just become paid,
 * and those that got money but not all of it, before the customer walks away.
 *
 * The first list only sets what is already known: what came before a Merchant Mode screen opened
 * is not announced again. A sale the merchant settled for after an underpayment is no news
 * either, since the money had already arrived.
 */
class PaymentWatcher {
    private var known: Map<String, Known>? = null

    // A paid sale can go back to confirming when the wallet rewinds, and must not chime again.
    private val announcedPaid = mutableSetOf<String>()

    fun news(invoices: List<MerchantInvoice>): List<MerchantInvoice> {
        val before = known
        known = invoices.associate { it.record.id to Known(it.status is InvoiceStatus.Paid, it.record.receivedZatoshi) }
        val news = if (before == null) emptyList() else invoices.filter { isNews(it, before[it.record.id]) }
        invoices.filter { it.status is InvoiceStatus.Paid }.mapTo(announcedPaid) { it.record.id }
        return news
    }

    private fun isNews(invoice: MerchantInvoice, before: Known?): Boolean = when (val status = invoice.status) {
        is InvoiceStatus.Paid ->
            before?.isPaid != true && status.forgivenZatoshi == 0L && invoice.record.id !in announcedPaid
        // A refund can raise what is missing too, so only money that came counts.
        is InvoiceStatus.Underpaid -> invoice.record.receivedZatoshi > (before?.receivedZatoshi ?: 0)
        else -> false
    }

    private data class Known(val isPaid: Boolean, val receivedZatoshi: Long)
}
