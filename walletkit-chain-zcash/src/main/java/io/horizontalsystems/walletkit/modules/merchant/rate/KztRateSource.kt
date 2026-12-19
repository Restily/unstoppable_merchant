package io.horizontalsystems.walletkit.modules.merchant.rate

import io.horizontalsystems.walletkit.core.managers.APIClient
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.http.GET
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * The official dollar rate of the National Bank of Kazakhstan. The request names no amount and
 * no wallet: all the bank learns is that someone asked for the day's rates.
 */
class KztRateSource(
    private val fetch: suspend () -> String = { api.rates() },
    private val clock: Clock = Clock.system(ZoneId.of("Asia/Almaty")),
) {
    private val mutex = Mutex()
    private var cached: KztRate? = null
    private var askAgainAt = Instant.MIN

    /** Throws when there is no usable rate. The bank sets it once a day, so an hour-old one is kept. */
    suspend fun rate(): KztRate = mutex.withLock {
        val now = clock.instant()
        cached?.takeIf { now < askAgainAt }?.let { return it }

        val rate = KztRate.parse(fetch())?.takeUnless { it.isStale(LocalDate.now(clock)) }
            ?: throw IllegalStateException("No current tenge rate in the feed")
        cached = rate
        askAgainAt = now + Duration.ofHours(1)
        rate
    }

    private interface Api {
        @GET("rss/rates_all.xml")
        suspend fun rates(): String
    }

    private companion object {
        val api: Api by lazy {
            APIClient.retrofit("https://nationalbank.kz/", timeout = 15).create(Api::class.java)
        }
    }
}
