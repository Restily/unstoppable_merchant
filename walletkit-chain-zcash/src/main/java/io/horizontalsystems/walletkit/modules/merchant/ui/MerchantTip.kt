package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.ButtonSize
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.components.HSInput
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord
import io.horizontalsystems.walletkit.modules.merchant.InvoiceTip
import io.horizontalsystems.walletkit.modules.merchant.tipFiat
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.uiv3.TestTags

/**
 * The customer's choice of a tip, before they pay: one of the usual ones with a tap, or their own
 * whole percent. The amount and the code follow it.
 */
@Composable
internal fun TipChooser(record: MerchantInvoiceRecord, onSelect: (Int) -> Unit) {
    val selected = record.tipPercent
    var isCustom by rememberSaveable { mutableStateOf(selected !in InvoiceTip.PERCENTS) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        VSpacer(12.dp)
        Text(
            // One line either way, so that the buttons do not move under the customer's finger.
            text = if (record.tipZatoshi > 0) {
                stringResource(R.string.Merchant_TipIncluded, tipText(record))
            } else {
                stringResource(R.string.Merchant_AddTip)
            },
            style = ComposeAppTheme.typography.subhead,
            color = ComposeAppTheme.colors.grey,
        )
        VSpacer(8.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            InvoiceTip.PERCENTS.forEach { percent ->
                HSButton(
                    modifier = Modifier.testTag(TestTags.merchantTip(percent)),
                    variant = if (!isCustom && percent == selected) ButtonVariant.Primary else ButtonVariant.Secondary,
                    size = ButtonSize.Small,
                    title = if (percent == 0) stringResource(R.string.Merchant_NoTip) else "$percent%",
                    onClick = {
                        isCustom = false
                        onSelect(percent)
                    },
                )
            }
            HSButton(
                modifier = Modifier.testTag(TestTags.MERCHANT_TIP_CUSTOM),
                variant = if (isCustom) ButtonVariant.Primary else ButtonVariant.Secondary,
                size = ButtonSize.Small,
                title = stringResource(R.string.Merchant_CustomTip),
                onClick = {
                    // The field opens empty, so the tip chosen before must not stay in the price.
                    if (!isCustom) onSelect(0)
                    isCustom = true
                },
            )
        }
        if (isCustom) CustomTip(selected, onSelect)
    }
}

@Composable
private fun CustomTip(selected: Int, onSelect: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf(if (selected in InvoiceTip.PERCENTS) "" else selected.toString()) }
    val focusRequester = rememberFocusOnOpen()
    VSpacer(8.dp)
    HSInput(
        modifier = Modifier.widthIn(max = 160.dp),
        value = text,
        onValueChange = { typed ->
            val percent = if (typed.isEmpty()) 0 else InvoiceTip.parsePercent(typed)
            if (percent != null) {
                text = typed
                onSelect(percent)
            }
        },
        hint = stringResource(R.string.Merchant_CustomTipHint, InvoiceTip.MAX_PERCENT),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textFieldModifier = Modifier
            .focusRequester(focusRequester)
            .testTag(TestTags.MERCHANT_TIP_PERCENT),
    )
}

internal fun tipText(record: MerchantInvoiceRecord): String =
    "${record.tipPercent}% · ${formatFiat(record.tipFiat, record.fiatCode)}"
