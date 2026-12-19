package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.ButtonSize
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord
import io.horizontalsystems.walletkit.modules.merchant.InvoiceTip
import io.horizontalsystems.walletkit.modules.merchant.tipFiat
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.uiv3.TestTags

/** The customer's choice of a tip, before they pay. The amount and the code follow it. */
@Composable
internal fun TipChooser(selected: Int, onSelect: (Int) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        VSpacer(12.dp)
        Text(
            text = stringResource(R.string.Merchant_AddTip),
            style = ComposeAppTheme.typography.subhead,
            color = ComposeAppTheme.colors.grey,
        )
        VSpacer(8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InvoiceTip.PERCENTS.forEach { percent ->
                HSButton(
                    modifier = Modifier.testTag(TestTags.merchantTip(percent)),
                    variant = if (percent == selected) ButtonVariant.Primary else ButtonVariant.Secondary,
                    size = ButtonSize.Small,
                    title = if (percent == 0) stringResource(R.string.Merchant_NoTip) else "$percent%",
                    onClick = { onSelect(percent) },
                )
            }
        }
    }
}

internal fun tipText(record: MerchantInvoiceRecord): String =
    "${record.tipPercent}% · ${formatFiat(record.tipFiat, record.fiatCode)}"
