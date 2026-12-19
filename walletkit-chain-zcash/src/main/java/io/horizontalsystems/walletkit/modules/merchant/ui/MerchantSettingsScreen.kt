package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.components.HSInput
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.modules.merchant.MerchantSettingsUiState
import io.horizontalsystems.walletkit.modules.merchant.SafePayment
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.components.HSScaffold
import io.horizontalsystems.walletkit.uiv3.components.bottombars.ButtonsGroupVertical

/** The owner's settings: the currency a sale starts in, and from which price it waits for more blocks. */
@Composable
internal fun MerchantSettingsScreen(
    uiState: MerchantSettingsUiState,
    onSelectCurrency: (MerchantCurrency) -> Unit,
    onEnter: (MerchantCurrency, String) -> Unit,
    cashier: CashierSettings,
    onOpenViewingKey: () -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
) {
    val close by rememberUpdatedState(onBack)
    LaunchedEffect(uiState.saved) {
        if (uiState.saved) close()
    }
    HSScaffold(
        title = merchantTitle(stringResource(R.string.Merchant_Settings)),
        onBack = onBack,
        bottomBar = {
            ButtonsGroupVertical {
                HSButton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.MERCHANT_SETTINGS_SAVE),
                    title = stringResource(R.string.Button_Save),
                    enabled = uiState.canSave,
                    onClick = onSave,
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            VSpacer(12.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier.weight(1f),
                    text = stringResource(R.string.Merchant_DefaultCurrency),
                    style = ComposeAppTheme.typography.body,
                    color = ComposeAppTheme.colors.leah,
                )
                CurrencySelector(uiState.currency, onSelectCurrency)
            }
            Thresholds(uiState.thresholds, onEnter)
            VSpacer(24.dp)
            OwnerActions(cashier, onOpenViewingKey)
            VSpacer(24.dp)
        }
    }
}

@Composable
private fun Thresholds(
    thresholds: List<Pair<MerchantCurrency, String>>,
    onEnter: (MerchantCurrency, String) -> Unit,
) {
    Column {
        VSpacer(24.dp)
        Text(
            text = stringResource(R.string.Merchant_Protection),
            style = ComposeAppTheme.typography.headline2,
            color = ComposeAppTheme.colors.leah,
        )
        VSpacer(8.dp)
        Text(
            text = stringResource(R.string.Merchant_ProtectionInfo, SafePayment.SAFE_CONFIRMATIONS),
            style = ComposeAppTheme.typography.subhead,
            color = ComposeAppTheme.colors.leah,
        )
        thresholds.forEach { (currency, text) ->
            VSpacer(16.dp)
            HSInput(
                value = text,
                onValueChange = { onEnter(currency, it) },
                hint = stringResource(R.string.Merchant_ProtectionHint, currency.code),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textFieldModifier = Modifier.testTag(TestTags.merchantProtectionThreshold(currency.code)),
            )
        }
    }
}

/** Cashier mode, turned on and off from the owner's settings. */
internal class CashierSettings(val isOn: Boolean, val onToggle: () -> Unit)

@Composable
private fun OwnerActions(cashier: CashierSettings, onOpenViewingKey: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HSButton(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.MERCHANT_CASHIER_MODE),
            variant = ButtonVariant.Secondary,
            title = stringResource(if (cashier.isOn) R.string.CashierMode_TurnOff else R.string.CashierMode_TurnOn),
            onClick = cashier.onToggle,
        )
        HSButton(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.MERCHANT_VIEWING_KEY),
            variant = ButtonVariant.Secondary,
            title = stringResource(R.string.Merchant_ViewingKey),
            onClick = onOpenViewingKey,
        )
    }
}
