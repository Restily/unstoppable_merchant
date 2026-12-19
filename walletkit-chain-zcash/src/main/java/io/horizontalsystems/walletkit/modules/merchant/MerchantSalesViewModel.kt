package io.horizontalsystems.walletkit.modules.merchant

import androidx.lifecycle.viewModelScope
import io.horizontalsystems.walletkit.core.ViewModelUiState
import io.horizontalsystems.walletkit.modules.merchant.report.MerchantCsv
import io.horizontalsystems.walletkit.modules.merchant.report.SalesPeriod
import io.horizontalsystems.walletkit.modules.merchant.report.SalesSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class MerchantSalesViewModel(service: MerchantInvoiceService) : ViewModelUiState<MerchantSalesUiState>() {

    private var invoices: List<MerchantInvoice>? = null
    private var period = SalesPeriod.Today

    val reportFileName: String
        get() = "zcash-sales-${LocalDate.now()}.csv"

    init {
        viewModelScope.launch {
            service.invoices
                // The list shows no countdown, so its seconds ticking down change nothing here.
                .distinctUntilChangedBy { list ->
                    list.map { it.record to it.status.takeUnless { status -> status is InvoiceStatus.Waiting } }
                }
                .flowOn(Dispatchers.IO)
                .collect {
                    invoices = it
                    emitState()
                }
        }
    }

    override fun createState(): MerchantSalesUiState {
        val shown = invoices?.let { period.filter(it, System.currentTimeMillis() / 1000, ZoneId.systemDefault()) }
        return MerchantSalesUiState(period, shown, SalesSummary.of(shown.orEmpty()))
    }

    fun onSelectPeriod(value: SalesPeriod) {
        period = value
        emitState()
    }

    /** The sales on screen as a file. */
    fun report(): String =
        MerchantCsv(ZoneId.systemDefault(), Locale.getDefault()).write(uiState.invoices.orEmpty())
}

/** [invoices] of the chosen [period], null until they are read. */
data class MerchantSalesUiState(
    val period: SalesPeriod,
    val invoices: List<MerchantInvoice>?,
    val summary: SalesSummary,
)
