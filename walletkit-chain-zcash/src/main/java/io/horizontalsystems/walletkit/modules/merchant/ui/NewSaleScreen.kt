package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.ButtonSize
import io.horizontalsystems.designkit.components.ButtonStyle
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.components.HSInput
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.modules.merchant.MerchantInvoice
import io.horizontalsystems.walletkit.modules.merchant.NewSaleUiState
import io.horizontalsystems.walletkit.modules.merchant.NewSaleViewModel
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantRateState
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.components.AlertCard
import io.horizontalsystems.walletkit.uiv3.components.AlertFormat
import io.horizontalsystems.walletkit.uiv3.components.AlertType
import io.horizontalsystems.walletkit.uiv3.components.HSScaffold
import io.horizontalsystems.walletkit.uiv3.components.Section
import io.horizontalsystems.walletkit.uiv3.components.bottombars.ButtonsGroupVertical
import kotlinx.coroutines.launch

@Composable
internal fun NewSaleScreen(
    viewModel: NewSaleViewModel,
    onOpenInvoice: (String) -> Unit,
    onOpenSales: () -> Unit,
    onBack: () -> Unit,
) {
    val uiState = viewModel.uiState

    val openInvoice by rememberUpdatedState(onOpenInvoice)
    LaunchedEffect(uiState.createdInvoiceId) {
        uiState.createdInvoiceId?.let {
            openInvoice(it)
            viewModel.onInvoiceOpened()
        }
    }

    HSScaffold(
        title = merchantTitle(stringResource(R.string.Merchant_NewSale)),
        onBack = onBack,
        bottomBar = { CreateButton(uiState.canCreate, viewModel::createInvoice) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
        ) {
            VSpacer(12.dp)
            AmountInput(
                text = uiState.amountText,
                currency = uiState.currency,
                onEnterAmount = viewModel::onEnterAmount,
                onSelectCurrency = viewModel::onSelectCurrency,
            )
            VSpacer(12.dp)
            Conversion(uiState, viewModel::onEnterManualRate, viewModel::onToggleManualRate)
            VSpacer(12.dp)
            HSInput(
                modifier = Modifier.padding(horizontal = 16.dp),
                value = uiState.note,
                onValueChange = viewModel::onEnterNote,
                hint = stringResource(R.string.Merchant_NoteHint),
                singleLine = true,
                textFieldModifier = Modifier.testTag(TestTags.MERCHANT_NOTE),
            )
            Notices(uiState)
            RecentSales(uiState.recentSales, onOpenInvoice, onOpenSales)
            VSpacer(24.dp)
        }
    }
}

@Composable
private fun AmountInput(
    text: String,
    currency: MerchantCurrency,
    onEnterAmount: (String) -> Unit,
    onSelectCurrency: (MerchantCurrency) -> Unit,
) {
    HSInput(
        modifier = Modifier.padding(horizontal = 16.dp),
        value = text,
        onValueChange = onEnterAmount,
        hint = "0",
        singleLine = true,
        textStyle = ComposeAppTheme.typography.title2R,
        hintStyle = ComposeAppTheme.typography.title2R,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        textFieldModifier = Modifier.testTag(TestTags.MERCHANT_AMOUNT),
        trailing = { CurrencySelector(currency, onSelectCurrency) },
    )
}

/** What the customer pays, and the rate that makes it. */
@Composable
private fun Conversion(
    uiState: NewSaleUiState,
    onEnterManualRate: (String) -> Unit,
    onToggleManualRate: () -> Unit,
) {
    Section {
        Column(Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.Merchant_CustomerPays),
                    style = ComposeAppTheme.typography.subhead,
                    color = ComposeAppTheme.colors.grey,
                )
                Text(
                    modifier = Modifier.testTag(TestTags.MERCHANT_ZEC_AMOUNT),
                    text = uiState.zatoshi?.let(::formatZec) ?: "— ZEC",
                    style = ComposeAppTheme.typography.headline1,
                    color = if (uiState.zatoshi == null) ComposeAppTheme.colors.andy else ComposeAppTheme.colors.leah,
                )
            }
            VSpacer(12.dp)
            Rate(uiState, onEnterManualRate, onToggleManualRate)
            VSpacer(12.dp)
            Text(
                text = stringResource(R.string.Merchant_PaidInZec, uiState.currency.code),
                style = ComposeAppTheme.typography.caption,
                color = ComposeAppTheme.colors.grey,
            )
        }
    }
}

