package io.horizontalsystems.walletkit.modules.merchant

import androidx.lifecycle.viewModelScope
import io.horizontalsystems.walletkit.core.BackgroundManagerState
import io.horizontalsystems.walletkit.core.ILocalStorage
import io.horizontalsystems.walletkit.core.ViewModelUiState
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantRateRepository
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantRateState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.math.BigDecimal

/**
 * @param appStates whether the app is on screen or in the background.
 * @param onPaid called once for each sale that becomes paid while Merchant Mode is open, which
 * it is for as long as this screen is on the back stack.
 */
class NewSaleViewModel(
    private val service: MerchantInvoiceService,
    private val rateRepository: MerchantRateRepository,
    private val localStorage: ILocalStorage,
    appStates: Flow<BackgroundManagerState>,
    onPaid: (MerchantInvoice, isAppOpen: Boolean) -> Unit,
    private val isCashierMode: () -> Boolean = { false },
) : ViewModelUiState<NewSaleUiState>() {

    private var currency = defaultCurrency
    private var amountText = ""
    private var note = ""
    private var marketRate: MerchantRateState = MerchantRateState.Loading
    private var manualRateText: String? = null
    private var isWalletReady = false
    private var createFailed = false
    private var parts = 1
    private var created: CreatedSale? = null
    private var ratesJob: Job? = null
    private val isAppOpen = MutableStateFlow(true)

    /** Whether this screen is in view. The rate is refreshed only then, and the app is open. */
    val isOnScreen = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            appStates.collect { isAppOpen.value = it == BackgroundManagerState.EnterForeground }
        }
        viewModelScope.launch {
            val watcher = PaidInvoiceWatcher()
            service.invoices.flowOn(Dispatchers.IO).collect { invoices ->
                watcher.newlyPaid(invoices).forEach { onPaid(it, isAppOpen.value) }
            }
        }
        viewModelScope.launch {
            service.isReady.collect {
                isWalletReady = it
                emitState()
            }
        }
        followRate()
    }

    override fun createState(): NewSaleUiState {
        val amount = parseAmount(amountText)
        val saleRate = saleRate()
        val rate = saleRate.rate
        val zatoshi = if (amount != null && rate != null) InvoiceAmount.zatoshi(amount, rate.value) else null
        val split = if (amount != null && zatoshi != null) InvoiceSplit.split(amount, zatoshi, parts) else null
        return NewSaleUiState(
            currency = currency,
            amountText = amountText,
            note = note,
            marketRate = marketRate,
            manualRateText = manualRateText,
            manualRateCheck = saleRate.manualCheck,
            zatoshi = zatoshi,
            isAmountRejected = amount != null && amount.signum() > 0 && rate != null && zatoshi == null,
            isWalletReady = isWalletReady,
            createFailed = createFailed,
            created = created,
            parts = parts,
            split = split,
        )
    }

    fun onSelectCurrency(value: MerchantCurrency) {
        if (value == currency) return
        // For this sale only: the currency a sale starts in is the owner's setting.
        currency = value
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

    fun onChangeParts(value: Int) {
        parts = value.coerceIn(1, InvoiceSplit.MAX_PARTS)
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
        val rate = saleRate().rate ?: return
        createFailed = false
        try {
            created = withContext(Dispatchers.IO) {
                if (parts == 1) {
                    CreatedSale.Invoice(service.create(amount, currency, rate, note))
                } else {
                    CreatedSale.Split(service.createSplit(amount, currency, rate, note, parts))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (expected: Exception) {
            Timber.w(expected, "Invoice was not created")
            createFailed = true
        }
        emitState()
    }

    /** The sale is on screen; the next one starts from an empty form. */
    fun onSaleOpened() {
        created = null
        amountText = ""
        note = ""
        parts = 1
        // A cashier gets a typed rate for one sale only: the owner allows it each time.
        if (isCashierMode()) manualRateText = null
        if (currency != defaultCurrency) {
            currency = defaultCurrency
            manualRateText = null
            followRate()
        }
        emitState()
    }

    private val defaultCurrency: MerchantCurrency
        get() = MerchantCurrency.of(localStorage.merchantCurrencyCode) ?: MerchantCurrency.KZT

    private fun saleRate() = SaleRate.of(
        manualRateText = manualRateText,
        market = marketRate,
        now = System.currentTimeMillis() / 1000,
        allowUnchecked = !isCashierMode(),
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun followRate() {
        ratesJob?.cancel()
        marketRate = MerchantRateState.Loading
        ratesJob = viewModelScope.launch {
            val refresh = combine(isOnScreen, isAppOpen) { onScreen, open -> onScreen && open }
                .distinctUntilChanged()
                .flatMapLatest { visible -> if (visible) everyRateRefresh() else emptyFlow() }
            rateRepository.rates(currency, refresh).flowOn(Dispatchers.IO).collect {
                marketRate = it
                emitState()
            }
        }
    }

    companion object {
        private const val MAX_NOTE_LENGTH = 60
        private val amountRegex = Regex("""\d{0,12}([.,]\d{0,2})?""")

        // A comma is what most keyboards in the region offer for the decimal point.
        fun isAmountInput(text: String): Boolean = amountRegex.matches(text)

        fun parseAmount(text: String): BigDecimal? = parseFiatAmount(text)
    }
}

data class NewSaleUiState(
    val currency: MerchantCurrency,
    val amountText: String,
    val note: String,
    val marketRate: MerchantRateState,
    /** Null while the market rate is used. */
    val manualRateText: String?,
    /** How the typed rate compares with the market; null until a rate is typed. */
    val manualRateCheck: ManualRateCheck?,
    val zatoshi: Long?,
    val isAmountRejected: Boolean,
    val isWalletReady: Boolean,
    val createFailed: Boolean,
    val created: CreatedSale?,
    /** How many people share the sale; 1 when it is not split. */
    val parts: Int,
    /** What each person pays; null when the price or a part cannot be paid in ZEC. */
    val split: List<InvoiceSplit.Part>?,
) {
    /** The sale divides, but a part would be too small to pay. */
    val isSplitRejected: Boolean
        get() = parts > 1 && zatoshi != null && split == null

    val canCreate: Boolean
        get() = split != null && isWalletReady
}

// A new market rate every 30 seconds while the new sale screen is in view.
private fun everyRateRefresh(): Flow<Unit> = flow {
    while (true) {
        emit(Unit)
        delay(RATE_REFRESH_MILLIS)
    }
}

private const val RATE_REFRESH_MILLIS = 30_000L

/** What the new sale screen opens once the sale is made. */
sealed class CreatedSale {
    data class Invoice(val id: String) : CreatedSale()
    data class Split(val id: String) : CreatedSale()
}
