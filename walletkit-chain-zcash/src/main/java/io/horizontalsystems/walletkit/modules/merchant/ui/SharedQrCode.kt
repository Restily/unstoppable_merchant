package io.horizontalsystems.walletkit.modules.merchant.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import io.horizontalsystems.walletkit.modules.receive.ui.QrCodeImage
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.ui.helpers.TextHelper

/**
 * A QR code of [text] to scan, with buttons to copy and share it. One that [isSecret] is also
 * written out under the code, and is copied as a secret: marked sensitive, and cleared after a while.
 */
@Composable
internal fun SharedQrCode(text: String, copyTag: String, shareTag: String, isSecret: Boolean) {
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
            QrCodeImage(text)
        }
        VSpacer(12.dp)
        if (isSecret) {
            Text(
                text = text,
                style = ComposeAppTheme.typography.caption,
                color = ComposeAppTheme.colors.grey,
            )
            VSpacer(12.dp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HSButton(
                modifier = Modifier.testTag(copyTag),
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
                icon = painterResource(R.drawable.copy_24),
                title = stringResource(R.string.Button_Copy),
                onClick = {
                    if (isSecret) TextHelper.copySecret(text) else TextHelper.copyText(text)
                    HudHelper.showSuccessMessage(view, R.string.Hud_Text_Copied)
                },
            )
            HSButton(
                modifier = Modifier.testTag(shareTag),
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
                icon = painterResource(R.drawable.share_24),
                title = stringResource(R.string.Button_Share),
                onClick = { share(context, text) },
            )
        }
    }
}

private fun share(context: Context, text: String) {
    // The share sheet is another app: without this the wallet locks itself behind it.
    App.pinComponent.keepUnlocked()
    val send = Intent(Intent.ACTION_SEND)
        .setType("text/plain")
        .putExtra(Intent.EXTRA_TEXT, text)
    context.startActivity(Intent.createChooser(send, null))
}
