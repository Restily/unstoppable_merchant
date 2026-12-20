package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.ButtonStyle
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoice
import io.horizontalsystems.walletkit.modules.merchant.MerchantSplitUiState
import io.horizontalsystems.walletkit.modules.merchant.totalFiat
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.components.BoxBordered
import io.horizontalsystems.walletkit.uiv3.components.HSScaffold
import io.horizontalsystems.walletkit.uiv3.components.bottombars.ButtonsGroupVertical
import io.horizontalsystems.walletkit.uiv3.components.cell.CellMiddleInfo
import io.horizontalsystems.walletkit.uiv3.components.cell.CellPrimary
import io.horizontalsystems.walletkit.uiv3.components.cell.CellRightInfo
import io.horizontalsystems.walletkit.uiv3.components.cell.CellRightNavigation
import io.horizontalsystems.walletkit.uiv3.components.cell.hs

/** The parts of a split sale; each opens the invoice its person scans. */
@Composable
internal fun MerchantSplitScreen(
    uiState: MerchantSplitUiState,
    onOpenInvoice: (String) -> Unit,
    onBack: () -> Unit,
) {
    HSScaffold(
        title = merchantTitle(stringResource(R.string.Merchant_SplitBill)),
        onBack = onBack,
        bottomBar = { DoneButton(uiState.isPaid, onBack) },
    ) {
        val parts = uiState.parts ?: return@HSScaffold
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item { Total(uiState) }
            items(parts, key = { it.record.id }) { part ->
                PartRow(part, onClick = { onOpenInvoice(part.record.id) })
            }
        }
    }
}

@Composable
private fun Total(uiState: MerchantSplitUiState) {
    val parts = uiState.parts ?: return
    val fiatCode = parts.firstOrNull()?.record?.fiatCode ?: return
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        VSpacer(12.dp)
        Text(
            text = formatFiat(uiState.fiatAmount, fiatCode),
            style = ComposeAppTheme.typography.title2R,
            color = ComposeAppTheme.colors.leah,
        )
        Text(
            text = formatZec(uiState.zatoshi),
            style = ComposeAppTheme.typography.headline1,
            color = ComposeAppTheme.colors.grey,
        )
        VSpacer(8.dp)
        Text(
            modifier = Modifier.testTag(TestTags.MERCHANT_SPLIT_PROGRESS),
            text = stringResource(
                R.string.Merchant_SplitPaid,
                uiState.paidCount.toString(),
                parts.size.toString(),
            ),
            style = ComposeAppTheme.typography.headline1,
            color = if (uiState.isPaid) ComposeAppTheme.colors.remus else ComposeAppTheme.colors.leah,
        )
        VSpacer(24.dp)
    }
}

@Composable
private fun PartRow(part: MerchantInvoice, onClick: () -> Unit) {
    val record = part.record
    BoxBordered(top = record.splitIndex == 1, bottom = true) {
        CellPrimary(
            modifier = Modifier.testTag(TestTags.merchantSplitPart(record.splitIndex)),
            middle = {
                CellMiddleInfo(
                    title = stringResource(
                        R.string.Merchant_SplitPart,
                        record.splitIndex.toString(),
                        record.splitCount.toString(),
                    ).hs,
                    subtitle = part.listStatus(),
                )
            },
            right = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CellRightInfo(
                        title = formatFiat(record.totalFiat, record.fiatCode).hs,
                        subtitle = formatZec(record.zatoshi).hs,
                    )
                    CellRightNavigation()
                }
            },
            backgroundColor = ComposeAppTheme.colors.lawrence,
            onClick = onClick,
        )
    }
}

@Composable
private fun DoneButton(isPaid: Boolean, onDone: () -> Unit) {
    ButtonsGroupVertical {
        HSButton(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.MERCHANT_SPLIT_DONE),
            // Until everyone has paid, the parts above come first.
            variant = if (isPaid) ButtonVariant.Primary else ButtonVariant.Secondary,
            style = if (isPaid) ButtonStyle.Solid else ButtonStyle.Transparent,
            title = stringResource(R.string.Button_Done),
            onClick = onDone,
        )
    }
}

