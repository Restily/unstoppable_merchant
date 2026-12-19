package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.HSMenuItem
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.components.menu.MenuGroupPopup

/** The currency of the price, shown inside the amount input. A tap opens the others. */
@Composable
internal fun CurrencySelector(selected: MerchantCurrency, onSelect: (MerchantCurrency) -> Unit) {
    var isExpanded by remember { mutableStateOf(false) }
    Box {
        Row(
            modifier = Modifier
                .testTag(TestTags.MERCHANT_CURRENCY)
                .clip(RoundedCornerShape(24.dp))
                .background(ComposeAppTheme.colors.blade)
                .clickable(role = Role.Button) { isExpanded = true }
                .height(48.dp)
                .padding(start = 16.dp, end = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${selected.symbol} ${selected.code}",
                style = ComposeAppTheme.typography.headline2,
                color = ComposeAppTheme.colors.leah,
            )
            Icon(
                modifier = Modifier.size(20.dp),
                painter = painterResource(R.drawable.arrow_s_down_24),
                contentDescription = null,
                tint = ComposeAppTheme.colors.leah,
            )
        }
        MenuGroupPopup(
            expanded = isExpanded,
            onDismissRequest = { isExpanded = false },
            items = MerchantCurrency.entries.map { currency ->
                HSMenuItem(
                    title = "${currency.symbol} ${currency.code}",
                    modifier = Modifier.testTag(TestTags.merchantCurrency(currency.code)),
                    selected = currency == selected,
                    onClick = {
                        isExpanded = false
                        onSelect(currency)
                    },
                )
            },
        )
    }
}
