package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantRate
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantRateState
import java.math.BigDecimal

/**
 * Whether a rate typed by hand may price a sale. A rate far from the market would let whoever
 * types it sell for a fraction of the price while the sale shows the full price, so it may stray
 * from the market rate by [MAX_DEVIATION_PERCENT] at most.
 */
sealed class ManualRateCheck {
    data object Accepted : ManualRateCheck()

    /** Allowed, but there is no market rate to hold it against. */
    data object Unchecked : ManualRateCheck()

    /** Refused: there is no market rate to hold it against, and a cashier has the phone. */
    data object NoMarket : ManualRateCheck()

    data class TooFar(val marketRate: BigDecimal) : ManualRateCheck()

    companion object {
        const val MAX_DEVIATION_PERCENT = 10

        fun of(manual: BigDecimal, market: BigDecimal?): ManualRateCheck {
            if (market == null || market.signum() <= 0) return Unchecked
            // |manual - market| <= market * 10%, kept in integers of percent to avoid rounding.
            val deviation = (manual - market).abs().multiply(BigDecimal(100))
            val allowed = market.multiply(BigDecimal(MAX_DEVIATION_PERCENT))
            return if (deviation <= allowed) Accepted else TooFar(market)
        }
    }
}

/**
 * The rate a sale is priced at: the market's, or the one typed by hand when it passes
 * [ManualRateCheck]. [manualCheck] is null while no rate is typed. A rate that cannot be checked
 * is taken only when [allowUnchecked], which a cashier is not.
 */
data class SaleRate(val rate: MerchantRate?, val manualCheck: ManualRateCheck?) {
    companion object {
        fun of(
            manualRateText: String?,
            market: MerchantRateState,
            now: Long,
            allowUnchecked: Boolean = true,
        ): SaleRate {
            val marketRate = (market as? MerchantRateState.Available)?.rate
            val manual = manualRateText?.let(::parsePositiveFiatAmount)
            val check = manual?.let { ManualRateCheck.of(it, marketRate?.value) }
                ?.let { if (it == ManualRateCheck.Unchecked && !allowUnchecked) ManualRateCheck.NoMarket else it }
            val rate = when {
                manualRateText == null -> marketRate
                manual == null || check is ManualRateCheck.TooFar || check == ManualRateCheck.NoMarket -> null
                else -> MerchantRate(manual, now, isManual = true)
            }
            return SaleRate(rate, check)
        }
    }
}

/** An amount as typed: a comma is what most keyboards in the region offer for the decimal point. */
internal fun parseFiatAmount(text: String): BigDecimal? = text.replace(',', '.').toBigDecimalOrNull()

/** A price, a rate or a threshold: zero and less mean nothing there. */
internal fun parsePositiveFiatAmount(text: String): BigDecimal? = parseFiatAmount(text)?.takeIf { it.signum() > 0 }
