package io.horizontalsystems.walletkit.modules.merchant

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import io.horizontalsystems.walletkit.R
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.entities.Wallet
import io.horizontalsystems.walletkit.modules.merchant.ui.MerchantInvoiceActions
import io.horizontalsystems.walletkit.modules.merchant.ui.MerchantInvoiceScreen
import io.horizontalsystems.walletkit.modules.merchant.ui.MerchantRefundScreen
import io.horizontalsystems.walletkit.modules.merchant.ui.MerchantSalesScreen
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
        val isCashierMode by App.pinComponent.isCashierModeOnFlow.collectAsState()
        val turnOnCashierMode = navigation.ensurePinSet(R.string.CashierMode_PinRequired) {
            navigation.slideFromRight(SetCashierPinPage)
        }
        val turnOffCashierMode = navigation.authorizedAction { App.pinComponent.disableCashierMode() }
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
            onOpenViewingKey = { navigation.slideFromRight(MerchantViewingKeyPage(wallet)) },
            isCashierMode = isCashierMode,
            onToggleCashierMode = if (isCashierMode) turnOffCashierMode else turnOnCashierMode,
            onBack = navigation.ownerAction { navigation.removeLastOrNull() },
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
                onCancel = viewModel::onCancel,
                onAccept = navigation.ownerAction(viewModel::onAccept),
                onSelectTip = viewModel::onSelectTip,
                onRefund = { scope, scanned ->
                    val address = scanned ?: viewModel.uiState.invoice?.replyAddress
                    navigation.slideFromRight(MerchantRefundPage(wallet, invoiceId, scope, address))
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
 * @param address the one the customer left in the memo, if any.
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
        // While a cashier has the phone, the owner enters their passcode before the send screen,
        // where they check the amount and the address and send it themselves.
        var ready by remember { mutableStateOf<SendV2Page.Prefill?>(null) }
        val openSend = navigation.ownerAction {
            ready?.let { prefill ->
                navigation.slideFromRight(
                    SendV2Page(
                        wallet = wallet,
                        // Back to the invoice once it is sent.
                        sendEntryPointDestId = MerchantRefundPage::class,
                        purpose = SendV2Page.Purpose.Transfer(prefill),
                    )
                )
            }
        }
        MerchantRefundScreen(
            viewModel = viewModel,
            navigation = navigation,
            token = wallet.token,
            initialAddress = address,
            onReady = { prefill ->
                ready = prefill
                openSend()
            },
        )
    }
}
