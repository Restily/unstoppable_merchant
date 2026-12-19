package io.horizontalsystems.walletkit.core.adapters.zcash

import cash.z.ecc.android.sdk.Synchronizer
import cash.z.ecc.android.sdk.model.TransactionOverview
import cash.z.ecc.android.sdk.model.TransactionState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList

/**
 * Reads the wallet's payments with their memos, and the received ones together with the address
 * each one paid. The transactions list leaves that address out, because the SDK answers it per transaction for sent ones only; its
 * batched read covers the received ones too.
 */
internal class ZcashPaymentsReader(private val synchronizer: Synchronizer) {

    // Memos of a stored transaction never change, and a memo read goes through the native library.
    private val memoCache = mutableMapOf<String, List<String>>()
    private val orchardAddressCache = mutableMapOf<String, String>()

    val flow: Flow<ZcashPayments> = synchronizer.allTransactions
        .conflate()
        .map(::payments)
        .distinctUntilChanged()

    private suspend fun payments(transactions: List<TransactionOverview>) =
        ZcashPayments(incoming(transactions), outgoing(transactions))

    private suspend fun outgoing(transactions: List<TransactionOverview>): List<ZcashOutgoingPayment> =
        transactions
            .filter { it.isSentTransaction && !it.isShielding && it.memoCount > 0 }
            .map { transaction ->
                val fee = transaction.feePaid?.value ?: 0
                ZcashOutgoingPayment(
                    txId = transaction.txId.txIdString(),
                    // The net value is all that left the wallet, the fee included.
                    zatoshi = (transaction.netValue.value - fee).coerceAtLeast(0),
                    feeZatoshi = fee,
                    memos = memos(transaction),
                    isExpired = transaction.transactionState == TransactionState.Expired,
                )
            }

    private suspend fun incoming(transactions: List<TransactionOverview>): List<ZcashIncomingPayment> {
        val incoming = transactions.filter {
            !it.isSentTransaction && !it.isShielding && it.transactionState != TransactionState.Expired
        }
        if (incoming.isEmpty()) return emptyList()

        val recipients = synchronizer.getRecipients()
        return incoming.map { transaction ->
            ZcashIncomingPayment(
                txId = transaction.txId.txIdString(),
                zatoshi = transaction.netValue.value,
                addresses = recipients[transaction.txId].orEmpty()
                    .mapNotNull { it.addressValue }
                    .map { orchardOnly(it) }
                    .toSet(),
                memos = memos(transaction),
                minedHeight = transaction.minedHeight?.value,
                timestamp = transaction.blockTimeEpochSeconds,
            )
        }
    }

    private suspend fun memos(transaction: TransactionOverview): List<String> {
        val txId = transaction.txId.txIdString()
        memoCache[txId]?.let { return it }

        val memos = synchronizer.getMemos(transaction).toList().filter { it.isNotBlank() }
        // A transaction found ahead of the scan may get its memo later, so nothing is kept yet.
        if (memos.isNotEmpty()) memoCache[txId] = memos
        return memos
    }

    // The wallet database keeps an address with every receiver it was made with, while an
    // invoice shows the Orchard one alone, so both sides are compared in that form.
    private suspend fun orchardOnly(address: String): String =
        orchardAddressCache[address] ?: ZcashNu8.orchardOnly(address).also { orchardAddressCache[address] = it }
}
