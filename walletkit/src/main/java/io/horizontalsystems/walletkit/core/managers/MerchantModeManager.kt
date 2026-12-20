package io.horizontalsystems.walletkit.core.managers

import io.horizontalsystems.walletkit.IPinComponent
import io.horizontalsystems.walletkit.core.ILocalStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The switch of Merchant Mode in Settings, off until the user turns it on. Everything the mode
 * adds or changes in the wallet hangs on it: the way in on the Zcash page, the passcode a wallet
 * cannot be without, and the balance and the Markets tab hidden by default.
 *
 * Sales are kept while it is off.
 */
class MerchantModeManager(
    private val localStorage: ILocalStorage,
    private val pinComponent: IPinComponent,
    private val balanceHiddenManager: BalanceHiddenManager,
) {
    private val _isOnFlow = MutableStateFlow(localStorage.merchantModeEnabled)
    val isOnFlow: StateFlow<Boolean> = _isOnFlow.asStateFlow()

    init {
        // Cashier mode is part of Merchant Mode. A phone where it was on before this switch
        // existed must stay locked for the cashier.
        if (!_isOnFlow.value && pinComponent.isCashierModeOnFlow.value) turnOn()
    }

    fun turnOn() {
        localStorage.merchantModeEnabled = true
        balanceHiddenManager.hideBalance()
        _isOnFlow.value = true
    }

    /** Also ends cashier mode: its passcode would have no page left to open. */
    fun turnOff() {
        pinComponent.disableCashierMode()
        localStorage.merchantModeEnabled = false
        _isOnFlow.value = false
    }
}
