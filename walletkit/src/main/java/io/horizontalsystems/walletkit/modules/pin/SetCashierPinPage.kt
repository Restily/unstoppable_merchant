package io.horizontalsystems.walletkit.modules.pin

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation
import io.horizontalsystems.walletkit.modules.nav3.HSPage
import io.horizontalsystems.walletkit.modules.nav3.LocalResultEventBus
import io.horizontalsystems.walletkit.modules.pin.ui.PinSet
import kotlinx.serialization.Serializable

/** Sets the cashier's passcode, which turns on cashier mode. Opened by the owner, after their passcode. */
@Serializable
data object SetCashierPinPage : HSPage(screenshotEnabled = false, requireAuthorization = true) {

    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val resultEventBus = LocalResultEventBus.current
        PinSet(
            title = stringResource(R.string.CashierPin_Title),
            description = stringResource(R.string.CashierPin_Description),
            dismissWithSuccess = {
                resultEventBus.sendResult(Result(true))
                navigation.removeLastOrNull()
            },
            onBackPress = { navigation.removeLastOrNull() },
            forCashier = true,
        )
    }

    data class Result(val success: Boolean)
}
