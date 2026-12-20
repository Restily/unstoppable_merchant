package io.horizontalsystems.walletkit.modules.merchant

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.viewmodel.compose.viewModel
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.entities.Wallet
import io.horizontalsystems.walletkit.helpers.HudHelper
import io.horizontalsystems.walletkit.modules.merchant.ui.CashierSettings
import io.horizontalsystems.walletkit.modules.merchant.ui.MerchantInvoiceActions
import io.horizontalsystems.walletkit.modules.merchant.ui.MerchantInvoiceScreen
import io.horizontalsystems.walletkit.modules.merchant.ui.MerchantRefundScreen
import io.horizontalsystems.walletkit.modules.merchant.ui.MerchantSalesScreen
import io.horizontalsystems.walletkit.modules.merchant.ui.MerchantSettingsScreen
import io.horizontalsystems.walletkit.modules.merchant.ui.MerchantSplitScreen
import io.horizontalsystems.walletkit.modules.merchant.ui.MerchantViewingKeyScreen
import io.horizontalsystems.walletkit.modules.merchant.ui.NewSaleScreen
import io.horizontalsystems.walletkit.modules.nav3.HSNavigation
import io.horizontalsystems.walletkit.modules.nav3.HSPage
import io.horizontalsystems.walletkit.modules.pin.SetCashierPinPage
import io.horizontalsystems.walletkit.modules.send.v2.SendV2Page
import kotlinx.serialization.Serializable

@Serializable
data class NewSalePage(val wallet: Wallet) : HSPage() {

    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val viewModel = viewModel<NewSaleViewModel>(factory = MerchantModule.NewSaleFactory(wallet))
        // The customer sees this phone, so the wallet's balance is hidden from here on.
        LaunchedEffect(Unit) { App.balanceHiddenManager.hideBalance() }
        val isCashierMode by App.pinComponent.isCashierModeOnFlow.collectAsState()
        // A rate typed by hand sets the price, so a cashier needs the owner to switch to one.
        val typeRateWithOwnerPin = navigation.ownerAction(viewModel::onToggleManualRate)
        NewSaleScreen(
            viewModel = viewModel,
            onOpenSale = { sale ->
                navigation.slideFromRight(
                    when (sale) {
                        is CreatedSale.Invoice -> MerchantInvoicePage(wallet, sale.id)
                        is CreatedSale.Split -> MerchantSplitPage(wallet, sale.id)
                    }
                )
            },
            onOpenSales = { navigation.slideFromRight(MerchantSalesPage(wallet)) },
            onOpenSettings = { navigation.slideFromRight(MerchantSettingsPage(wallet)) },
            onToggleManualRate = {
                if (viewModel.uiState.manualRateText == null) typeRateWithOwnerPin() else viewModel.onToggleManualRate()
            },
            isCashierMode = isCashierMode,
            onBack = navigation.ownerAction {
                // Outside Merchant Mode the wallet is open, so the session is the owner's now.
                App.pinComponent.takeOverAsOwner()
                navigation.removeLastOrNull()
            },
        )
    }
}

@Serializable
data class MerchantInvoicePage(val wallet: Wallet, val invoiceId: String) : HSPage() {

    // Each invoice keeps its own view model.
    override fun contentKey() = "MerchantInvoicePage-$invoiceId"

    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val viewModel = viewModel<MerchantInvoiceViewModel>(
            factory = MerchantModule.InvoiceFactory(wallet, invoiceId)
        )
        MerchantInvoiceScreen(
            uiState = viewModel.uiState,
            actions = MerchantInvoiceActions(
                onCancel = navigation.ownerAction(viewModel::onCancel),
                onAccept = navigation.ownerAction(viewModel::onAccept),
                onSelectTip = viewModel::onSelectTip,
                onRefund = { scope, scanned ->
                    navigation.slideFromRight(MerchantRefundPage(wallet, invoiceId, scope, scanned))
                },
                onBack = navigation::removeLastOrNull,
            ),
        )
    }
}

@Serializable
data class MerchantSplitPage(val wallet: Wallet, val splitId: String) : HSPage() {

