package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.entities.Account

/**
 * Whether Merchant Mode is offered for an account. A wallet with its own keys always has it. A
 * watch wallet made from the viewing key has it only in waiter mode: given to an accountant, the
 * same key shows the transactions, and invoices made there would hold no sales of the shop.
 */
object MerchantWaiterMode {
    fun isOn(account: Account): Boolean = account.id in App.localStorage.merchantWaiterAccountIds

    fun set(account: Account, on: Boolean) {
        val ids = App.localStorage.merchantWaiterAccountIds
        App.localStorage.merchantWaiterAccountIds = if (on) ids + account.id else ids - account.id
    }

    fun isMerchantModeOffered(account: Account): Boolean = !account.isWatchAccount || isOn(account)
}
