package io.horizontalsystems.walletkit.modules.merchant

import androidx.lifecycle.viewModelScope
import io.horizontalsystems.walletkit.core.ViewModelUiState
import io.horizontalsystems.walletkit.core.adapters.zcash.IZcashRefundQuoteAdapter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * Works out a refund. It only asks the wallet what the transfer would cost: the transfer itself
 * is made on the wallet's own send screen, where the merchant checks and confirms it.
 */
class MerchantRefundViewModel(
    private val service: MerchantInvoiceService,
    private val invoiceId: String,
    private val scope: InvoiceRefund.Scope,
    private val wallet: () -> IZcashRefundQuoteAdapter?,
) : ViewModelUiState<MerchantRefundUiState>() {

    private var invoice: MerchantInvoice? = null

    init {
        viewModelScope.launch {
            service.invoice(invoiceId).flowOn(Dispatchers.IO).collect {
                invoice = it
                emitState()
            }
        }
    }

    override fun createState() = MerchantRefundUiState(dueZatoshi = invoice?.let { InvoiceRefund.due(it, scope) })

    suspend fun prepare(address: String): RefundResult {
        val invoice = invoice
        val wallet = wallet()
        if (invoice == null || wallet == null) return RefundResult.Failed
        return try {
            withContext(Dispatchers.IO) { InvoiceRefund.prepare(invoice, scope, wallet, address, service.invoiceAddresses.first()) }
        } catch (e: CancellationException) {
            throw e
        } catch (expected: Exception) {
            Timber.w(expected, "Refund was not prepared")
            RefundResult.Failed
        }
    }
}

/** [dueZatoshi] is what is returned, the fee still in it; null when there is nothing to return. */
data class MerchantRefundUiState(val dueZatoshi: Long?)
