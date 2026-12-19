package io.horizontalsystems.walletkit.modules.merchant

import androidx.lifecycle.viewModelScope
import io.horizontalsystems.walletkit.core.ViewModelUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.math.BigDecimal

class MerchantSplitViewModel(service: MerchantInvoiceService, splitId: String) :
    ViewModelUiState<MerchantSplitUiState>() {

    private var parts: List<MerchantInvoice>? = null

    init {
        viewModelScope.launch {
            service.split(splitId).flowOn(Dispatchers.IO).collect {
                parts = it
                emitState()
            }
        }
    }

    override fun createState() = MerchantSplitUiState(parts)
}

/** [parts] of the split sale in their order, null until they are read. */
data class MerchantSplitUiState(val parts: List<MerchantInvoice>?) {
    val paidCount: Int
        get() = parts.orEmpty().count { it.status is InvoiceStatus.Paid }

    /** The sale is paid when each part is. */
    val isPaid: Boolean
        get() = !parts.isNullOrEmpty() && paidCount == parts.size

    /** The price with the tips each person added. */
    val fiatAmount: BigDecimal
        get() = parts.orEmpty().sumOf { it.record.totalFiat }

    val zatoshi: Long
        get() = parts.orEmpty().sumOf { it.record.zatoshi }
}
