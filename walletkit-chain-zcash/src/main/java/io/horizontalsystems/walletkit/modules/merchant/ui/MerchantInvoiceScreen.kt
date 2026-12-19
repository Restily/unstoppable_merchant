package io.horizontalsystems.walletkit.modules.merchant.ui

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.ButtonSize
import io.horizontalsystems.designkit.components.ButtonStyle
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.utils.ModuleField
import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord
import io.horizontalsystems.walletkit.helpers.DateHelper
import io.horizontalsystems.walletkit.helpers.HudHelper
import io.horizontalsystems.walletkit.modules.merchant.InvoiceRefund
import io.horizontalsystems.walletkit.modules.merchant.InvoiceStatus
import io.horizontalsystems.walletkit.modules.merchant.totalFiat
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoice
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoiceUiState
import io.horizontalsystems.walletkit.modules.qrscanner.QRScannerActivity
import io.horizontalsystems.walletkit.modules.receive.ui.QrCodeImage
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.ui.helpers.TextHelper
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
                Amounts(invoice)
                if (uiState.canTip) TipChooser(invoice.record.tipPercent, actions.onSelectTip)
                VSpacer(16.dp)
                uiState.paymentRequest?.let { PaymentRequest(it) } ?: StatusIcon(invoice.status)
                VSpacer(16.dp)
                Status(invoice.status)
                if (!uiState.isWalletSynced) SyncNotice()
                MerchantDecision(
                    invoice = invoice,
                    refunds = uiState.refunds,
                    isRefundForOwner = uiState.isRefundForOwner,
                    onAccept = actions.onAccept,
                    onRefund = refund,
                )
                VSpacer(24.dp)
                Details(invoice.record)
                VSpacer(24.dp)
            }
        }
    }
}

@Composable
private fun Amounts(invoice: MerchantInvoice) {
    val record = invoice.record
    val due = (invoice.status as? InvoiceStatus.Underpaid)?.missingZatoshi ?: record.zatoshi
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = formatFiat(record.totalFiat, record.fiatCode),
            style = ComposeAppTheme.typography.title2R,
            color = ComposeAppTheme.colors.leah,
        )
        Text(
            modifier = Modifier.testTag(TestTags.MERCHANT_ZEC_AMOUNT),
            text = formatZec(due),
            style = ComposeAppTheme.typography.headline1,
            color = ComposeAppTheme.colors.grey,
        )
        if (record.tipZatoshi > 0) {
            Text(
                text = stringResource(R.string.Merchant_TipIncluded, tipText(record)),
                style = ComposeAppTheme.typography.subhead,
                color = ComposeAppTheme.colors.grey,
            )
        }
    }
}

@Composable
private fun PaymentRequest(request: String) {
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
            QrCodeImage(request)
        }
        VSpacer(12.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HSButton(
                modifier = Modifier.testTag(TestTags.MERCHANT_COPY),
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
                icon = painterResource(R.drawable.copy_24),
                title = stringResource(R.string.Button_Copy),
                onClick = {
                    TextHelper.copyText(request)
                    HudHelper.showSuccessMessage(view, R.string.Hud_Text_Copied)
                },
            )
            HSButton(
                modifier = Modifier.testTag(TestTags.MERCHANT_SHARE),
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
                icon = painterResource(R.drawable.share_24),
                title = stringResource(R.string.Button_Share),
                onClick = {
                    val send = Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, request)
                    context.startActivity(Intent.createChooser(send, null))
                },
            )
        }
    }
}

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
private fun Status(status: InvoiceStatus) {
    Column(
        modifier = Modifier.padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            modifier = Modifier.testTag(TestTags.MERCHANT_STATUS),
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
            is InvoiceStatus.Underpaid -> stringResource(R.string.Merchant_Missing, formatZec(status.missingZatoshi))
            InvoiceStatus.Seen -> stringResource(R.string.Merchant_SeenInfo)
            is InvoiceStatus.Confirming -> stringResource(
                R.string.Merchant_ConfirmingInfo,
                status.confirmations,
                status.required,
            )
            is InvoiceStatus.Paid -> stringResource(R.string.Merchant_Confirmations, status.confirmations.toString())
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
private fun Details(record: MerchantInvoiceRecord) {
    Section {
        record.note?.value?.let { DetailRow(stringResource(R.string.Merchant_Item), it) }
        DetailRow(stringResource(R.string.Merchant_Reference), record.reference)
        if (record.tipZatoshi > 0) {
            DetailRow(stringResource(R.string.Merchant_Tip), tipText(record))
        }
        if (record.splitCount > 1) {
            DetailRow(stringResource(R.string.Merchant_SplitBill), "${record.splitIndex}/${record.splitCount}")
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
private fun DetailRow(title: String, value: String) {
    CellSecondary(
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
 * customer: a memo can be written by anyone who saw the invoice's code. A canceled scan still goes
 * on, to paste the address instead.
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
        val scanned = result.data?.getStringExtra(ModuleField.SCAN_ADDRESS)
            ?.takeIf { result.resultCode == Activity.RESULT_OK }
            ?.let(InvoiceRefund::scannedAddress)
        onRefund(scope, scanned)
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
