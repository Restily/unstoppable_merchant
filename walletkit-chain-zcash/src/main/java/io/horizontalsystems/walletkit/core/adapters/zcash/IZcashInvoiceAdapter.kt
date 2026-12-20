package io.horizontalsystems.walletkit.core.adapters.zcash

import io.horizontalsystems.walletkit.core.AdapterState
import kotlinx.coroutines.flow.Flow

/** What Merchant Mode needs of the Zcash wallet to take payments. Nothing here can spend. */
interface IZcashInvoiceAdapter {
    val balanceState: AdapterState
    val balanceStateUpdatedFlow: Flow<Unit>

    /** Height of the newest block the wallet has checked itself, or null until it has any. */
    val chainTip: Long?
    val lastBlockUpdatedFlow: Flow<Unit>

    /**
     * Every payment the wallet has received or sent, the ones still in the mempool included.
     * Emits all of them again on each change.
     */
    val paymentsFlow: Flow<ZcashPayments>

    /**
     * An address no one else was given, with an Orchard receiver only. Unlike
     * [ZcashAdapter.getFreshReceiveAddress] it throws when no new address can be made: two
     * invoices that share an address could not be told apart.
     */
    suspend fun newInvoiceAddress(): String
}

data class ZcashPayments(
    val incoming: List<ZcashIncomingPayment> = emptyList(),
    val outgoing: List<ZcashOutgoingPayment> = emptyList(),
)

/**
 * A received transaction.
 *
 * @param addresses the wallet's own addresses it paid, each reduced to its Orchard receiver.
 * @param minedHeight null while the transaction is in no block the wallet has seen.
 * @param timestamp block time in seconds, null while unknown.
 */
data class ZcashIncomingPayment(
    val txId: String,
    val zatoshi: Long,
    val addresses: Set<String>,
    val memos: List<String>,
    val minedHeight: Long?,
    val timestamp: Long?,
)

/**
 * A sent transaction that carries a memo.
 *
 * @param zatoshi what was sent, without [feeZatoshi].
 * @param isExpired it was never put in a block and no longer can be, so nothing was sent.
 */
data class ZcashOutgoingPayment(
    val txId: String,
    val zatoshi: Long,
    val feeZatoshi: Long,
    val memos: List<String>,
    val isExpired: Boolean,
)
