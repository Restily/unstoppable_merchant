package io.horizontalsystems.walletkit.modules.merchant.rate

import java.math.BigDecimal
import java.math.MathContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/** Tenge for one US dollar, as the National Bank of Kazakhstan set it for [date]. */
data class KztRate(val tengePerDollar: BigDecimal, val date: LocalDate) {

    /** The bank sets no rates on days off, so a few days of age are normal. */
    fun isStale(today: LocalDate): Boolean = date.isBefore(today.minusDays(MAX_AGE_DAYS))

    companion object {
        private const val MAX_AGE_DAYS = 5L
        private val dateFormat = DateTimeFormatter.ofPattern("dd.MM.yyyy")
        private val itemRegex = Regex("<item>(.*?)</item>", RegexOption.DOT_MATCHES_ALL)

        /** Reads the dollar out of the bank's feed of all rates; null when it is not there. */
        fun parse(feed: String): KztRate? {
            val item = itemRegex.findAll(feed)
                .map { it.groupValues[1] }
                .firstOrNull { it.tag("title") == "USD" }
            val price = item?.positiveNumber("description")
            val units = item?.positiveNumber("quant")
            val date = item?.date("pubDate")

            if (price == null || units == null || date == null) return null
            return KztRate(price.divide(units, MathContext.DECIMAL64), date)
        }

        private fun String.positiveNumber(tag: String): BigDecimal? =
            tag(tag)?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }

        private fun String.date(tag: String): LocalDate? = try {
            LocalDate.parse(tag(tag).orEmpty(), dateFormat)
        } catch (_: DateTimeParseException) {
            null
        }

        private fun String.tag(name: String): String? =
            Regex("<$name>\\s*(.*?)\\s*</$name>", RegexOption.DOT_MATCHES_ALL).find(this)?.groupValues?.get(1)
    }
}
