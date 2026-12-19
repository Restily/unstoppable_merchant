package io.horizontalsystems.walletkit.modules.merchant.rate

import io.horizontalsystems.marketkit.models.CoinPrice
import io.horizontalsystems.walletkit.core.managers.MarketKitWrapper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import timber.log.Timber
import java.math.BigDecimal

/** Price of one ZEC. [updatedAt] is in seconds. */
data class MerchantRate(val value: BigDecimal, val updatedAt: Long, val isManual: Boolean = false)

sealed class MerchantRateState {
    data object Loading : MerchantRateState()
    data class Available(val rate: MerchantRate) : MerchantRateState()

    /** No rate, or only one too old to set a price by. */
    data object Unavailable : MerchantRateState()
}

class MerchantRateRepository(
    private val latestPrice: (coinUid: String, currencyCode: String) -> CoinPrice?,
    private val prices: (coinUid: String, currencyCode: String) -> Flow<CoinPrice>,
    private val kztRateSource: KztRateSource,
    private val requestPrices: (currencyCode: String) -> Unit = {},
) {
    constructor(marketKit: MarketKitWrapper, kztRateSource: KztRateSource) : this(
        latestPrice = marketKit::coinPrice,
        prices = { coinUid, currencyCode -> marketKit.coinPriceObservable("merchant", coinUid, currencyCode) },
        kztRateSource = kztRateSource,
        requestPrices = { currencyCode -> marketKit.refreshCoinPrices(currencyCode) },
    )

    /**
     * The price of ZEC in [currency], again with each update. Each [refresh] asks the price
     * service for new prices, which come with the updates, and looks at the last price again,
     * which is how a price that has stopped updating is noticed.
     */
    fun rates(currency: MerchantCurrency, refresh: Flow<Unit>): Flow<MerchantRateState> = when (currency) {
        MerchantCurrency.USD, MerchantCurrency.EUR -> zecPrice(currency.code, refresh) { it }
        MerchantCurrency.KZT -> zecPrice(MerchantCurrency.USD.code, refresh) { dollars ->
            dollars * kztRateSource.rate().tengePerDollar
        }
    }

    private fun zecPrice(
        currencyCode: String,
        refresh: Flow<Unit>,
        convert: suspend (BigDecimal) -> BigDecimal,
    ): Flow<MerchantRateState> = flow {
        emit(MerchantRateState.Loading)
        val updates = merge(
            prices(ZEC_UID, currencyCode),
            refresh.map {
                requestPrices(currencyCode)
                latestPrice(ZEC_UID, currencyCode)
            },
        )
        emitAll(updates.map { state(it, convert) })
    }

    private suspend fun state(
        price: CoinPrice?,
        convert: suspend (BigDecimal) -> BigDecimal,
    ): MerchantRateState {
        if (price == null || price.expired) return MerchantRateState.Unavailable
        return try {
            MerchantRateState.Available(MerchantRate(convert(price.value), price.timestamp))
        } catch (e: CancellationException) {
            throw e
        } catch (expected: Exception) {
            Timber.w(expected, "No merchant rate")
            MerchantRateState.Unavailable
        }
    }

    private companion object {
        const val ZEC_UID = "zcash"
    }
}
