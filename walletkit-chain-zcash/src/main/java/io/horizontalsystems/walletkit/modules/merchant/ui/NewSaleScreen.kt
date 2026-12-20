package io.horizontalsystems.walletkit.modules.merchant.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.horizontalsystems.designkit.components.ButtonSize
import io.horizontalsystems.designkit.components.ButtonStyle
import io.horizontalsystems.designkit.components.ButtonVariant
import io.horizontalsystems.designkit.components.HSButton
import io.horizontalsystems.designkit.components.HSIconButton
import io.horizontalsystems.designkit.components.HSInput
import io.horizontalsystems.designkit.theme.ComposeAppTheme
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.modules.merchant.CreatedSale
import io.horizontalsystems.walletkit.modules.merchant.InvoiceSplit
import io.horizontalsystems.walletkit.modules.merchant.ManualRateCheck
import io.horizontalsystems.walletkit.modules.merchant.MerchantPaymentAlert
import io.horizontalsystems.walletkit.modules.merchant.NewSaleUiState
import io.horizontalsystems.walletkit.modules.merchant.NewSaleViewModel
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantRateState
import io.horizontalsystems.walletkit.ui.compose.TranslatableString
import io.horizontalsystems.walletkit.ui.compose.components.MenuItem
import io.horizontalsystems.walletkit.ui.compose.components.VSpacer
import io.horizontalsystems.walletkit.uiv3.TestTags
import io.horizontalsystems.walletkit.uiv3.components.AlertCard
import io.horizontalsystems.walletkit.uiv3.components.AlertFormat
import io.horizontalsystems.walletkit.uiv3.components.AlertType
import io.horizontalsystems.walletkit.uiv3.components.HSScaffold
import io.horizontalsystems.walletkit.uiv3.components.bottombars.ButtonsGroupVertical
import kotlinx.coroutines.launch

@Composable
internal fun NewSaleScreen(
    viewModel: NewSaleViewModel,
    onOpenSale: (CreatedSale) -> Unit,
    onOpenSales: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleManualRate: () -> Unit,
    isCashierMode: Boolean,
    onBack: () -> Unit,
) {
    val uiState = viewModel.uiState

    // The cashier cannot leave Merchant Mode: going back asks for the owner's passcode.
    BackHandler(enabled = isCashierMode, onBack = onBack)

    AskToNotify()
    // The market rate is refreshed while this screen is in view, not under an invoice.
    DisposableEffect(viewModel) {
        viewModel.isOnScreen.value = true
        onDispose { viewModel.isOnScreen.value = false }
    }

    val openSale by rememberUpdatedState(onOpenSale)
    LaunchedEffect(uiState.created) {
        uiState.created?.let {
            openSale(it)
            viewModel.onSaleOpened()
        }
    }

    HSScaffold(
        title = merchantTitle(stringResource(R.string.Merchant_NewSale)),
        onBack = onBack,
        menuItems = listOf(
            // The sales history stays in the top right corner.
            MenuItem(
                title = TranslatableString.ResString(R.string.Merchant_Settings),
                icon = R.drawable.gear_24,
                testTag = TestTags.MERCHANT_SETTINGS,
                onClick = onOpenSettings,
            ),
            MenuItem(
                title = TranslatableString.ResString(R.string.Merchant_Sales),
                icon = R.drawable.list_24,
                testTag = TestTags.MERCHANT_SALES,
                onClick = onOpenSales,
            ),
        ),
        bottomBar = { CreateButton(uiState.canCreate, viewModel::createInvoice) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            VSpacer(12.dp)
            SaleInputs(uiState, viewModel::onEnterAmount, viewModel::onSelectCurrency, viewModel::onEnterNote)
            VSpacer(12.dp)
            Split(uiState, viewModel::onChangeParts)
            VSpacer(24.dp)
            CustomerPays(uiState)
            VSpacer(24.dp)
            RateSection(uiState, viewModel::onEnterManualRate, onToggleManualRate)
            Notices(uiState)
            VSpacer(24.dp)
        }
    }
}

