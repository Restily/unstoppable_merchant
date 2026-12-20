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

    fun news(invoices: List<MerchantInvoice>): List<MerchantInvoice> {
        val before = known
        known = invoices.associate { it.record.id to Known(it.status is InvoiceStatus.Paid, it.record.receivedZatoshi) }
        if (before == null) return emptyList()
        return invoices.filter { isNews(it, before[it.record.id]) }
    }

    private fun isNews(invoice: MerchantInvoice, before: Known?): Boolean = when (val status = invoice.status) {
        is InvoiceStatus.Paid -> before?.isPaid != true && status.forgivenZatoshi == 0L
        // A refund can raise what is missing too, so only money that came counts.
        is InvoiceStatus.Underpaid -> invoice.record.receivedZatoshi > (before?.receivedZatoshi ?: 0)
        else -> false
    }

    private data class Known(val isPaid: Boolean, val receivedZatoshi: Long)
}
