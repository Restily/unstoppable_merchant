package io.horizontalsystems.walletkit.core.adapters.zcash

import cash.z.ecc.android.sdk.Synchronizer
import cash.z.ecc.android.sdk.model.Account
import cash.z.ecc.android.sdk.model.UnifiedAddressRequest
import io.horizontalsystems.walletkit.core.AdapterState
import io.horizontalsystems.walletkit.core.IBalanceAdapter
import io.horizontalsystems.walletkit.core.ITransactionsAdapter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

internal class ZcashInvoiceAdapter(
    private val synchronizer: Synchronizer,
    private val account: Account,
    private val balanceAdapter: IBalanceAdapter,
    private val transactionsAdapter: ITransactionsAdapter,
) : IZcashInvoiceAdapter {

    override val balanceState: AdapterState
        get() = balanceAdapter.balanceState

    override val balanceStateUpdatedFlow: Flow<Unit>
        get() = balanceAdapter.balanceStateUpdatedFlow

    override val chainTip: Long?
        get() = provenHeight(synchronizer.latestHeight?.value, synchronizer.fullyScannedHeight.value?.value)

    override val lastBlockUpdatedFlow: Flow<Unit>
        get() = merge(transactionsAdapter.lastBlockUpdatedFlow, synchronizer.fullyScannedHeight.map { })

    override val paymentsFlow: Flow<ZcashPayments>
        get() = ZcashPaymentsReader(synchronizer).flow

    override suspend fun newInvoiceAddress(): String {
        // Storing a new address while the engine is in a sync pass fails that pass.
        check(balanceState == AdapterState.Synced) { "Wait for the wallet to finish syncing" }
        return ZcashNu8.orchardOnly(synchronizer.getCustomUnifiedAddress(account, UnifiedAddressRequest.Orchard))
    }
}

/**
 * The height confirmations are counted from. The chain's height is only what the server says, so a
 * block counts once the wallet itself has scanned it. Null until it has scanned any.
 */
internal fun provenHeight(claimed: Long?, scanned: Long?): Long? =
    if (claimed == null || scanned == null) scanned else minOf(claimed, scanned)