@Composable
private fun SaleInputs(
    uiState: NewSaleUiState,
    onEnterAmount: (String) -> Unit,
    onSelectCurrency: (MerchantCurrency) -> Unit,
    onEnterNote: (String) -> Unit,
) {
    val focusRequester = rememberFocusOnOpen(isReady = uiState.isWalletReady)
    Column {
        HSInput(
            value = uiState.amountText,
            onValueChange = onEnterAmount,
            hint = "0",
            singleLine = true,
            textStyle = ComposeAppTheme.typography.title2R,
            hintStyle = ComposeAppTheme.typography.title2R,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            textFieldModifier = Modifier
                .focusRequester(focusRequester)
                .testTag(TestTags.MERCHANT_AMOUNT),
            trailing = { CurrencySelector(uiState.currency, onSelectCurrency) },
        )
        VSpacer(12.dp)
        HSInput(
            value = uiState.note,
            onValueChange = onEnterNote,
            hint = stringResource(R.string.Merchant_NoteHint),
            singleLine = true,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            textFieldModifier = Modifier.testTag(TestTags.MERCHANT_NOTE),
        )
    }
}

// From Android 13 the cashier allows notifications, which say that a sale is paid while the
// app is in the background. The system shows its question twice at most.
@Composable
private fun AskToNotify() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (!MerchantPaymentAlert.canNotify(context)) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}

/** How many people share the bill, and what each of them pays. */
@Composable
private fun Split(uiState: NewSaleUiState, onChangeParts: (Int) -> Unit) {
    // Splitting is an option: the counter opens at two people and closes again back at one.
    if (uiState.parts == 1) {
        HSButton(
            modifier = Modifier.testTag(TestTags.MERCHANT_SPLIT_BILL),
            variant = ButtonVariant.Secondary,
            style = ButtonStyle.Transparent,
            size = ButtonSize.Small,
            title = stringResource(R.string.Merchant_SplitBillButton),
            onClick = { onChangeParts(2) },
        )
        return
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.Merchant_SplitBetween),
                style = ComposeAppTheme.typography.subhead,
                color = ComposeAppTheme.colors.grey,
            )
            HSIconButton(
                modifier = Modifier.testTag(TestTags.MERCHANT_SPLIT_LESS),
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
                icon = painterResource(R.drawable.minus_24),
                contentDescription = stringResource(R.string.Merchant_SplitLess),
                onClick = { onChangeParts(uiState.parts - 1) },
            )
            Text(
                modifier = Modifier
                    .widthIn(min = 48.dp)
                    .testTag(TestTags.MERCHANT_SPLIT_COUNT),
                text = uiState.parts.toString(),
                style = ComposeAppTheme.typography.headline1,
                color = ComposeAppTheme.colors.leah,
                textAlign = TextAlign.Center,
            )
            HSIconButton(
                modifier = Modifier.testTag(TestTags.MERCHANT_SPLIT_MORE),
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
                icon = painterResource(R.drawable.plus_24),
                contentDescription = stringResource(R.string.Merchant_SplitMore),
                enabled = uiState.parts < InvoiceSplit.MAX_PARTS,
                onClick = { onChangeParts(uiState.parts + 1) },
            )
        }
        // The first part carries what does not divide evenly, so the others show the share.
        val share = uiState.split?.takeIf { uiState.parts > 1 }?.last()
        if (share != null) {
            VSpacer(4.dp)
            Text(
                modifier = Modifier.testTag(TestTags.MERCHANT_SPLIT_EACH),
                text = stringResource(R.string.Merchant_SplitEach, formatFiat(share.fiatAmount, uiState.currency.code)),
                style = ComposeAppTheme.typography.caption,
                color = ComposeAppTheme.colors.grey,
            )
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
private fun CustomerPays(uiState: NewSaleUiState) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.Merchant_CustomerPays),
            style = ComposeAppTheme.typography.body,
            color = ComposeAppTheme.colors.grey,
        )
        VSpacer(4.dp)
        Text(
            modifier = Modifier.testTag(TestTags.MERCHANT_ZEC_AMOUNT),
            text = uiState.zatoshi?.let(::formatZec) ?: "— ZEC",
            style = ComposeAppTheme.typography.title2R,
            color = if (uiState.zatoshi == null) ComposeAppTheme.colors.andy else ComposeAppTheme.colors.leah,
        )
        VSpacer(4.dp)
        Text(
            text = stringResource(R.string.Merchant_PaidInZec, uiState.currency.code),
            style = ComposeAppTheme.typography.subhead,
            color = ComposeAppTheme.colors.grey,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RateSection(
    uiState: NewSaleUiState,
    onEnterManualRate: (String) -> Unit,
    onToggleManualRate: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val manualRateText = uiState.manualRateText
        if (manualRateText != null) {
            HSInput(
                value = manualRateText,
                onValueChange = onEnterManualRate,
                hint = stringResource(R.string.Merchant_ManualRateHint, uiState.currency.code),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                textFieldModifier = Modifier.testTag(TestTags.MERCHANT_MANUAL_RATE),
            )
        } else {
            MarketRate(uiState.marketRate, uiState.currency)
        }
        VSpacer(8.dp)
        HSButton(
            modifier = Modifier.testTag(TestTags.MERCHANT_TOGGLE_RATE),
            variant = ButtonVariant.Secondary,
            style = ButtonStyle.Transparent,
            size = ButtonSize.Small,
            title = stringResource(
                if (manualRateText == null) R.string.Merchant_ManualRate else R.string.Merchant_MarketRate
            ),
            onClick = onToggleManualRate,
        )
    }
}

