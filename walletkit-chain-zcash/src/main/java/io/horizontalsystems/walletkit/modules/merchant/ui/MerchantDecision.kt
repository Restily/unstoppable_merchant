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
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.modules.merchant.InvoiceRefund
import io.horizontalsystems.walletkit.modules.merchant.InvoiceStatus
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoice
import io.horizontalsystems.walletkit.modules.merchant.isPaidLate
import io.horizontalsystems.walletkit.uiv3.TestTags

/**
 * Shown when a payment was not what the invoice asked for: too much, too little or too late.
 * It says what is wrong and offers what the merchant can do about it.
 */
@Composable
internal fun MerchantDecision(
    invoice: MerchantInvoice,
    refunds: Set<InvoiceRefund.Scope>,
    isRefundForOwner: Boolean,
    onAccept: () -> Unit,
    onRefund: (InvoiceRefund.Scope) -> Unit,
) {
    val status = invoice.status
    val isUnderpaid = status is InvoiceStatus.Underpaid
    val isLate = invoice.record.isPaidLate && status !is InvoiceStatus.Refunded
    val canReturnDifference = InvoiceRefund.Scope.Overpayment in refunds
    val canReturnAll = InvoiceRefund.Scope.Everything in refunds && (isUnderpaid || isLate)

    // A code scanned before the tip was chosen still asks for the price alone.
    val isTipMissing = status is InvoiceStatus.Underpaid && invoice.record.tipZatoshi > 0 &&
        status.missingZatoshi == invoice.record.tipZatoshi
    val texts = messages(status, isLate, canReturnDifference) + listOfNotNull(
        stringResource(R.string.Merchant_TipNotPaid).takeIf { isTipMissing },
        stringResource(R.string.Merchant_RefundByOwner).takeIf { isRefundForOwner },
    )
    if (texts.isEmpty()) return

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
        if (canReturnDifference) {
            DecisionButton(
                title = stringResource(R.string.Merchant_ReturnDifference),
                tag = TestTags.merchantRefund(InvoiceRefund.Scope.Overpayment.name),
                onClick = { onRefund(InvoiceRefund.Scope.Overpayment) },
            )
        }
        if (isUnderpaid) {
            DecisionButton(stringResource(R.string.Merchant_Accept), TestTags.MERCHANT_ACCEPT, onAccept)
        }
        if (canReturnAll) {
            DecisionButton(
                title = stringResource(R.string.Merchant_ReturnPayment),
                tag = TestTags.merchantRefund(InvoiceRefund.Scope.Everything.name),
                onClick = { onRefund(InvoiceRefund.Scope.Everything) },
            )
        }
    }
}

@Composable
private fun messages(status: InvoiceStatus, isLate: Boolean, canReturnDifference: Boolean): List<String> = buildList {
    if (status is InvoiceStatus.Underpaid) {
        add(
            stringResource(
                if (status.canPayRest) R.string.Merchant_UnderpaidInfo else R.string.Merchant_UnderpaidClosedInfo
            )
        )
    }
    if (status is InvoiceStatus.Paid) {
        if (status.overpaidZatoshi > 0) {
            add(stringResource(R.string.Merchant_Overpaid, formatZec(status.overpaidZatoshi)))
        }
        if (canReturnDifference) add(stringResource(R.string.Merchant_OverpaidInfo))
        if (status.forgivenZatoshi > 0) {
            add(stringResource(R.string.Merchant_Forgiven, formatZec(status.forgivenZatoshi)))
        }
    }
    if (isLate) add(stringResource(R.string.Merchant_LateInfo))
}

@Composable
private fun DecisionButton(title: String, tag: String, onClick: () -> Unit) {
    HSButton(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
        variant = ButtonVariant.Secondary,
        title = title,
        onClick = onClick,
    )
}
