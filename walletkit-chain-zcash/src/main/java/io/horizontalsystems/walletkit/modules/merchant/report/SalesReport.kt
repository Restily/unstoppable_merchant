package io.horizontalsystems.walletkit.modules.merchant.report

import io.horizontalsystems.walletkit.modules.merchant.InvoiceStatus
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoice
import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord
import io.horizontalsystems.walletkit.modules.merchant.heldZatoshi
import io.horizontalsystems.walletkit.modules.merchant.priceZatoshi
import io.horizontalsystems.walletkit.modules.merchant.tipFiat
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The last [days] calendar days with today among them, or everything. A sale belongs to the day
 * it was first paid, or the day it was made while nothing has come.
 */
enum class SalesPeriod(val days: Int?) {
    Today(1), Week(7), Month(30), All(null);

    fun filter(invoices: List<MerchantInvoice>, now: Long, zone: ZoneId): List<MerchantInvoice> {
        val start = start(now, zone) ?: return invoices
        return invoices.filter { (it.record.firstPaymentAt ?: it.record.createdAt) >= start }
    }

    private fun start(now: Long, zone: ZoneId): Long? {
        val days = days ?: return null
        val today: LocalDate = Instant.ofEpochSecond(now).atZone(zone).toLocalDate()
        return today.minusDays(days - 1L).atStartOfDay(zone).toEpochSecond()
    }
}

/**
 * What the paid sales brought.
 *
 * @param fiat the price of what was sold, by currency code. It is the price at the time of the
 * sale: the money itself is [zatoshi] of ZEC, tips included.
 * @param tips the tips on top of [fiat], by currency code; only currencies with a tip are in it.
 */
data class SalesSummary(
    val count: Int,
    val fiat: Map<String, BigDecimal>,
    val zatoshi: Long,
    val tips: Map<String, BigDecimal> = emptyMap(),
) {

    companion object {
        fun of(invoices: List<MerchantInvoice>): SalesSummary {
            val paid = invoices.filter { it.status is InvoiceStatus.Paid }
            return SalesSummary(
                count = paid.size,
                fiat = paid.groupBy { it.record.fiatCode }
                    .mapValues { (_, sales) -> sales.sumOf(::soldFor) },
                zatoshi = paid.sumOf { it.record.heldZatoshi },
                tips = paid.filter { it.record.isTipPaid }.groupBy { it.record.fiatCode }
                    .mapValues { (_, sales) -> sales.sumOf { it.record.tipFiat } },
            )
        }

        // An underpaid sale the merchant settled for counts for the part that was paid: the
        // price first, the tip only once all of it came.
        private fun soldFor(invoice: MerchantInvoice): BigDecimal {
            val record = invoice.record
            if (record.heldZatoshi >= record.priceZatoshi) return record.fiatAmount
            return (record.fiatAmount * record.heldZatoshi.toBigDecimal())
                .divide(record.priceZatoshi.toBigDecimal(), 2, RoundingMode.HALF_UP)
        }

        private val MerchantInvoiceRecord.isTipPaid: Boolean
            get() = tipZatoshi > 0 && heldZatoshi >= zatoshi
    }
}
