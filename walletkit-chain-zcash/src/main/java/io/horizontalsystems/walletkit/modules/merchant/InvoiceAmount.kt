package io.horizontalsystems.walletkit.modules.merchant

import java.math.BigDecimal
import java.math.RoundingMode

/** Conversion of a price into the ZEC the customer pays. */
object InvoiceAmount {
    private const val ZEC_DECIMALS = 8

    // Six decimals keep the amount readable, and round it by well under a cent.
    private const val PRICE_DECIMALS = 6

    /**
     * Below this a payment costs more to spend than it is worth: the conventional fee of
     * ZIP 317 charges 5,000 zatoshi for each note.
     */
    const val MIN_ZATOSHI = 10_000L

    // All the ZEC there will ever be. A larger amount is a typo, and would overflow.
    private val maxZec = BigDecimal(21_000_000)

    /**
     * The zatoshi due for [fiatAmount] when one ZEC costs [rate], rounded up so that the
     * merchant is never paid less than the price. Null when the amount cannot be asked for.
     */
    fun zatoshi(fiatAmount: BigDecimal, rate: BigDecimal): Long? {
        if (fiatAmount.signum() <= 0 || rate.signum() <= 0) return null
        // Rounded up in one step: a quotient rounded to a precision first could drop the last cent.
        return fiatAmount.divide(rate, PRICE_DECIMALS, RoundingMode.UP)
            .takeIf { it <= maxZec }
            ?.movePointRight(ZEC_DECIMALS)
            ?.longValueExact()
            ?.takeIf { it >= MIN_ZATOSHI }
    }

    fun zec(zatoshi: Long): BigDecimal = BigDecimal.valueOf(zatoshi, ZEC_DECIMALS)
}
