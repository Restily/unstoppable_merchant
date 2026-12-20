package io.horizontalsystems.walletkit.modules.nav3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.modules.pin.OwnerPinPage
import kotlinx.coroutines.delay

/**
 * While Merchant Mode is on, asks for the owner's passcode as soon as there is a wallet without
 * one: after a wallet is made or imported, and after the passcode was turned off.
 */
@Composable
internal fun RequireOwnerPin(navigation: HSNavigation) {
    val accounts by App.accountManager.accountsFlow.collectAsState(App.accountManager.accounts)
    val isMerchantMode by App.merchantModeManager.isOnFlow.collectAsState()
    val top = navigation.lastOrNull()
    LaunchedEffect(isMerchantMode, accounts.isEmpty(), top) {
        if (!isMerchantMode) return@LaunchedEffect
        if (accounts.isEmpty() || navigation.backStack.any { it is OwnerPinPage }) return@LaunchedEffect
        // A passcode just set is saved a moment after its page closes.
        delay(RECHECK_MILLIS)
        if (!App.pinComponent.isPinSet) navigation.slideFromRight(OwnerPinPage)
    }
}

private const val RECHECK_MILLIS = 500L
