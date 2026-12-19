package io.horizontalsystems.walletkit.core.adapters.zcash

import java.math.BigDecimal

/**
 * What Merchant Mode needs of the wallet to work out a refund, and nothing that spends: the refund
 * itself is sent from the wallet's send screen, where the merchant confirms it.
 */
interface IZcashRefundQuoteAdapter {
    val availableBalance: BigDecimal

    suspend fun validate(address: String): ZcashAdapter.ZCashAddressType
    suspend fun fee(amount: BigDecimal, address: String, memo: String): BigDecimal
}
