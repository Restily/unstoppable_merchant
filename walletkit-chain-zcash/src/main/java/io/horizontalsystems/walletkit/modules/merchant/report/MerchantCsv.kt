package io.horizontalsystems.walletkit.modules.merchant.report

import io.horizontalsystems.walletkit.modules.merchant.InvoiceAmount
import io.horizontalsystems.walletkit.modules.merchant.InvoiceStatus
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoice
import io.horizontalsystems.walletkit.modules.merchant.heldZatoshi
import io.horizontalsystems.walletkit.modules.merchant.tipFiat
import java.math.BigDecimal
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Writes sales as a table for a spreadsheet or an accounting program (RFC 4180).
 *
 * The names of the columns and the statuses are the same in every language, so that a template
 * made for the file keeps working. Numbers follow the locale: a spreadsheet of a country with a
 * decimal comma reads neither a comma between columns nor a point in a number.
 */
class MerchantCsv(private val zone: ZoneId, locale: Locale) {

    private val decimalSeparator = DecimalFormatSymbols.getInstance(locale).decimalSeparator
    private val columnSeparator = if (decimalSeparator == ',') ';' else ','
    private val quotedChars = setOf(columnSeparator, '"', '\n', '\r')

    fun write(invoices: List<MerchantInvoice>): String {
        val rows = listOf(columns.map { it.first }) + invoices.map { invoice -> columns.map { it.second(invoice) } }
        return BYTE_ORDER_MARK + rows.joinToString("") { row ->
            row.joinToString(columnSeparator.toString(), transform = ::quoted) + "\r\n"
        }
    }

    private val columns: List<Pair<String, (MerchantInvoice) -> String>> = listOf(
        "created_at" to { time(it.record.createdAt) },
        "reference" to { it.record.reference },
        "item" to { text(it.record.note?.value.orEmpty()) },
        "status" to { status(it.status) },
        "price" to { number(it.record.fiatAmount) },
        "currency" to { it.record.fiatCode },
        "rate_per_zec" to { number(it.record.rate) },
        "rate_source" to { if (it.record.rateIsManual) "manual" else "market" },
        "zec_due" to { zec(it.record.zatoshi) },
        "zec_received" to { zec(it.record.receivedZatoshi) },
        "zec_refunded" to { zec(it.record.refundedZatoshi) },
        "zec_refund_fee" to { zec(it.record.refundFeeZatoshi) },
        "zec_kept" to { zec(it.record.heldZatoshi) },
        "paid_at" to { invoice -> invoice.record.firstPaymentAt?.let(::time).orEmpty() },
        "payment_tx_ids" to { it.record.txIds.replace(',', ' ') },
        "refund_tx_ids" to { it.record.refundTxIds.replace(',', ' ') },
        // Added later, so at the end: zec_due above already includes the tip.
        "tip_percent" to { it.record.tipPercent.toString() },
        "tip" to { number(it.record.tipFiat) },
        "zec_tip" to { zec(it.record.tipZatoshi) },
    )

    private fun status(status: InvoiceStatus): String = when (status) {
        is InvoiceStatus.Waiting -> "waiting"
        is InvoiceStatus.Underpaid -> "underpaid"
        InvoiceStatus.Seen -> "unconfirmed"
        is InvoiceStatus.Confirming -> "confirming"
        is InvoiceStatus.Paid -> if (status.forgivenZatoshi > 0) "paid_in_part" else "paid"
        InvoiceStatus.Refunded -> "refunded"
        InvoiceStatus.Expired -> "expired"
        InvoiceStatus.Canceled -> "canceled"
    }

    private fun time(seconds: Long): String = timeFormat.format(Instant.ofEpochSecond(seconds).atZone(zone))

    private fun zec(zatoshi: Long): String = number(InvoiceAmount.zec(zatoshi))

    private fun number(value: BigDecimal): String = value.toPlainString().replace('.', decimalSeparator)

    // A spreadsheet runs a cell that starts with one of these as a formula, also after spaces.
    private fun text(value: String): String =
        if (value.trimStart(' ').firstOrNull() in FORMULA_STARTS) "'$value" else value

    private fun quoted(value: String): String =
        if (value.any { it in quotedChars }) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }

    private companion object {
        // Without it Excel takes the file for one in the old Windows encoding.
        const val BYTE_ORDER_MARK = "\uFEFF"
        val FORMULA_STARTS = setOf('=', '+', '-', '@', '\t', '\r', '\n', '|', '＝', '＋', '－', '＠')
        val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
    }
}
