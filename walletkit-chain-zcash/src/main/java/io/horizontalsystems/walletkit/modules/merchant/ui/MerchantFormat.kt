package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord
import io.horizontalsystems.walletkit.helpers.DateHelper
import io.horizontalsystems.walletkit.modules.merchant.InvoiceAmount
import io.horizontalsystems.walletkit.modules.merchant.InvoiceRefund
import io.horizontalsystems.walletkit.modules.merchant.InvoiceStatus
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoice
import io.horizontalsystems.walletkit.modules.merchant.isPaidLate
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency
import io.horizontalsystems.walletkit.uiv3.components.cell.HSString
import io.horizontalsystems.walletkit.uiv3.components.cell.hs
import java.math.BigDecimal
import java.util.Date
import java.util.Locale

internal fun formatZec(zatoshi: Long): String = InvoiceAmount.format(zatoshi)

internal fun formatFiat(amount: BigDecimal, currencyCode: String): String =
    App.numberFormatter.formatFiatFull(amount, MerchantCurrency.of(currencyCode)?.symbol ?: "$currencyCode ")

/** What [zatoshi] are worth at the rate the sale was made at. */
internal fun formatFiat(zatoshi: Long, record: MerchantInvoiceRecord): String =
    formatFiat(InvoiceAmount.zec(zatoshi) * record.rate, record.fiatCode)

internal fun formatFiatAndZec(zatoshi: Long, record: MerchantInvoiceRecord): String =
    "${formatFiat(zatoshi, record)} (${formatZec(zatoshi)})"

/** Past the first ones the exact number says nothing more, and it would grow for ever. */
internal fun formatConfirmations(count: Long): String =
    if (count > MAX_SHOWN_CONFIRMATIONS) "$MAX_SHOWN_CONFIRMATIONS+" else count.toString()

private const val MAX_SHOWN_CONFIRMATIONS = 10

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

/**
 * The status in a list, where a sale that still owes the customer money stands out from a paid one,
 * and one that gave money back says how much.
 */
@Composable
internal fun MerchantInvoice.listStatus(): HSString {
    val owed = InvoiceRefund.owed(this, InvoiceRefund.Scope.Overpayment)
    if (owed != null) {
        return stringResource(R.string.Merchant_Overpaid, formatFiat(owed, record)).hs(color = ComposeAppTheme.colors.jacob)
    }
    val title = if (status is InvoiceStatus.Paid && record.isPaidLate) {
        stringResource(R.string.Merchant_PaidLate)
    } else {
        status.title()
    }
    val returned = formatFiat(record.refundedZatoshi, record)
    val text = when (InvoiceRefund.returned(this)) {
        InvoiceRefund.Scope.Overpayment -> "$title · ${stringResource(R.string.Merchant_DifferenceReturned, returned)}"
        InvoiceRefund.Scope.Everything -> stringResource(R.string.Merchant_PaymentReturned, returned)
        null -> title
    }
    return text.hs(color = status.color())
}

/** [title], marked on testnet so that nobody takes its coins for money. */
internal fun merchantTitle(title: String): String =
    if (App.appConfigProvider.zcashTestnet) "$title (TestNet)" else title
