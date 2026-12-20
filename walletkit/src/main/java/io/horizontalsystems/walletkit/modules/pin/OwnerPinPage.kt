package io.horizontalsystems.walletkit.modules.pin

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation
import io.horizontalsystems.walletkit.modules.nav3.HSPage
import io.horizontalsystems.walletkit.modules.pin.ui.PinSet
import kotlinx.serialization.Serializable

/**
 * The owner's passcode, which a wallet in Merchant Mode cannot be without: it guards sending, and
 * it is the one that cashier mode asks for. Shown until it is set, with no way to skip it.
 */
@Serializable
data object OwnerPinPage : HSPage(screenshotEnabled = false) {

    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val activity = LocalActivity.current
        BackHandler { activity?.moveTaskToBack(true) }
        PinSet(
            title = stringResource(R.string.PinSet_Title),
            description = stringResource(R.string.PinSet_OwnerRequired),
            dismissWithSuccess = { navigation.removeLastOrNull() },
            onBackPress = null,
        )
    }
}
