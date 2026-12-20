package io.horizontalsystems.walletkit.core.adapters.zcash

import java.math.BigDecimal

/**
 * What Merchant Mode needs of the wallet to work out a refund, and nothing that spends: the refund
 * itself is sent from the wallet's send screen, where the merchant confirms it.
 */
interface IZcashRefundQuoteAdapter {
    val availableBalance: BigDecimal

    /**
     * Whether [address] pays this wallet: its standing address, or one of [handedOut], the addresses
     * it made for others, whichever receivers they are written with.
     */
    suspend fun isOwnAddress(address: String, handedOut: Set<String>): Boolean

    suspend fun validate(address: String): ZcashAdapter.ZCashAddressType
    suspend fun fee(amount: BigDecimal, address: String, memo: String): BigDecimal
}
