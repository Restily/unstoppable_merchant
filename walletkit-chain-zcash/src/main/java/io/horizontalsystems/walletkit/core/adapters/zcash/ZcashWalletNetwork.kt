package io.horizontalsystems.walletkit.core.adapters.zcash

import cash.z.ecc.android.sdk.model.ZcashNetwork
import io.horizontalsystems.walletkit.core.App

/**
 * The network the whole Zcash wallet runs on. It is fixed per build and never switched at
 * runtime: keys, addresses and the sync database all belong to one network.
 */
internal val walletZcashNetwork: ZcashNetwork
    get() = zcashNetwork(App.appConfigProvider.zcashTestnet)

internal fun zcashNetwork(testnet: Boolean): ZcashNetwork =
    if (testnet) ZcashNetwork.Testnet else ZcashNetwork.Mainnet
