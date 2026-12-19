package io.horizontalsystems.walletkit.modules.merchant.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.ButtonSize
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.helpers.HudHelper
import io.horizontalsystems.walletkit.modules.merchant.MerchantViewingKeyUiState
import io.horizontalsystems.walletkit.modules.receive.ui.QrCodeImage
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.ui.helpers.TextHelper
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
                if (uiState.isRevealed) Key(key) else ShowButton(onReveal)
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

@Composable
private fun Key(key: String) {
    val context = LocalContext.current
    val view = LocalView.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(ComposeAppTheme.colors.white)
                .size(296.dp)
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            QrCodeImage(key)
        }
        VSpacer(12.dp)
        Text(
            text = key,
            style = ComposeAppTheme.typography.caption,
            color = ComposeAppTheme.colors.grey,
        )
        VSpacer(12.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HSButton(
                modifier = Modifier.testTag(TestTags.MERCHANT_VIEWING_KEY_COPY),
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
                icon = painterResource(R.drawable.copy_24),
                title = stringResource(R.string.Button_Copy),
                onClick = {
                    TextHelper.copySecret(key)
                    HudHelper.showSuccessMessage(view, R.string.Hud_Text_Copied)
                },
            )
            HSButton(
                modifier = Modifier.testTag(TestTags.MERCHANT_VIEWING_KEY_SHARE),
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
                icon = painterResource(R.drawable.share_24),
                title = stringResource(R.string.Button_Share),
                onClick = {
                    // The share sheet is another app: without this the wallet locks itself behind it.
                    App.pinComponent.keepUnlocked()
                    val send = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, key)
                    context.startActivity(Intent.createChooser(send, null))
                },
            )
        }
    }
}
