package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.modules.merchant.MerchantViewingKeyUiState
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.components.AlertCard
import io.horizontalsystems.walletkit.uiv3.components.AlertFormat
import io.horizontalsystems.walletkit.uiv3.components.AlertType
import io.horizontalsystems.walletkit.uiv3.components.HSScaffold

/** The viewing key the merchant hands to their accountant, behind a warning. */
@Composable
internal fun MerchantViewingKeyScreen(
    uiState: MerchantViewingKeyUiState,
    onReveal: () -> Unit,
    onBack: () -> Unit,
) {
    HSScaffold(
        title = merchantTitle(stringResource(R.string.Merchant_ViewingKey)),
        onBack = onBack,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            VSpacer(12.dp)
            Text(
                text = stringResource(R.string.Merchant_ViewingKeyInfo),
                style = ComposeAppTheme.typography.subhead,
                color = ComposeAppTheme.colors.leah,
            )
            VSpacer(12.dp)
            AlertCard(
                modifier = Modifier.fillMaxWidth(),
                format = AlertFormat.Inline,
                type = AlertType.Caution,
                text = stringResource(R.string.Merchant_ViewingKeyWarning),
            )
            VSpacer(24.dp)
            val key = uiState.key
            if (key != null) {
                if (uiState.isRevealed) {
                    SharedQrCode(
                        text = key,
                        copyTag = TestTags.MERCHANT_VIEWING_KEY_COPY,
                        shareTag = TestTags.MERCHANT_VIEWING_KEY_SHARE,
                        isSecret = true,
                    )
                } else {
                    ShowButton(onReveal)
                }
            }
            VSpacer(24.dp)
        }
    }
}

@Composable
private fun ShowButton(onReveal: () -> Unit) {
    HSButton(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TestTags.MERCHANT_VIEWING_KEY_SHOW),
        variant = ButtonVariant.Secondary,
        title = stringResource(R.string.Merchant_ShowKey),
        onClick = onReveal,
    )
}
