package io.horizontalsystems.walletkit.modules.merchant

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation

/**
 * [action] as it may run now: straight away, or, while a cashier has the phone, after the owner's
 * passcode. Anything that sends money, gives up a sale or leaves Merchant Mode goes through it.
 */
@Composable
internal fun HSNavigation.ownerAction(action: () -> Unit): () -> Unit {
    val authorized = authorizedAction(action)
    val isCashierMode by App.pinComponent.isCashierModeOnFlow.collectAsState()
    return if (isCashierMode) authorized else action
}
