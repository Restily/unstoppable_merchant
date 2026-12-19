package io.horizontalsystems.walletkit.modules.merchant

import androidx.lifecycle.viewModelScope
import io.horizontalsystems.walletkit.core.ILocalStorage
import io.horizontalsystems.walletkit.core.ViewModelUiState
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantRate
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantRateRepository
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantRateState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.math.BigDecimal

class NewSaleViewModel(
    private val service: MerchantInvoiceService,
    private val rateRepository: MerchantRateRepository,
    private val localStorage: ILocalStorage,
) : ViewModelUiState<NewSaleUiState>() {

    private var currency = MerchantCurrency.of(localStorage.merchantCurrencyCode) ?: MerchantCurrency.KZT
    private var amountText = ""
    private var note = ""
    private var marketRate: MerchantRateState = MerchantRateState.Loading
    private var manualRateText: String? = null
    private var isWalletReady = false
    private var recentSales: List<MerchantInvoice> = emptyList()
    private var createFailed = false
    private var createdInvoiceId: String? = null
    private var ratesJob: Job? = null

    init {
        viewModelScope.launch {
            service.isReady.collect {
                isWalletReady = it
                emitState()
            }
        }
        viewModelScope.launch {
            service.invoices.flowOn(Dispatchers.IO).map { it.take(RECENT_SALES) }.distinctUntilChanged().collect {
                recentSales = it
                emitState()
            }
        }
        followRate()
    }

    override fun createState(): NewSaleUiState {
        val amount = parseAmount(amountText)
        val rate = rate()
        val zatoshi = if (amount != null && rate != null) InvoiceAmount.zatoshi(amount, rate.value) else null
        return NewSaleUiState(
            currency = currency,
            amountText = amountText,
            note = note,
            marketRate = marketRate,
            manualRateText = manualRateText,
            zatoshi = zatoshi,
            isAmountRejected = amount != null && amount.signum() > 0 && rate != null && zatoshi == null,
            isWalletReady = isWalletReady,
            createFailed = createFailed,
            createdInvoiceId = createdInvoiceId,
            recentSales = recentSales,
        )
    }

    fun onSelectCurrency(value: MerchantCurrency) {
        if (value == currency) return
        currency = value
        localStorage.merchantCurrencyCode = value.code
        // A rate typed for another currency means nothing in this one.
        manualRateText = null
        followRate()
        emitState()
    }

    fun onEnterAmount(text: String) {
        if (!isAmountInput(text)) return
        amountText = text
        createFailed = false
        emitState()
    }

    fun onEnterNote(text: String) {
        note = text.take(MAX_NOTE_LENGTH)
        emitState()
    }

    fun onEnterManualRate(text: String) {
        if (!isAmountInput(text)) return
        manualRateText = text
        emitState()
    }

    fun onToggleManualRate() {
        manualRateText = if (manualRateText == null) "" else null
        emitState()
    }

    suspend fun createInvoice() {
        val amount = parseAmount(amountText) ?: return
        val rate = rate() ?: return
        createFailed = false
        try {
            createdInvoiceId = withContext(Dispatchers.IO) { service.create(amount, currency, rate, note) }
        } catch (e: CancellationException) {
            throw e
        } catch (expected: Exception) {
            Timber.w(expected, "Invoice was not created")
            createFailed = true
        }
        emitState()
    }

    /** The invoice is on screen; the next sale starts from an empty form. */
    fun onInvoiceOpened() {
        createdInvoiceId = null
        amountText = ""
        note = ""
        emitState()
    }

    private fun rate(): MerchantRate? {
        val manual = manualRateText ?: return (marketRate as? MerchantRateState.Available)?.rate
        return parseAmount(manual)?.takeIf { it.signum() > 0 }
            ?.let { MerchantRate(it, System.currentTimeMillis() / 1000, isManual = true) }
    }

    private fun followRate() {
        ratesJob?.cancel()
        marketRate = MerchantRateState.Loading
        ratesJob = viewModelScope.launch {
            val refresh = flow {
                while (true) {
                    emit(Unit)
                    delay(RATE_REFRESH_MILLIS)
                }
            }
            rateRepository.rates(currency, refresh).flowOn(Dispatchers.IO).collect {
                marketRate = it
                emitState()
            }
        }
    }

    companion object {
        private const val RECENT_SALES = 3
        private const val MAX_NOTE_LENGTH = 60
        private const val RATE_REFRESH_MILLIS = 30_000L
        private val amountRegex = Regex("""\d{0,12}([.,]\d{0,2})?""")

        // A comma is what most keyboards in the region offer for the decimal point.
        fun isAmountInput(text: String): Boolean = amountRegex.matches(text)

        fun parseAmount(text: String): BigDecimal? = text.replace(',', '.').toBigDecimalOrNull()
    }
}

data class NewSaleUiState(
    val currency: MerchantCurrency,
    val amountText: String,
    val note: String,
    val marketRate: MerchantRateState,
    /** Null while the market rate is used. */
    val manualRateText: String?,
    val zatoshi: Long?,
    val isAmountRejected: Boolean,
    val isWalletReady: Boolean,
    val createFailed: Boolean,
    val createdInvoiceId: String?,
    /** The newest ones, newest first. */
    val recentSales: List<MerchantInvoice>,
) {
    val canCreate: Boolean
        get() = zatoshi != null && isWalletReady
}
