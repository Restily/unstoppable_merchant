package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.ButtonSize
import io.horizontalsystems.designkit.components.ButtonStyle
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.modules.merchant.InvoiceRefund
import io.horizontalsystems.walletkit.modules.merchant.InvoiceStatus
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoice
import io.horizontalsystems.walletkit.modules.merchant.SafePayment
import io.horizontalsystems.walletkit.modules.merchant.isPaidLate
import io.horizontalsystems.walletkit.uiv3.TestTags

/**
 * What the merchant can do about the money that came. When it was not what the invoice asked for,
 * too much, too little or too late, it also says what is wrong. A sale paid as it should be can
 * only be returned whole, for a customer who brings the purchase back.
 */
@Composable
internal fun MerchantDecision(
    invoice: MerchantInvoice,
    refunds: Set<InvoiceRefund.Scope>,
    onAccept: () -> Unit,
    onRefund: (InvoiceRefund.Scope) -> Unit,
) {
    val status = invoice.status
    val isUnderpaid = status is InvoiceStatus.Underpaid
    val isLate = invoice.record.isPaidLate && status !is InvoiceStatus.Refunded
    val canReturnDifference = InvoiceRefund.Scope.Overpayment in refunds
    val canReturnAll = InvoiceRefund.Scope.Everything in refunds && status !is InvoiceStatus.Confirming
    // Until then the payment could still be undone, and the refund would be the merchant's own money.
    val isSettled = InvoiceRefund.isSettled(invoice)

    // A code scanned before the tip was chosen still asks for the price alone.
    val isTipMissing = status is InvoiceStatus.Underpaid && invoice.record.tipZatoshi > 0 &&
        status.missingZatoshi == invoice.record.tipZatoshi
    val texts = messages(invoice, isLate, canReturnDifference) + listOfNotNull(
        stringResource(R.string.Merchant_TipNotPaid).takeIf { isTipMissing },
    )
    val refundWait = stringResource(
        R.string.Merchant_RefundWaits,
        invoice.confirmations,
        SafePayment.SAFE_CONFIRMATIONS,
    ).takeIf { !isSettled && (canReturnDifference || canReturnAll) }
    if (texts.isEmpty()) {
        if (canReturnAll && isSettled) ReturnPaidSale(onClick = { onRefund(InvoiceRefund.Scope.Everything) })
        return
    }

    DecisionCard(texts + listOfNotNull(refundWait)) {
        if (canReturnDifference) {
            DecisionButton(
                title = stringResource(R.string.Merchant_ReturnDifference),
                tag = TestTags.merchantRefund(InvoiceRefund.Scope.Overpayment.name),
                enabled = isSettled,
                onClick = { onRefund(InvoiceRefund.Scope.Overpayment) },
            )
        }
        if (isUnderpaid) {
            DecisionButton(stringResource(R.string.Merchant_Accept), TestTags.MERCHANT_ACCEPT, onClick = onAccept)
        }
        if (canReturnAll) {
            DecisionButton(
                title = stringResource(R.string.Merchant_ReturnPayment),
                tag = TestTags.merchantRefund(InvoiceRefund.Scope.Everything.name),
                enabled = isSettled,
                // Next to the difference, which is what is owed, the whole payment is the rarer choice.
                style = if (canReturnDifference) ButtonStyle.Transparent else ButtonStyle.Solid,
                onClick = { onRefund(InvoiceRefund.Scope.Everything) },
            )
        }
    }
}

/** [texts] in a frame that stands out, with the [buttons] that answer them. */
@Composable
private fun DecisionCard(texts: List<String>, buttons: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 16.dp, end = 16.dp)
            .border(1.dp, ComposeAppTheme.colors.jacob, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        texts.forEach {
            Text(
                text = it,
                style = ComposeAppTheme.typography.subhead,
                color = ComposeAppTheme.colors.leah,
                textAlign = TextAlign.Center,
            )
        }
        buttons()
    }
}

// Quiet, since most paid sales need nothing more.
@Composable
private fun ReturnPaidSale(onClick: () -> Unit) {
    HSButton(
        modifier = Modifier
            .padding(top = 8.dp)
            .testTag(TestTags.merchantRefund(InvoiceRefund.Scope.Everything.name)),
        variant = ButtonVariant.Secondary,
        style = ButtonStyle.Transparent,
        size = ButtonSize.Small,
        title = stringResource(R.string.Merchant_ReturnPayment),
        onClick = onClick,
    )
}

@Composable
private fun messages(invoice: MerchantInvoice, isLate: Boolean, canReturnDifference: Boolean): List<String> = buildList {
    val status = invoice.status
    if (status is InvoiceStatus.Underpaid) {
        add(
            stringResource(
                if (status.canPayRest) R.string.Merchant_UnderpaidInfo else R.string.Merchant_UnderpaidClosedInfo
            )
        )
    }
    if (status is InvoiceStatus.Paid) {
        if (status.overpaidZatoshi > 0) {
            add(stringResource(R.string.Merchant_Overpaid, formatFiatAndZec(status.overpaidZatoshi, invoice.record)))
        }
        if (canReturnDifference) add(stringResource(R.string.Merchant_OverpaidInfo))
        if (status.forgivenZatoshi > 0) {
            add(stringResource(R.string.Merchant_Forgiven, formatFiatAndZec(status.forgivenZatoshi, invoice.record)))
        }
    }
    if (isLate) add(stringResource(R.string.Merchant_LateInfo))
}

@Composable
private fun DecisionButton(
    title: String,
    tag: String,
    enabled: Boolean = true,
    style: ButtonStyle = ButtonStyle.Solid,
    onClick: () -> Unit,
) {
    HSButton(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
        variant = ButtonVariant.Secondary,
        style = style,
        title = title,
        enabled = enabled,
        onClick = onClick,
    )
}
