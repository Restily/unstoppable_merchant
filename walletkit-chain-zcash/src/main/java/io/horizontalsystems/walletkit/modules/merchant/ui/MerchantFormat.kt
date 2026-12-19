package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.helpers.DateHelper
import io.horizontalsystems.walletkit.modules.merchant.InvoiceAmount
import io.horizontalsystems.walletkit.modules.merchant.InvoiceStatus
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency
import java.math.BigDecimal
import java.util.Date
import java.util.Locale

/** The exact amount: a payer who types it in has to send this and not a rounded one. */
internal fun formatZec(zatoshi: Long): String =
    "${InvoiceAmount.zec(zatoshi).stripTrailingZeros().toPlainString()} ZEC"

internal fun formatFiat(amount: BigDecimal, currencyCode: String): String =
    App.numberFormatter.formatFiatFull(amount, MerchantCurrency.of(currencyCode)?.symbol ?: "$currencyCode ")

internal fun formatCountdown(seconds: Long): String =
    String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)

internal fun formatTime(seconds: Long): String = DateHelper.getOnlyTime(Date(seconds * 1000))

@Composable
internal fun InvoiceStatus.title(): String = stringResource(
    when (this) {
        is InvoiceStatus.Waiting -> R.string.Merchant_Status_Waiting
        is InvoiceStatus.Underpaid -> R.string.Merchant_Status_Underpaid
        InvoiceStatus.Seen -> R.string.Merchant_Status_Seen
        is InvoiceStatus.Confirming -> R.string.Merchant_Status_Confirming
        is InvoiceStatus.Paid -> R.string.Merchant_Status_Paid
        InvoiceStatus.Refunded -> R.string.Merchant_Status_Refunded
        InvoiceStatus.Expired -> R.string.Merchant_Status_Expired
        InvoiceStatus.Canceled -> R.string.Merchant_Status_Canceled
    }
)

@Composable
internal fun InvoiceStatus.color(): Color = when (this) {
    is InvoiceStatus.Waiting -> ComposeAppTheme.colors.leah
    is InvoiceStatus.Underpaid,
    is InvoiceStatus.Confirming,
    InvoiceStatus.Seen -> ComposeAppTheme.colors.jacob

    is InvoiceStatus.Paid -> ComposeAppTheme.colors.remus
    InvoiceStatus.Refunded,
    InvoiceStatus.Expired,
    InvoiceStatus.Canceled -> ComposeAppTheme.colors.grey
}

/** [title], marked on testnet so that nobody takes its coins for money. */
internal fun merchantTitle(title: String): String =
    if (App.appConfigProvider.zcashTestnet) "$title (TestNet)" else title
