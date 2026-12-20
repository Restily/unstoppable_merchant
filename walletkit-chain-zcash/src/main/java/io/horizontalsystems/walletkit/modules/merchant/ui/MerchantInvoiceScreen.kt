package io.horizontalsystems.walletkit.modules.merchant.ui

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.ButtonStyle
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.utils.ModuleField
import io.horizontalsystems.walletkit.helpers.DateHelper
import io.horizontalsystems.walletkit.modules.merchant.InvoiceRefund
import io.horizontalsystems.walletkit.modules.merchant.InvoiceStatus
import io.horizontalsystems.walletkit.modules.merchant.totalFiat
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoice
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoiceUiState
import io.horizontalsystems.walletkit.modules.qrscanner.QRScannerActivity
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.components.AlertCard
import io.horizontalsystems.walletkit.uiv3.components.AlertFormat
import io.horizontalsystems.walletkit.uiv3.components.AlertType
import io.horizontalsystems.walletkit.uiv3.components.HSScaffold
import io.horizontalsystems.walletkit.uiv3.components.Section
import io.horizontalsystems.walletkit.uiv3.components.bottombars.ButtonsGroupVertical
import io.horizontalsystems.walletkit.uiv3.components.cell.CellMiddleInfo
import io.horizontalsystems.walletkit.uiv3.components.cell.CellRightInfo
import io.horizontalsystems.walletkit.uiv3.components.cell.CellSecondary
import io.horizontalsystems.walletkit.uiv3.components.cell.hs
import java.util.Date

@Composable
internal fun MerchantInvoiceScreen(uiState: MerchantInvoiceUiState, actions: MerchantInvoiceActions) {
    KeepScreenOn()

    val invoice = uiState.invoice
    val refund = rememberRefund(actions.onRefund)
    HSScaffold(
        title = merchantTitle(stringResource(R.string.Merchant_Invoice)),
        onBack = actions.onBack,
        bottomBar = { invoice?.let { BottomButtons(it.status, actions.onCancel, actions.onBack) } },
    ) {
        if (invoice != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                VSpacer(12.dp)
                Amounts(invoice, isTipShown = !uiState.canTip)
                if (uiState.canTip) TipChooser(invoice.record, actions.onSelectTip)
                VSpacer(16.dp)
                uiState.paymentRequest?.let {
                    SharedQrCode(it, TestTags.MERCHANT_COPY, TestTags.MERCHANT_SHARE, isSecret = false)
                } ?: StatusIcon(invoice.status)
                VSpacer(16.dp)
                Status(invoice)
                if (!uiState.isWalletSynced) SyncNotice()
                MerchantDecision(
                    invoice = invoice,
                    refunds = uiState.refunds,
                    onAccept = actions.onAccept,
                    onRefund = refund,
                )
                VSpacer(24.dp)
                Details(invoice)
                VSpacer(24.dp)
            }
        }
    }
}

@Composable
private fun Amounts(invoice: MerchantInvoice, isTipShown: Boolean) {
    val record = invoice.record
    // While the code asks for the rest, both amounts are the rest: the customer reads them.
    val rest = invoice.status.restToPay()
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = rest?.let { formatFiat(it, record) } ?: formatFiat(record.totalFiat, record.fiatCode),
            style = ComposeAppTheme.typography.title2R,
            color = ComposeAppTheme.colors.leah,
        )
        Text(
            modifier = Modifier.testTag(TestTags.MERCHANT_ZEC_AMOUNT),
            text = formatZec(rest ?: record.zatoshi),
            style = ComposeAppTheme.typography.headline1,
            color = ComposeAppTheme.colors.grey,
        )
        if (isTipShown && record.tipZatoshi > 0) {
            Text(
                text = stringResource(R.string.Merchant_TipIncluded, tipText(record)),
                style = ComposeAppTheme.typography.subhead,
                color = ComposeAppTheme.colors.grey,
            )
        }
    }
}

private fun InvoiceStatus.restToPay(): Long? =
    (this as? InvoiceStatus.Underpaid)?.takeIf { it.canPayRest }?.missingZatoshi

@Composable
private fun StatusIcon(status: InvoiceStatus) {
    val icon = when (status) {
        is InvoiceStatus.Paid -> R.drawable.done_e_filled_24
        InvoiceStatus.Seen,
        is InvoiceStatus.Confirming -> R.drawable.radar_24
        InvoiceStatus.Refunded -> R.drawable.back_e_filled_24
        InvoiceStatus.Canceled -> R.drawable.close_e_filled_24
        else -> R.drawable.clock_filled_24
    }
    Icon(
        modifier = Modifier
            .padding(vertical = 32.dp)
            .size(120.dp),
        painter = painterResource(icon),
        contentDescription = null,
        tint = status.color(),
    )
}

