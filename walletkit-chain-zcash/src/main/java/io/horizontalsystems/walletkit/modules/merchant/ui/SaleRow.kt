package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.helpers.DateHelper
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoice
import io.horizontalsystems.walletkit.modules.merchant.totalFiat
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.components.BoxBordered
import io.horizontalsystems.walletkit.uiv3.components.cell.CellMiddleInfo
import io.horizontalsystems.walletkit.uiv3.components.cell.CellPrimary
import io.horizontalsystems.walletkit.uiv3.components.cell.CellRightInfo
import io.horizontalsystems.walletkit.uiv3.components.cell.hs
import java.util.Date

@Composable
internal fun SaleRow(
    invoice: MerchantInvoice,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val record = invoice.record
    BoxBordered(bottom = true) {
        CellPrimary(
            modifier = modifier.testTag(TestTags.merchantSale(record.reference)),
            middle = {
                CellMiddleInfo(
                    title = (record.note?.value ?: record.reference).let { title ->
                        if (record.splitCount > 1) "$title · ${record.splitIndex}/${record.splitCount}" else title
                    }.hs,
                    subtitle = listOfNotNull(
                        DateHelper.getDayAndTime(Date(record.createdAt * 1000)),
                        stringResource(R.string.Merchant_ManualRateMark).takeIf { record.rateIsManual },
                    ).joinToString(" · ").hs,
                    description = invoice.status.title().hs(color = invoice.status.color()),
                )
            },
            right = {
                CellRightInfo(
                    title = formatFiat(record.totalFiat, record.fiatCode).hs,
                    subtitle = formatZec(record.zatoshi).hs,
                )
            },
            backgroundColor = ComposeAppTheme.colors.lawrence,
            onClick = onClick,
        )
    }
}
