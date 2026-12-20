package io.horizontalsystems.walletkit.modules.merchant.report

import io.horizontalsystems.walletkit.modules.merchant.InvoiceStatus
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoice
import io.horizontalsystems.walletkit.modules.merchant.invoice
import io.horizontalsystems.walletkit.modules.merchant.paid
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.time.ZoneId
import java.time.ZonedDateTime

class SalesReportTest {

    private val zone = ZoneId.of("Asia/Almaty")
    private val now = ZonedDateTime.of(2026, 12, 19, 14, 0, 0, 0, zone)

    @Test
    fun `a period is made of whole calendar days`() {
        val midnight = now.toLocalDate().atStartOfDay(zone)
        val today = sale(midnight)
        val lateYesterday = sale(midnight.minusSeconds(1))
        val sixDaysAgo = sale(midnight.minusDays(6))
        val sevenDaysAgo = sale(midnight.minusDays(6).minusSeconds(1))
        val all = listOf(today, lateYesterday, sixDaysAgo, sevenDaysAgo)

        assertEquals(listOf(today), filter(SalesPeriod.Today, all))
        assertEquals(listOf(today, lateYesterday, sixDaysAgo), filter(SalesPeriod.Week, all))
        assertEquals(all, filter(SalesPeriod.Month, all))
        assertEquals(all, filter(SalesPeriod.All, all))
    }

    @Test
    fun `a sale belongs to the day it was paid`() {
        val midnight = now.toLocalDate().atStartOfDay(zone)
        val paidToday = paid(1_000_000, 1_000_000) {
            it.copy(
                createdAt = midnight.minusMinutes(5).toEpochSecond(),
                firstPaymentAt = midnight.plusMinutes(1).toEpochSecond(),
            )
        }
        val madeYesterday = sale(midnight.minusMinutes(5))

        assertEquals(listOf(paidToday), filter(SalesPeriod.Today, listOf(paidToday, madeYesterday)))
    }

    @Test
    fun `only paid sales count, each currency on its own`() {
        val summary = SalesSummary.of(
            listOf(
                paid(1_000_000, 1_000_000),
                paid(2_000_000, 2_000_000) { it.copy(fiatCode = "USD", fiatAmount = BigDecimal("10")) },
                paid(1_000_000, 1_000_000),
                MerchantInvoice(invoice(), InvoiceStatus.Expired),
                paid(1_000_000, 400_000),
            )
        )

        assertEquals(3, summary.count)
        assertEquals(mapOf("KZT" to BigDecimal("6000"), "USD" to BigDecimal("10")), summary.fiat)
        assertEquals(4_000_000, summary.zatoshi)
    }

    @Test
    fun `an overpayment is ZEC in hand but no higher price`() {
        val summary = SalesSummary.of(listOf(paid(1_000_000, 1_500_000)))

        assertEquals(BigDecimal("3000"), summary.fiat["KZT"])
        assertEquals(1_500_000, summary.zatoshi)
    }

    @Test
    fun `an accepted underpayment counts for what was paid`() {
        val summary = SalesSummary.of(listOf(paid(1_000_000, 900_000) { it.copy(acceptedAt = it.createdAt, acceptedZatoshi = 900_000) }))

        assertEquals(BigDecimal("2700.00"), summary.fiat["KZT"])
        assertEquals(900_000, summary.zatoshi)
    }

    @Test
    fun `tips are counted apart from the price`() {
        val tipped = paid(1_100_000, 1_100_000) { it.copy(tipPercent = 10, tipZatoshi = 100_000) }
        val summary = SalesSummary.of(listOf(tipped, paid(1_000_000, 1_000_000)))

        assertEquals(BigDecimal("6000"), summary.fiat["KZT"])
        assertEquals(mapOf("KZT" to BigDecimal("300.00")), summary.tips)
        assertEquals(2_100_000, summary.zatoshi)
    }

    private fun filter(period: SalesPeriod, sales: List<MerchantInvoice>) =
        period.filter(sales, now.toEpochSecond(), zone)

    private fun sale(at: ZonedDateTime) = paid(1_000_000, 1_000_000) { it.copy(createdAt = at.toEpochSecond()) }
}