@Composable
private fun Status(invoice: MerchantInvoice) {
    val status = invoice.status
    Column(
        modifier = Modifier.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            // Read out when it changes: a cashier who cannot see the screen hears that the sale is paid.
            modifier = Modifier
                .testTag(TestTags.MERCHANT_STATUS)
                .semantics { liveRegion = LiveRegionMode.Polite },
            text = status.title(),
            style = ComposeAppTheme.typography.headline1,
            color = status.color(),
        )
        val details = when (status) {
            is InvoiceStatus.Waiting -> if (status.secondsLeft > 0) {
                stringResource(R.string.Merchant_TimeLeft, formatCountdown(status.secondsLeft))
            } else {
                stringResource(R.string.Merchant_GraceInfo)
            }
            is InvoiceStatus.Underpaid -> stringResource(R.string.Merchant_Missing, formatFiatAndZec(status.missingZatoshi, invoice.record))
            InvoiceStatus.Seen -> stringResource(R.string.Merchant_SeenInfo)
            is InvoiceStatus.Confirming -> stringResource(
                R.string.Merchant_ConfirmingInfo,
                status.confirmations,
                status.required,
            )
            is InvoiceStatus.Paid -> stringResource(R.string.Merchant_Confirmations, formatConfirmations(status.confirmations))
            InvoiceStatus.Expired -> stringResource(R.string.Merchant_ExpiredInfo)
            InvoiceStatus.Refunded,
            InvoiceStatus.Canceled -> null
        }
        details?.let {
            VSpacer(4.dp)
            Text(
                text = it,
                style = ComposeAppTheme.typography.subhead,
                color = ComposeAppTheme.colors.grey,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SyncNotice() {
    VSpacer(16.dp)
    AlertCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        format = AlertFormat.Inline,
        type = AlertType.Caution,
        text = stringResource(R.string.Merchant_InvoiceSyncing),
    )
}

@Composable
private fun Details(invoice: MerchantInvoice) {
    val record = invoice.record
    Section {
        record.note?.value?.let { DetailRow(stringResource(R.string.Merchant_Order), it) }
        DetailRow(stringResource(R.string.Merchant_Reference), record.reference)
        DetailRow(
            // An invoice of a split bill knows only its own part of the order.
            title = if (record.splitCount > 1) {
                stringResource(R.string.Merchant_SplitPart, record.splitIndex.toString(), record.splitCount.toString())
            } else {
                stringResource(R.string.Merchant_OrderAmount)
            },
            value = formatFiat(record.fiatAmount, record.fiatCode),
            modifier = Modifier.testTag(TestTags.MERCHANT_ORDER_AMOUNT),
        )
        if (record.tipZatoshi > 0) {
            DetailRow(stringResource(R.string.Merchant_Tip), tipText(record))
            // The amount at the top is then only the rest.
            if (invoice.status.restToPay() != null) {
                DetailRow(stringResource(R.string.Merchant_Total), formatFiat(record.totalFiat, record.fiatCode))
            }
        }
        if (record.receivedZatoshi > 0 && record.receivedZatoshi != record.zatoshi) {
            DetailRow(stringResource(R.string.Merchant_Received), formatZec(record.receivedZatoshi))
        }
        if (record.refundedZatoshi > 0) {
            DetailRow(stringResource(R.string.Merchant_Returned), formatZec(record.refundedZatoshi))
            DetailRow(stringResource(R.string.Merchant_RefundFee), formatZec(record.refundFeeZatoshi))
        }
        DetailRow(
            title = stringResource(
                if (record.rateIsManual) R.string.Merchant_LockedManualRate else R.string.Merchant_LockedRate
            ),
            value = formatFiat(record.rate, record.fiatCode),
        )
        DetailRow(
            title = stringResource(R.string.Merchant_Created),
            value = DateHelper.getDayAndTime(Date(record.createdAt * 1000)),
        )
    }
}

@Composable
private fun DetailRow(title: String, value: String, modifier: Modifier = Modifier) {
    CellSecondary(
        modifier = modifier,
        middle = { CellMiddleInfo(eyebrow = title.hs) },
        right = { CellRightInfo(titleSubheadSb = value.hs) },
    )
}

@Composable
private fun BottomButtons(status: InvoiceStatus, onCancel: () -> Unit, onNewSale: () -> Unit) {
    ButtonsGroupVertical {
        if (status is InvoiceStatus.Waiting) {
            HSButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestTags.MERCHANT_CANCEL),
                variant = ButtonVariant.Secondary,
                style = ButtonStyle.Transparent,
                title = stringResource(R.string.Merchant_CancelInvoice),
                onClick = onCancel,
            )
        } else {
            HSButton(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestTags.MERCHANT_DONE),
                title = stringResource(R.string.Button_Done),
                onClick = onNewSale,
            )
        }
    }
}

/**
 * Starts a refund with the camera on the customer's receive code. The address comes only from the
 * customer: a memo can be written by anyone who saw the invoice's code. It can be pasted on the
 * camera's screen too, so leaving that screen gives the refund up and stays on the invoice.
 */
@Composable
private fun rememberRefund(
    onRefund: (InvoiceRefund.Scope, String?) -> Unit,
): (InvoiceRefund.Scope) -> Unit {
    val context = LocalContext.current
    var scanning by rememberSaveable { mutableStateOf<InvoiceRefund.Scope?>(null) }
    val scanner = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val scope = scanning ?: return@rememberLauncherForActivityResult
        scanning = null
        if (result.resultCode == Activity.RESULT_OK) {
            val scanned = result.data?.getStringExtra(ModuleField.SCAN_ADDRESS)
            onRefund(scope, scanned?.let(InvoiceRefund::scannedAddress))
        }
    }
    return { scope ->
        scanning = scope
        scanner.launch(QRScannerActivity.getScanQrIntent(context, showPasteButton = true))
    }
}

// The customer is looking at the code, and the merchant waits for the payment to show up.
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
