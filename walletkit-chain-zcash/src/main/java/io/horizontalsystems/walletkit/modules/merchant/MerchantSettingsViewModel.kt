package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.core.ViewModelUiState
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency

/**
 * The owner's settings of Merchant Mode: the currency a new sale starts in, and the prices from
 * which a sale waits for [SafePayment.SAFE_CONFIRMATIONS] blocks.
 */
class MerchantSettingsViewModel(private val settings: MerchantSettingsStorage) :
    ViewModelUiState<MerchantSettingsUiState>() {

    private val texts = settings.safeThresholds
        .mapValues { it.value.stripTrailingZeros().toPlainString() }
        .toMutableMap()
    private var currency = settings.currency
    private var saved = false

    override fun createState() = MerchantSettingsUiState(
        currency = currency,
        thresholds = MerchantCurrency.entries.map { it to texts[it].orEmpty() },
        canSave = texts.values.all { parsePositiveFiatAmount(it) != null },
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
        val thresholds = texts.mapValues { (_, text) -> parsePositiveFiatAmount(text) ?: return }
        settings.safeThresholds = thresholds
        settings.currency = currency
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