    // Each split keeps its own view model.
    override fun contentKey() = "MerchantSplitPage-$splitId"

    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val viewModel = viewModel<MerchantSplitViewModel>(factory = MerchantModule.SplitFactory(wallet, splitId))
        MerchantSplitScreen(
            uiState = viewModel.uiState,
            onOpenInvoice = { navigation.slideFromRight(MerchantInvoicePage(wallet, it)) },
            onBack = navigation::removeLastOrNull,
        )
    }
}

/** The viewing key for the accountant. It is private, so it is asked for with the PIN and kept off screenshots. */
@Serializable
data class MerchantViewingKeyPage(val wallet: Wallet) :
    HSPage(screenshotEnabled = false, requireAuthorization = true) {

    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val viewModel = viewModel<MerchantViewingKeyViewModel>(factory = MerchantModule.ViewingKeyFactory(wallet))
        MerchantViewingKeyScreen(
            uiState = viewModel.uiState,
            onReveal = viewModel::onReveal,
            onBack = navigation::removeLastOrNull,
        )
    }
}

// A setting that guards the owner's money, so it takes the owner's passcode.
@Serializable
data class MerchantSettingsPage(val wallet: Wallet) : HSPage(requireAuthorization = true) {

    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val isCashierMode by App.pinComponent.isCashierModeOnFlow.collectAsState()
        val view = LocalView.current
        // The passcode typed next is always the cashier's: it never sets up the owner's one, which
        // has to be there already.
        val turnOnCashierMode = {
            if (App.pinComponent.isPinSet) {
                navigation.slideFromRight(SetCashierPinPage)
            } else {
                HudHelper.showErrorMessage(view, textRes = R.string.CashierMode_PinRequired)
            }
        }
        val viewModel = viewModel<MerchantSettingsViewModel>(factory = MerchantModule.SettingsFactory())
        MerchantSettingsScreen(
            uiState = viewModel.uiState,
            onSelectCurrency = viewModel::onSelectCurrency,
            onEnter = viewModel::onEnter,
            cashier = CashierSettings(
                isOn = isCashierMode,
                // The owner already entered their passcode to open this page.
                onToggle = if (isCashierMode) App.pinComponent::disableCashierMode else turnOnCashierMode,
            ),
            onOpenViewingKey = { navigation.slideFromRight(MerchantViewingKeyPage(wallet)) },
            onSave = viewModel::onSave,
            onBack = navigation::removeLastOrNull,
        )
    }
}

@Serializable
data class MerchantSalesPage(val wallet: Wallet) : HSPage() {

    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val viewModel = viewModel<MerchantSalesViewModel>(factory = MerchantModule.SalesFactory(wallet))
        MerchantSalesScreen(
            viewModel = viewModel,
            onOpenInvoice = { navigation.slideFromRight(MerchantInvoicePage(wallet, it)) },
            onBack = navigation::removeLastOrNull,
            ownerAction = { action -> navigation.ownerAction(action) },
        )
    }
}

/**
 * Asks where to send a refund and opens the wallet's send screen with it filled in.
 *
 * @param address the one scanned off the customer's phone, if any.
 */
@Serializable
data class MerchantRefundPage(
    val wallet: Wallet,
    val invoiceId: String,
    val scope: InvoiceRefund.Scope,
    val address: String?,
) : HSPage() {

    @Composable
    override fun GetContent(navigation: HSNavigation) {
        val viewModel = viewModel<MerchantRefundViewModel>(
            factory = MerchantModule.RefundFactory(wallet, invoiceId, scope)
        )
        // While a cashier has the phone, the send screen asks for the owner's passcode on its
        // last step, where the owner sees the address and the amount.
        MerchantRefundScreen(
            viewModel = viewModel,
            navigation = navigation,
            token = wallet.token,
            initialAddress = address,
            onReady = { prefill ->
                navigation.slideFromRight(
                    SendV2Page(
                        wallet = wallet,
                        // Back to the invoice once it is sent.
                        sendEntryPointDestId = MerchantRefundPage::class,
                        purpose = SendV2Page.Purpose.Transfer(prefill),
                    )
                )
            },
        )
    }
}
