package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.entities.Account
import io.horizontalsystems.walletkit.modules.merchant.MerchantWaiterMode
import io.horizontalsystems.walletkit.ui.compose.components.CellUniversalLawrenceSection
import io.horizontalsystems.walletkit.ui.compose.components.HsSwitch
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.components.BoxBordered
import io.horizontalsystems.walletkit.uiv3.components.cell.CellMiddleInfo
import io.horizontalsystems.walletkit.uiv3.components.cell.CellPrimary
import io.horizontalsystems.walletkit.uiv3.components.cell.CellRightNavigation
import io.horizontalsystems.walletkit.uiv3.components.cell.hs

/** The way into Merchant Mode, on the Zcash page of the wallet. */
@Composable
internal fun MerchantModeCell(onClick: () -> Unit) {
    BoxBordered(bottom = true) {
        CellPrimary(
            modifier = Modifier.testTag(TestTags.MERCHANT_OPEN),
            left = {
                Icon(
                    modifier = Modifier.size(24.dp),
                    painter = painterResource(R.drawable.shopbag_24),
                    contentDescription = null,
                    tint = ComposeAppTheme.colors.leah,
                )
            },
            middle = {
                CellMiddleInfo(
                    title = stringResource(R.string.Merchant_Title).hs,
                    subtitle = stringResource(R.string.Merchant_Subtitle).hs,
                )
            },
            right = { CellRightNavigation() },
            backgroundColor = ComposeAppTheme.colors.lawrence,
            onClick = onClick,
        )
    }
}

/**
 * Waiter mode of a watch wallet, on that wallet's own page. Off, the wallet only shows its
 * transactions, as an accountant needs; on, this phone takes payments to it in Merchant Mode.
 */
@Composable
internal fun MerchantWaiterModeCell(account: Account) {
    var isOn by remember(account.id) { mutableStateOf(MerchantWaiterMode.isOn(account)) }
    VSpacer(32.dp)
    CellUniversalLawrenceSection {
        CellPrimary(
            middle = {
                CellMiddleInfo(
                    title = stringResource(R.string.Merchant_WaiterMode).hs,
                    subtitle = stringResource(R.string.Merchant_WaiterModeInfo).hs,
                )
            },
            right = {
                HsSwitch(
                    modifier = Modifier.testTag(TestTags.MERCHANT_WAITER_MODE),
                    checked = isOn,
                    onCheckedChange = {
                        isOn = it
                        MerchantWaiterMode.set(account, it)
                    },
                )
            },
            backgroundColor = ComposeAppTheme.colors.lawrence,
        )
    }
}
