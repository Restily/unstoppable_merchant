package io.horizontalsystems.walletkit.modules.merchant

import android.content.SharedPreferences
import androidx.core.content.edit
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency
import java.math.BigDecimal

/** What the owner sets in Merchant Settings. */
class MerchantSettingsStorage(private val preferences: SharedPreferences) {

    /** The currency a new sale starts in. */
    var currency: MerchantCurrency
        get() = MerchantCurrency.of(preferences.getString(KEY_CURRENCY, null)) ?: MerchantCurrency.KZT
        set(value) = preferences.edit { putString(KEY_CURRENCY, value.code) }

    /** The prices from which a sale waits for more blocks, see [SafePayment]. */
    var safeThresholds: Map<MerchantCurrency, BigDecimal>
        get() = SafePayment.parse(preferences.getString(KEY_SAFE_THRESHOLDS, null))
        set(value) = preferences.edit { putString(KEY_SAFE_THRESHOLDS, SafePayment.format(value)) }

    private companion object {
        const val KEY_CURRENCY = "merchant_currency_code"
        const val KEY_SAFE_THRESHOLDS = "merchant_safe_thresholds"
    }
}
