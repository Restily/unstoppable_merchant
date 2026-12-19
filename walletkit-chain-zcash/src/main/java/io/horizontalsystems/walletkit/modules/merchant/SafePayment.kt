package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency
import java.math.BigDecimal

/**
 * A payment in one block can still be undone by a reorganization of the chain, so a sale from
 * the owner's threshold on counts as paid only after [SAFE_CONFIRMATIONS] blocks, about four
 * minutes. A split sale goes by its whole price, not by each part.
 */
object SafePayment {
    const val SAFE_CONFIRMATIONS = 3

    // About 50 US dollars in each currency.
    val DEFAULT_THRESHOLDS: Map<MerchantCurrency, BigDecimal> = mapOf(
        MerchantCurrency.KZT to BigDecimal(25_000),
        MerchantCurrency.USD to BigDecimal(50),
        MerchantCurrency.EUR to BigDecimal(50),
    )

    fun confirmations(
        price: BigDecimal,
        currency: MerchantCurrency,
        thresholds: Map<MerchantCurrency, BigDecimal>,
    ): Int {
        val threshold = thresholds[currency] ?: DEFAULT_THRESHOLDS.getValue(currency)
        return if (price >= threshold) SAFE_CONFIRMATIONS else 1
    }

    /** The owner's thresholds as stored, `KZT=25000;USD=50`; a currency left out has its default. */
    fun parse(text: String?): Map<MerchantCurrency, BigDecimal> {
        val stored = text.orEmpty().split(";").mapNotNull { pair ->
            val currency = MerchantCurrency.of(pair.substringBefore("=", ""))
            val amount = pair.substringAfter("=", "").toBigDecimalOrNull()?.takeIf { it.signum() > 0 }
            if (currency == null || amount == null) null else currency to amount
        }.toMap()
        return DEFAULT_THRESHOLDS + stored
    }

    fun format(thresholds: Map<MerchantCurrency, BigDecimal>): String =
        MerchantCurrency.entries.mapNotNull { currency ->
            thresholds[currency]?.let { "${currency.code}=${it.stripTrailingZeros().toPlainString()}" }
        }.joinToString(";")
}
