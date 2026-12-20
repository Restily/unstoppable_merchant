package io.horizontalsystems.walletkit.modules.merchant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.core.adapters.zcash.IZcashRefundQuoteAdapter
import io.horizontalsystems.walletkit.core.adapters.zcash.ZcashAdapter
import io.horizontalsystems.walletkit.entities.Wallet
import io.horizontalsystems.walletkit.modules.merchant.rate.KztRateSource
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantRateRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import java.util.concurrent.ConcurrentHashMap

object MerchantModule {

    // Shared by the screens, so that the bank is not asked again for each sale.
    private val kztRateSource by lazy { KztRateSource() }
    private val paymentAlert by lazy { MerchantPaymentAlert(App.instance) }

    private val settings by lazy { MerchantSettingsStorage(App.preferences) }

    private val sharingScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val services = ConcurrentHashMap<String, MerchantInvoiceService>()

    // One for each account: several screens on the back stack look at the same invoices, and
    // each service would read the whole wallet and save what it found on its own.
    private fun service(wallet: Wallet) = services.getOrPut(wallet.account.id) {
        MerchantInvoiceService(
            accountId = wallet.account.id,
            dao = App.appDatabase.merchantInvoiceDao(),
            adapters = App.adapterManager.adaptersReadyFlow
                .map { }
                .onStart { emit(Unit) }
                .map { App.adapterManager.getAdapterForWallet<ZcashAdapter>(wallet)?.invoiceAdapter }
                .distinctUntilChanged(),
            safeThresholds = settings::safeThresholds,
            sharingScope = sharingScope,
        )
    }

    /** Lets go of a removed account's service, which holds on to its wallet. */
    fun forget(accountId: String) {
        services.remove(accountId)
    }

    @Suppress("UNCHECKED_CAST")
    class NewSaleFactory(private val wallet: Wallet) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T = NewSaleViewModel(
            service = service(wallet),
            rateRepository = MerchantRateRepository(App.marketKit, kztRateSource),
            settings = settings,
            appStates = App.backgroundManager.stateFlow,
            onPayment = paymentAlert::announce,
            isCashierMode = { App.pinComponent.isCashierModeOnFlow.value },
        ) as T
    }

    @Suppress("UNCHECKED_CAST")
    class SettingsFactory : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MerchantSettingsViewModel(settings) as T
    }

    @Suppress("UNCHECKED_CAST")
    class InvoiceFactory(private val wallet: Wallet, private val invoiceId: String) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MerchantInvoiceViewModel(service(wallet), invoiceId) as T
    }

    @Suppress("UNCHECKED_CAST")
    class RefundFactory(
        private val wallet: Wallet,
        private val invoiceId: String,
        private val scope: InvoiceRefund.Scope,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MerchantRefundViewModel(
            service = service(wallet),
            invoiceId = invoiceId,
            scope = scope,
            wallet = { App.adapterManager.getAdapterForWallet<IZcashRefundQuoteAdapter>(wallet) },
        ) as T
    }

    @Suppress("UNCHECKED_CAST")
    class SalesFactory(private val wallet: Wallet) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MerchantSalesViewModel(service(wallet)) as T
    }

    @Suppress("UNCHECKED_CAST")
    class SplitFactory(private val wallet: Wallet, private val splitId: String) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MerchantSplitViewModel(service(wallet), splitId) as T
    }

    @Suppress("UNCHECKED_CAST")
    class ViewingKeyFactory(private val wallet: Wallet) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            MerchantViewingKeyViewModel(wallet.account) as T
    }
}
