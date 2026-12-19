package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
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
