package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * A tip the customer adds on the invoice screen before paying. It is a share of the price, and
 * of each part when the bill is split, since every person pays their part on its own.
 */
object InvoiceTip {
    /** The tips offered with a tap; the customer may also type any whole percent up to [MAX_PERCENT]. */
    val PERCENTS = listOf(0, 5, 10)
    const val MAX_PERCENT = 100

    /** The percent typed by the customer, or null when it is not one a tip can be. */
    fun parsePercent(text: String): Int? = text.toIntOrNull()?.takeIf { it in 0..MAX_PERCENT }

    // Like the price, a tip keeps six decimals of ZEC and is rounded up.
    private const val ZATOSHI_STEP = 100L

    fun zatoshi(priceZatoshi: Long, percent: Int): Long {
        val exact = priceZatoshi * percent
        val steps = (exact + PERCENT * ZATOSHI_STEP - 1) / (PERCENT * ZATOSHI_STEP)
        return steps * ZATOSHI_STEP
    }

    fun fiat(price: BigDecimal, percent: Int): BigDecimal =
        (price * percent.toBigDecimal()).divide(PERCENT.toBigDecimal(), 2, RoundingMode.HALF_UP)

    private const val PERCENT = 100L
}

/** The price alone, without the tip. */
val MerchantInvoiceRecord.priceZatoshi: Long
    get() = zatoshi - tipZatoshi

val MerchantInvoiceRecord.tipFiat: BigDecimal
    get() = InvoiceTip.fiat(fiatAmount, tipPercent)

/** The price and the tip in the currency of the price. */
val MerchantInvoiceRecord.totalFiat: BigDecimal
    get() = fiatAmount + tipFiat
