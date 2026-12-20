package io.horizontalsystems.walletkit.modules.merchant.rate

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.math.BigDecimal
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class KztRateTest {

    private val date = LocalDate.of(2026, 12, 19)

    @Test
    fun `the dollar is read out of the feed`() {
        assertEquals(KztRate(BigDecimal("463.42"), date), KztRate.parse(feed()))
    }

    @Test
    fun `a rate for several units is divided`() {
        assertEquals(0, BigDecimal("4.6342").compareTo(KztRate.parse(feed(units = "100"))?.tengePerDollar))
    }

    @Test
    fun `a feed without a usable dollar rate gives none`() {
        assertNull(KztRate.parse(""))
        assertNull(KztRate.parse("<html>Service unavailable</html>"))
        assertNull(KztRate.parse(feed(code = "EUR")))
        assertNull(KztRate.parse(feed(price = "0")))
        assertNull(KztRate.parse(feed(price = "n/a")))
        assertNull(KztRate.parse(feed(date = "2026-12-19")))
    }

    @Test
    fun `a rate survives a weekend but not a week`() {
        val rate = KztRate(BigDecimal.ONE, date)

        assertFalse(rate.isStale(date.plusDays(5)))
        assertTrue(rate.isStale(date.plusDays(6)))
    }

    @Test
    fun `the bank is asked once an hour`() = runBlocking {
        var requests = 0
        val clock = TestClock(Instant.parse("2026-12-19T08:00:00Z"))
        val source = KztRateSource(fetch = { requests++; feed() }, clock = clock)

        source.rate()
        source.rate()
        assertEquals(1, requests)

        clock.now += Duration.ofHours(1)
        source.rate()
        assertEquals(2, requests)
    }

    @Test
    fun `the last rate serves while the bank does not answer, until it is stale`() = runBlocking {
        val clock = TestClock(Instant.parse("2026-12-19T08:00:00Z"))
        var isBankUp = true
        val source = KztRateSource(fetch = { if (isBankUp) feed() else throw IOException("down") }, clock = clock)
        val rate = source.rate()

        isBankUp = false
        clock.now += Duration.ofHours(2)
        assertEquals(rate, source.rate())

        clock.now += Duration.ofDays(6)
        assertThrows(IOException::class.java) { runBlocking { source.rate() } }
        Unit
    }

    @Test
    fun `an old feed is refused`() {
        val source = KztRateSource(fetch = { feed() }, clock = TestClock(Instant.parse("2026-12-30T08:00:00Z")))

        assertThrows(IllegalStateException::class.java) { runBlocking { source.rate() } }
    }

    private class TestClock(var now: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = now
    }

    // The shape of https://nationalbank.kz/rss/rates_all.xml
    private fun feed(
        code: String = "USD",
        price: String = "463.42",
        units: String = "1",
        date: String = "19.12.2026",
    ) = """
        <?xml version="1.0" encoding="utf-8"?>
        <rss version="2.0"><channel><title>Official exchange rates</title>
            <item>
                <title>AMD</title>
                <pubDate>19.12.2026</pubDate>
                <description>12.98</description>
                <quant>10</quant>
            </item>
            <item>
                <title>$code</title>
                <pubDate>$date</pubDate>
                <description>$price</description>
                <quant>$units</quant>
                <change>-0.05</change>
            </item>
        </channel></rss>
    """.trimIndent()
}
