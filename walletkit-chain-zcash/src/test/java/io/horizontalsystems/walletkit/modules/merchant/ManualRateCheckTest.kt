package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantRate
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantRateState
import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal

class ManualRateCheckTest {

    private val market = BigDecimal("300000")

    @Test
    fun `a rate within ten percent of the market is accepted`() {
        assertEquals(ManualRateCheck.Accepted, ManualRateCheck.of(BigDecimal("300000"), market))
        assertEquals(ManualRateCheck.Accepted, ManualRateCheck.of(BigDecimal("330000"), market))
        assertEquals(ManualRateCheck.Accepted, ManualRateCheck.of(BigDecimal("270000"), market))
    }

    @Test
    fun `a rate further from the market is refused`() {
        assertEquals(ManualRateCheck.TooFar(market), ManualRateCheck.of(BigDecimal("330000.01"), market))
        assertEquals(ManualRateCheck.TooFar(market), ManualRateCheck.of(BigDecimal("269999.99"), market))
        // The price in ZEC would be a hundredth of what it should be.
        assertEquals(ManualRateCheck.TooFar(market), ManualRateCheck.of(BigDecimal("30000000"), market))
    }

    @Test
    fun `without a market rate the rate is allowed unchecked`() {
        assertEquals(ManualRateCheck.Unchecked, ManualRateCheck.of(BigDecimal("1"), null))
        assertEquals(ManualRateCheck.Unchecked, ManualRateCheck.of(BigDecimal("1"), BigDecimal.ZERO))
    }

    private val available = MerchantRateState.Available(MerchantRate(market, updatedAt = 1))

    @Test
    fun `a sale uses the market rate until one is typed`() {
        assertEquals(SaleRate(available.rate, null), SaleRate.of(null, available, now = 5))
    }

    @Test
    fun `a typed rate close to the market prices the sale`() {
        val sale = SaleRate.of("310000,5", available, now = 5)

        assertEquals(MerchantRate(BigDecimal("310000.5"), 5, isManual = true), sale.rate)
        assertEquals(ManualRateCheck.Accepted, sale.manualCheck)
    }

    @Test
    fun `a typed rate far from the market prices nothing`() {
        val sale = SaleRate.of("30000000", available, now = 5)

        assertEquals(null, sale.rate)
        assertEquals(ManualRateCheck.TooFar(market), sale.manualCheck)
    }

    @Test
    fun `a typed rate without a market rate prices the sale, unchecked`() {
        val sale = SaleRate.of("1", MerchantRateState.Unavailable, now = 5)

        assertEquals(MerchantRate(BigDecimal.ONE, 5, isManual = true), sale.rate)
        assertEquals(ManualRateCheck.Unchecked, sale.manualCheck)
    }

    @Test
    fun `a cashier cannot price a sale at a rate nothing checks`() {
        val sale = SaleRate.of("1", MerchantRateState.Unavailable, now = 5, allowUnchecked = false)

        assertEquals(null, sale.rate)
        assertEquals(ManualRateCheck.NoMarket, sale.manualCheck)
        // With a market rate to check it against, a close rate is still taken.
        val close = SaleRate.of("300000", available, now = 5, allowUnchecked = false)
        assertEquals(ManualRateCheck.Accepted, close.manualCheck)
    }

    @Test
    fun `an empty or zero rate prices nothing`() {
        assertEquals(SaleRate(null, null), SaleRate.of("", available, now = 5))
        assertEquals(SaleRate(null, null), SaleRate.of("0", available, now = 5))
    }
}
