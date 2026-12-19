package io.horizontalsystems.walletkit.modules.merchant

/**
 * Tells which invoices have just become paid, so that the cashier hears of each one once.
 *
 * The first list only sets what is already known: the sales paid before a Merchant Mode screen
 * opened are not announced again. A sale the merchant settled for after an underpayment is no
 * news either, since the money had already arrived.
 */
class PaidInvoiceWatcher {
    private var known: Set<String>? = null

    fun newlyPaid(invoices: List<MerchantInvoice>): List<MerchantInvoice> {
        val paid = invoices.filter { it.status is InvoiceStatus.Paid }
        val before = known
        known = paid.map { it.record.id }.toSet()
        if (before == null) return emptyList()
        return paid.filter { it.record.id !in before && (it.status as InvoiceStatus.Paid).forgivenZatoshi == 0L }
    }
}
