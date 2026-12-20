package io.horizontalsystems.walletkit.modules.merchant.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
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
import io.horizontalsystems.walletkit.core.launchSafe
import io.horizontalsystems.walletkit.helpers.HudHelper
import io.horizontalsystems.walletkit.modules.merchant.MerchantSalesViewModel
import io.horizontalsystems.walletkit.modules.merchant.report.SalesPeriod
import io.horizontalsystems.walletkit.modules.merchant.report.SalesSummary
import io.horizontalsystems.walletkit.ui.compose.components.ListEmptyView
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.components.HSScaffold
import io.horizontalsystems.walletkit.uiv3.components.Section
import io.horizontalsystems.walletkit.uiv3.components.bottombars.ButtonsGroupVertical
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.IOException

@Composable
internal fun MerchantSalesScreen(
    viewModel: MerchantSalesViewModel,
    onOpenInvoice: (String) -> Unit,
    onBack: () -> Unit,
    ownerAction: @Composable (() -> Unit) -> () -> Unit,
) {
    val uiState = viewModel.uiState
    HSScaffold(
        title = merchantTitle(stringResource(R.string.Merchant_Sales)),
        onBack = onBack,
        bottomBar = {
            if (!uiState.invoices.isNullOrEmpty()) ExportButton(viewModel.reportFileName, viewModel::report, ownerAction)
        },
    ) {
        val invoices = uiState.invoices ?: return@HSScaffold
        Column {
            Periods(uiState.period, viewModel::onSelectPeriod)
            if (invoices.isEmpty()) {
                ListEmptyView(text = stringResource(R.string.Merchant_NoSales), icon = R.drawable.shopbag_24)
            } else {
                Summary(uiState.summary)
                VSpacer(12.dp)
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(invoices, key = { it.record.id }) { invoice ->
                        SaleRow(invoice, onClick = { onOpenInvoice(invoice.record.id) })
                    }
                }
            }
        }
    }
}

@Composable
private fun Periods(selected: SalesPeriod, onSelect: (SalesPeriod) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SalesPeriod.entries.forEach { period ->
            HSButton(
                modifier = Modifier.testTag(TestTags.merchantPeriod(period.name)),
                variant = if (period == selected) ButtonVariant.Primary else ButtonVariant.Secondary,
                size = ButtonSize.Small,
                title = when (period) {
                    SalesPeriod.Today -> stringResource(R.string.Timestamp_Today)
                    SalesPeriod.All -> stringResource(R.string.Transactions_All)
                    else -> stringResource(R.string.Merchant_PeriodDays, period.days.toString())
                },
                onClick = { onSelect(period) },
            )
        }
    }
}

@Composable
private fun Summary(summary: SalesSummary) {
    Section {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(
                text = stringResource(R.string.Merchant_PaidSales, summary.count.toString()),
                style = ComposeAppTheme.typography.subhead,
                color = ComposeAppTheme.colors.grey,
            )
            summary.fiat.forEach { (code, amount) ->
                Text(
                    modifier = Modifier.testTag(TestTags.merchantTotal(code)),
                    text = formatFiat(amount, code),
                    style = ComposeAppTheme.typography.title3,
                    color = ComposeAppTheme.colors.leah,
                )
            }
            summary.tips.forEach { (code, amount) ->
                Text(
                    modifier = Modifier.testTag(TestTags.merchantTips(code)),
                    text = stringResource(R.string.Merchant_Tips, formatFiat(amount, code)),
                    style = ComposeAppTheme.typography.subhead,
                    color = ComposeAppTheme.colors.leah,
                )
            }
            Text(
                text = formatZec(summary.zatoshi),
                style = ComposeAppTheme.typography.subhead,
                color = ComposeAppTheme.colors.grey,
            )
        }
    }
}

@Composable
private fun ExportButton(
    fileName: String,
    report: () -> String,
    ownerAction: @Composable (() -> Unit) -> () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val coroutineScope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch {
            if (writeText(context, uri, report)) {
                HudHelper.showSuccessMessage(view, R.string.Merchant_ReportSaved)
            } else {
                HudHelper.showErrorMessage(view, R.string.Merchant_ReportFailed)
            }
        }
    }
    // The sales leave the phone with the file, so a cashier needs the owner for it.
    val export = ownerAction {
        // The file picker is another app: without this the wallet locks itself behind it.
        App.pinComponent.keepUnlocked()
        launcher.launchSafe(fileName, view)
    }
    ButtonsGroupVertical {
        HSButton(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.MERCHANT_EXPORT),
            variant = ButtonVariant.Secondary,
            icon = painterResource(R.drawable.file_24),
            title = stringResource(R.string.Merchant_ExportCsv),
            onClick = export,
        )
    }
}

// [text] is built here too, off the main thread: a long history makes a long file.
private suspend fun writeText(context: Context, uri: Uri, text: () -> String): Boolean = withContext(Dispatchers.IO) {
    try {
        val bytes = text().toByteArray()
        val stream = context.contentResolver.openOutputStream(uri) ?: throw IOException("No stream for the file")
        stream.use { it.write(bytes) }
        true
    } catch (expected: IOException) {
        Timber.w(expected, "Report was not saved")
        false
    } catch (expected: SecurityException) {
        Timber.w(expected, "Report was not saved")
        false
    }
}