@Composable
private fun MarketRate(state: MerchantRateState, currency: MerchantCurrency) {
    if (state !is MerchantRateState.Available) return
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = stringResource(R.string.Merchant_Rate, formatFiat(state.rate.value, currency.code)),
            style = ComposeAppTheme.typography.body,
            color = ComposeAppTheme.colors.leah,
        )
        Text(
            text = stringResource(R.string.Merchant_RateUpdated, formatTime(state.rate.updatedAt)),
            style = ComposeAppTheme.typography.subhead,
            color = ComposeAppTheme.colors.grey,
        )
    }
}

@Composable
private fun Notices(uiState: NewSaleUiState) {
    val isRateMissing = uiState.manualRateText == null && uiState.marketRate == MerchantRateState.Unavailable
    val texts = buildList {
        if (isRateMissing) add(R.string.Merchant_RateUnavailable)
        if (uiState.isAmountRejected) add(R.string.Merchant_AmountRejected)
        if (uiState.isSplitRejected) add(R.string.Merchant_SplitTooSmall)
        if (!uiState.isWalletReady) add(R.string.Merchant_WaitSync)
        if (uiState.createFailed) add(R.string.Merchant_CreateFailed)
    }
    val rateCheck = when (val check = uiState.manualRateCheck) {
        is ManualRateCheck.TooFar -> stringResource(
            R.string.Merchant_ManualRateTooFar,
            ManualRateCheck.MAX_DEVIATION_PERCENT,
            formatFiat(check.marketRate, uiState.currency.code),
        )
        ManualRateCheck.Unchecked -> stringResource(R.string.Merchant_ManualRateUnchecked)
        ManualRateCheck.NoMarket -> stringResource(R.string.Merchant_ManualRateNoMarket)
        ManualRateCheck.Accepted, null -> null
    }
    (listOfNotNull(rateCheck) + texts.map { stringResource(it) }).forEach {
        VSpacer(12.dp)
        AlertCard(
            modifier = Modifier.fillMaxWidth(),
            format = AlertFormat.Inline,
            type = AlertType.Caution,
            text = it,
        )
    }
}
