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

    /** Like the price, a tip keeps six decimals of ZEC and is rounded up. */
    fun zatoshi(priceZatoshi: Long, percent: Int): Long {
        val step = InvoiceAmount.ZATOSHI_STEP
        val steps = (priceZatoshi * percent + PERCENT * step - 1) / (PERCENT * step)
        return steps * step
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
