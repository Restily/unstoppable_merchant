package io.horizontalsystems.walletkit.modules.merchant.report

import io.horizontalsystems.walletkit.core.storage.SecretString
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoice
import io.horizontalsystems.walletkit.modules.merchant.paid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.util.Locale

class MerchantCsvTest {

    private val sale = paid(due = 1_000_000, received = 1_500_000) {
        it.copy(
            note = SecretString("Latte"),
            firstPaymentAt = it.createdAt + 60,
            txIds = "aa,bb",
            refundedZatoshi = 490_000,
            refundFeeZatoshi = 10_000,
            refundTxIds = "cc",
        )
    }

    @Test
    fun `a sale is one row under the header`() {
        val lines = csv(Locale.US, sale).removePrefix("\uFEFF").split("\r\n")

        assertEquals(
            "created_at,reference,item,status,price,currency,rate_per_zec,rate_source,zec_due,zec_received," +
                "zec_refunded,zec_refund_fee,zec_kept,paid_at,payment_tx_ids,refund_tx_ids,tip_percent,tip,zec_tip",
            lines[0],
        )
        assertEquals(
            "2027-01-15 13:00:00,AAAA2222,Latte,paid,3000,KZT,300000,market,0.01000000,0.01500000," +
                "0.00490000,0.00010000,0.01000000,2027-01-15 13:01:00,aa bb,cc,0,0.00,0.00000000",
            lines[1],
        )
        assertEquals(listOf(""), lines.drop(2))
    }

    @Test
    fun `a locale with a decimal comma gets semicolons between columns`() {
        val row = csv(Locale.forLanguageTag("ru-KZ"), sale).lines()[1]

        assertTrue(row, row.contains(";3000;KZT;300000;market;0,01000000;0,01500000;"))
    }

    @Test
    fun `text that would break the table is quoted`() {
        assertTrue(csv(Locale.US, item("Tea, \"green\"")).contains(",\"Tea, \"\"green\"\"\","))
        assertTrue(csv(Locale.US, item("two\nlines")).contains(",\"two\nlines\","))
    }

    @Test
    fun `an item cannot smuggle a formula into the spreadsheet`() {
        assertTrue(csv(Locale.US, item("=1+1")).contains(",'=1+1,"))
        assertTrue(csv(Locale.US, item("@SUM")).contains(",'@SUM,"))
        assertTrue(csv(Locale.US, item("  =1+1")).contains(",'  =1+1,"))
        assertTrue(csv(Locale.US, item("＝1+1")).contains(",'＝1+1,"))
        assertTrue(csv(Locale.US, item("Latte - large")).contains(",Latte - large,"))
    }

    private fun item(text: String) = sale.copy(record = sale.record.copy(note = SecretString(text)))

    private fun csv(locale: Locale, vararg sales: MerchantInvoice) =
        MerchantCsv(ZoneId.of("Asia/Almaty"), locale).write(sales.toList())
}