@Composable
private fun Rate(
    uiState: NewSaleUiState,
    onEnterManualRate: (String) -> Unit,
    onToggleManualRate: () -> Unit,
) {
    val manualRateText = uiState.manualRateText
    Column(horizontalAlignment = Alignment.End) {
        if (manualRateText != null) {
            HSInput(
                value = manualRateText,
                onValueChange = onEnterManualRate,
                hint = stringResource(R.string.Merchant_ManualRateHint, uiState.currency.code),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textFieldModifier = Modifier.testTag(TestTags.MERCHANT_MANUAL_RATE),
            )
            VSpacer(12.dp)
            RateButton(stringResource(R.string.Merchant_MarketRate), onToggleManualRate)
        } else {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MarketRate(uiState.marketRate, uiState.currency, Modifier.weight(1f))
                RateButton(stringResource(R.string.Merchant_ChangeRate), onToggleManualRate)
            }
        }
    }
}

@Composable
private fun MarketRate(state: MerchantRateState, currency: MerchantCurrency, modifier: Modifier = Modifier) {
    val rate = (state as? MerchantRateState.Available)?.rate
    Column(modifier) {
        Text(
            text = stringResource(R.string.Merchant_Rate, rate?.let { formatFiat(it.value, currency.code) } ?: "—"),
            style = ComposeAppTheme.typography.subhead,
            color = ComposeAppTheme.colors.leah,
        )
        rate?.let {
            Text(
                text = stringResource(R.string.Merchant_RateUpdated, formatTime(it.updatedAt)),
                style = ComposeAppTheme.typography.caption,
                color = ComposeAppTheme.colors.grey,
            )
        }
    }
}

@Composable
private fun RateButton(title: String, onClick: () -> Unit) {
    HSButton(
        modifier = Modifier.testTag(TestTags.MERCHANT_TOGGLE_RATE),
        variant = ButtonVariant.Secondary,
        size = ButtonSize.Small,
        title = title,
        onClick = onClick,
    )
}

@Composable
private fun RecentSales(
    sales: List<MerchantInvoice>,
    onOpenInvoice: (String) -> Unit,
    onOpenSales: () -> Unit,
) {
    if (sales.isEmpty()) return
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 32.dp, top = 16.dp, end = 16.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.Merchant_RecentSales),
                style = ComposeAppTheme.typography.subheadSB,
                color = ComposeAppTheme.colors.grey,
            )
            HSButton(
                modifier = Modifier.testTag(TestTags.MERCHANT_SALES),
                variant = ButtonVariant.Secondary,
                style = ButtonStyle.Transparent,
                size = ButtonSize.Small,
                title = stringResource(R.string.Merchant_AllSales),
                onClick = onOpenSales,
            )
        }
        Section {
            sales.forEachIndexed { index, sale ->
                SaleRow(
                    invoice = sale,
                    onClick = { onOpenInvoice(sale.record.id) },
                    hasDivider = index < sales.lastIndex,
                )
            }
        }
    }
}

@Composable
private fun CreateButton(enabled: Boolean, createInvoice: suspend () -> Unit) {
    val coroutineScope = rememberCoroutineScope()
    var isCreating by remember { mutableStateOf(false) }
    ButtonsGroupVertical {
        HSButton(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.MERCHANT_CREATE),
            title = stringResource(R.string.Merchant_CreateInvoice),
            enabled = enabled && !isCreating,
            loadingIndicator = isCreating,
            onClick = {
                isCreating = true
                coroutineScope.launch {
                    try {
                        createInvoice()
                    } finally {
                        isCreating = false
                    }
                }
            },
        )
    }
}

@Composable
private fun Notices(uiState: NewSaleUiState) {
    val isRateMissing = uiState.manualRateText == null && uiState.marketRate == MerchantRateState.Unavailable
    val texts = buildList {
        if (isRateMissing) add(R.string.Merchant_RateUnavailable)
        if (uiState.isAmountRejected) add(R.string.Merchant_AmountRejected)
        if (!uiState.isWalletReady) add(R.string.Merchant_WaitSync)
        if (uiState.createFailed) add(R.string.Merchant_CreateFailed)
    }
    Column(Modifier.padding(horizontal = 16.dp)) {
        texts.forEach {
            VSpacer(12.dp)
            AlertCard(
                modifier = Modifier.fillMaxWidth(),
                format = AlertFormat.Inline,
                type = AlertType.Caution,
                text = stringResource(it),
            )
        }
    }
}
