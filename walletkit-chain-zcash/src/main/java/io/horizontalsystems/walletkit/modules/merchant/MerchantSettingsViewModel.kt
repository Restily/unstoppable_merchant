package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.core.ILocalStorage
import io.horizontalsystems.walletkit.core.ViewModelUiState
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency

/**
 * The owner's settings of Merchant Mode: the currency a new sale starts in, and the prices from
 * which a sale waits for [SafePayment.SAFE_CONFIRMATIONS] blocks.
 */
class MerchantSettingsViewModel(private val localStorage: ILocalStorage) :
    ViewModelUiState<MerchantSettingsUiState>() {

    private val texts = SafePayment.parse(localStorage.merchantSafeThresholds)
        .mapValues { it.value.stripTrailingZeros().toPlainString() }
        .toMutableMap()
    private var currency = MerchantCurrency.of(localStorage.merchantCurrencyCode) ?: MerchantCurrency.KZT
    private var saved = false

    override fun createState() = MerchantSettingsUiState(
        currency = currency,
        thresholds = MerchantCurrency.entries.map { it to texts[it].orEmpty() },
        canSave = texts.values.all { text -> parseFiatAmount(text)?.let { it.signum() > 0 } == true },
        saved = saved,
    )

    fun onSelectCurrency(value: MerchantCurrency) {
        currency = value
        emitState()
    }

    fun onEnter(currency: MerchantCurrency, text: String) {
        if (!NewSaleViewModel.isAmountInput(text)) return
        texts[currency] = text
        emitState()
    }

    fun onSave() {
        val thresholds = texts.mapNotNull { (currency, text) ->
            parseFiatAmount(text)?.takeIf { it.signum() > 0 }?.let { currency to it }
        }.toMap()
        if (thresholds.size != texts.size) return
        localStorage.merchantSafeThresholds = SafePayment.format(thresholds)
        localStorage.merchantCurrencyCode = currency.code
        saved = true
        emitState()
    }
}

data class MerchantSettingsUiState(
    val currency: MerchantCurrency,
    val thresholds: List<Pair<MerchantCurrency, String>>,
    val canSave: Boolean,
    val saved: Boolean,
)
