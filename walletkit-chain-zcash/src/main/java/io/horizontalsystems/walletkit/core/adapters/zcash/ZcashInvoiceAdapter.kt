package io.horizontalsystems.walletkit.core.adapters.zcash

import cash.z.ecc.android.sdk.Synchronizer
import cash.z.ecc.android.sdk.model.Account
import cash.z.ecc.android.sdk.model.UnifiedAddressRequest
import io.horizontalsystems.walletkit.core.AdapterState
import io.horizontalsystems.walletkit.core.IBalanceAdapter
import io.horizontalsystems.walletkit.core.ITransactionsAdapter
import kotlinx.coroutines.flow.Flow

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
        get() = synchronizer.latestHeight?.value

    override val lastBlockUpdatedFlow: Flow<Unit>
        get() = transactionsAdapter.lastBlockUpdatedFlow

    override val paymentsFlow: Flow<ZcashPayments>
        get() = ZcashPaymentsReader(synchronizer).flow

    override suspend fun newInvoiceAddress(): String {
        // Storing a new address while the engine is in a sync pass fails that pass.
        check(balanceState == AdapterState.Synced) { "Wait for the wallet to finish syncing" }
        return ZcashNu8.orchardOnly(synchronizer.getCustomUnifiedAddress(account, UnifiedAddressRequest.Orchard))
    }
}
