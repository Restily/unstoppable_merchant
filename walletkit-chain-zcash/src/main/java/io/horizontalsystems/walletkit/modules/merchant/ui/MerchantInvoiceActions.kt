package io.horizontalsystems.walletkit.modules.merchant.ui

import io.horizontalsystems.walletkit.modules.merchant.InvoiceRefund

internal class MerchantInvoiceActions(
    val onCancel: () -> Unit,
    val onAccept: () -> Unit,
    val onSelectTip: (Int) -> Unit,
    /** The address is the one scanned off the customer's phone, if any. */
    val onRefund: (InvoiceRefund.Scope, address: String?) -> Unit,
    val onBack: () -> Unit,
)
