package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.helpers.DateHelper
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoice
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
    hasDivider: Boolean = true,
) {
    val record = invoice.record
    BoxBordered(bottom = hasDivider) {
        CellPrimary(
            modifier = modifier.testTag(TestTags.merchantSale(record.reference)),
            middle = {
                CellMiddleInfo(
                    title = (record.note?.value ?: record.reference).hs,
                    subtitle = DateHelper.getDayAndTime(Date(record.createdAt * 1000)).hs,
                )
            },
            right = {
                CellRightInfo(
                    title = formatFiat(record.fiatAmount, record.fiatCode).hs,
                    subtitle = invoice.status.title().hs(color = invoice.status.color()),
                )
            },
            backgroundColor = ComposeAppTheme.colors.lawrence,
            onClick = onClick,
        )
    }
}
