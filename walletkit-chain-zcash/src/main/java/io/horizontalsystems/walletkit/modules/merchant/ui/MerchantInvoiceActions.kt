package io.horizontalsystems.walletkit.modules.merchant.ui

import io.horizontalsystems.walletkit.modules.merchant.InvoiceRefund

internal class MerchantInvoiceActions(
    val onCancel: () -> Unit,
    val onAccept: () -> Unit,
    val onSelectTip: (Int) -> Unit,
    val onRefund: (InvoiceRefund.Scope) -> Unit,
    val onBack: () -> Unit,
)
