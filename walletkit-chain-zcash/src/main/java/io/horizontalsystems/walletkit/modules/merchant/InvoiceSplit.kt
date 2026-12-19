package io.horizontalsystems.walletkit.modules.merchant

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * One sale shared equally by several people, each paying an invoice of their own.
 *
 * The parts add up to the sale exactly: what does not divide evenly goes to the first part,
 * so nobody is asked for less than their share and the merchant gets the whole price.
 */
object InvoiceSplit {
    const val MAX_PARTS = 10

    // Amounts in ZEC keep six decimals (see InvoiceAmount), so a part does too.
    private const val ZATOSHI_STEP = 100L

    data class Part(val fiatAmount: BigDecimal, val zatoshi: Long)

    /** Null when a part would be too small to pay, or [parts] is out of range. */
    fun split(fiatAmount: BigDecimal, zatoshi: Long, parts: Int): List<Part>? {
        if (parts !in 1..MAX_PARTS) return null
        val fiat = if (parts == 1) listOf(fiatAmount) else divide(cents(fiatAmount), parts, step = 1).map(::fromCents)
        val zec = divide(zatoshi, parts, ZATOSHI_STEP)
        return fiat.zip(zec, ::Part)
            .takeIf { list -> list.all { it.fiatAmount.signum() > 0 && it.zatoshi >= InvoiceAmount.MIN_ZATOSHI } }
    }

    // The price is typed with two decimals at most (see NewSaleViewModel).
    private fun cents(amount: BigDecimal): Long = amount.movePointRight(2).setScale(0, RoundingMode.UP).longValueExact()

    private fun fromCents(cents: Long): BigDecimal = BigDecimal.valueOf(cents, 2)

    // Equal parts in whole steps; the remainder, in whole steps too, goes to the first.
    private fun divide(total: Long, parts: Int, step: Long): List<Long> {
        val steps = total / step
        val base = steps / parts * step
        val first = total - base * (parts - 1)
        return listOf(first) + List(parts - 1) { base }
    }
}
