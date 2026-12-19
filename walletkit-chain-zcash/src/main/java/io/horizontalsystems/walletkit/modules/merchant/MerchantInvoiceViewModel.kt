package io.horizontalsystems.walletkit.modules.merchant

import androidx.lifecycle.viewModelScope
import io.horizontalsystems.walletkit.core.ViewModelUiState
import io.horizontalsystems.walletkit.core.adapters.zcash.zcashPaymentRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class MerchantInvoiceViewModel(
    private val service: MerchantInvoiceService,
    private val invoiceId: String,
    private val canSend: Boolean,
) : ViewModelUiState<MerchantInvoiceUiState>() {

    private val tipMutex = Mutex()

    private var invoice: MerchantInvoice? = null
    private var isWalletSynced = true

    init {
        viewModelScope.launch {
            service.isReady.collect {
                isWalletSynced = it
                emitState()
            }
        }
        viewModelScope.launch {
            service.invoice(invoiceId).flowOn(Dispatchers.IO).collect {
                invoice = it
                emitState()
            }
        }
    }

    override fun createState() = MerchantInvoiceUiState(
        invoice = invoice,
        paymentRequest = invoice?.let(::paymentRequest),
        isWalletSynced = isWalletSynced,
        canTip = (invoice?.status as? InvoiceStatus.Waiting)?.let { it.secondsLeft > 0 } == true,
        refunds = refunds().takeIf { canSend }.orEmpty(),
        isRefundForOwner = !canSend && refunds().isNotEmpty(),
    )

    fun onCancel() {
        viewModelScope.launch { service.cancel(invoiceId) }
    }

    // One at a time and in order: a tip typed digit by digit must end at the last digit.
    fun onSelectTip(percent: Int) {
        viewModelScope.launch { tipMutex.withLock { service.setTip(invoiceId, percent) } }
    }

    fun onAccept() {
        viewModelScope.launch { service.accept(invoiceId) }
    }

    private fun refunds(): Set<InvoiceRefund.Scope> {
        val invoice = invoice ?: return emptySet()
        return InvoiceRefund.Scope.entries.filter { InvoiceRefund.due(invoice, it) != null }.toSet()
    }

    // Asks for what is still missing, so the same screen serves to complete an underpayment.
    private fun paymentRequest(invoice: MerchantInvoice): String? {
        val address = invoice.record.address?.value
        val zatoshi = when (val status = invoice.status) {
            // Once the time to pay is up the locked rate no longer holds, so nothing more is asked for.
            is InvoiceStatus.Waiting -> invoice.record.zatoshi.takeIf { status.secondsLeft > 0 }
            is InvoiceStatus.Underpaid -> status.missingZatoshi.takeIf { status.canPayRest }
            else -> null
        }
        if (address == null || zatoshi == null) return null

        val memo = InvoiceMemo.compose(invoice.record.reference, invoice.record.note?.value)
        return zcashPaymentRequest(address, InvoiceAmount.zec(zatoshi), memo)
    }
}

data class MerchantInvoiceUiState(
    val invoice: MerchantInvoice?,
    /** What the customer scans; null when there is nothing to pay. */
    val paymentRequest: String?,
    /** False while the wallet catches up, when a payment may already be there unseen. */
    val isWalletSynced: Boolean,
    /** Whether the customer can still add a tip: until they pay, and while the price holds. */
    val canTip: Boolean,
    /** What can be returned now. Nothing in a wallet that is only watched. */
    val refunds: Set<InvoiceRefund.Scope>,
    /**
     * Something could be returned, but this wallet is only watched: it has no key to send with,
     * so the owner returns it from the wallet that has.
     */
    val isRefundForOwner: Boolean,
)
