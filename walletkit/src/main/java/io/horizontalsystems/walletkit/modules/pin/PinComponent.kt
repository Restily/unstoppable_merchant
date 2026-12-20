package io.horizontalsystems.walletkit.modules.pin

import android.content.Context
import io.horizontalsystems.walletkit.IPinComponent
import io.horizontalsystems.walletkit.IPinSettingsStorage
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.core.BackgroundManager
import io.horizontalsystems.walletkit.core.BackgroundManagerState
import io.horizontalsystems.walletkit.core.ILocalStorage
import io.horizontalsystems.walletkit.core.managers.UserManager
import io.horizontalsystems.walletkit.modules.pin.core.AppLockManager
import io.horizontalsystems.walletkit.modules.pin.core.CashierPinStorage
import io.horizontalsystems.walletkit.modules.pin.core.PinDbStorage
import io.horizontalsystems.walletkit.modules.pin.core.PinManager
import io.horizontalsystems.walletkit.modules.settings.security.autolock.AutoLockInterval
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PinComponent(
    private val context: Context,
    private val pinSettingsStorage: IPinSettingsStorage,
    private val userManager: UserManager,
    private val pinDbStorage: PinDbStorage,
    private val cashierPins: CashierPinStorage,
    private val backgroundManager: BackgroundManager,
    private val localStorage: ILocalStorage
) : IPinComponent {

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val pinManager: PinManager by lazy {
        PinManager(pinDbStorage)
    }

    private val lockManager: AppLockManager by lazy {
        AppLockManager(context, pinManager, ::autoLockInterval)
    }

    private val _isCashierModeOnFlow = MutableStateFlow(cashierPins.isSet)

    override var isCashierSession = false
        private set

    init {
        // Where the cashier's passcode was kept before, as a hash that could be guessed offline.
        context.deleteSharedPreferences("cashier_pin_prefs")
        observeBackgroundState()
    }

    // With cashier mode on, a phone the owner unlocked may be in the cashier's hands a moment later,
    // so the owner's session ends as soon as the app is left.
    private fun autoLockInterval(): AutoLockInterval =
        if (_isCashierModeOnFlow.value && !isCashierSession) AutoLockInterval.IMMEDIATE else localStorage.autoLockInterval

    private fun observeBackgroundState() {
        scope.launch {
            backgroundManager.stateFlow.collect { state ->
                when (state) {
                    BackgroundManagerState.EnterForeground -> {
                        willEnterForeground()
                    }
                    BackgroundManagerState.EnterBackground -> {
                        didEnterBackground()
                    }
                }
            }
        }
    }

    // Expose lock state
    override val isLockedFlow: StateFlow<Boolean>
        get() = lockManager.isLockedFlow

    override val isLocked: Boolean
        get() = lockManager.isLocked

    // PIN set observable
    override val pinSetFlow: SharedFlow<Unit>
        get() = pinManager.pinSetFlow

    override val isPinSet: Boolean
        get() = pinManager.isPinSet

    // Biometric settings
    override var isBiometricAuthEnabled: Boolean
        get() = pinSettingsStorage.biometricAuthEnabled
        set(value) {
            pinSettingsStorage.biometricAuthEnabled = value
            isBiometricAuthEnabledFlow.update { value }
        }

    override val isBiometricAuthEnabledFlow = MutableStateFlow(isBiometricAuthEnabled)

    // PIN validation
    override fun isUnique(pin: String, forDuress: Boolean): Boolean {
        // The cashier's passcode would open the cashier's unlock instead of this level.
        if (_isCashierModeOnFlow.value && cashierPins.matches(pin)) return false
        val level = if (forDuress) {
            userManager.getUserLevel() + 1
        } else {
            userManager.getUserLevel()
        }
        return pinManager.isUnique(pin, level)
    }

    override fun validateCurrentLevel(pin: String): Boolean {
        val pinLevel = pinManager.getPinLevelSync(pin) ?: return false
        return pinLevel == userManager.getUserLevel()
    }

    override fun isDuressPinSet(): Boolean {
        return pinManager.isPinSetForLevel(userManager.getUserLevel() + 1)
    }

    // PIN management
    override fun setPin(pin: String) {
        scope.launch {
            if (lockManager.isLocked) {
                lockManager.unlock()
            }
            pinManager.store(pin, userManager.getUserLevel())
        }
    }

    override fun setDuressPin(pin: String) {
        scope.launch {
            pinManager.store(pin, userManager.getUserLevel() + 1)
        }
    }

    override fun disablePin() {
        // Without the owner's passcode nothing could keep the cashier in Merchant Mode.
        disableCashierMode()
        scope.launch {
            pinManager.disablePin(userManager.getUserLevel())
            userManager.disallowAccountsForDuress()
        }
    }

    override fun disableDuressPin() {
        scope.launch {
            pinManager.disableDuressPin(userManager.getUserLevel() + 1)
            userManager.disallowAccountsForDuress()
        }
    }

    // Unlock operations
    override suspend fun unlock(pin: String): Boolean {
        val pinLevel = pinManager.getPinLevelSync(pin) ?: return unlockAsCashier(pin)

        isCashierSession = false
        lockManager.unlock()
        userManager.setUserLevel(pinLevel)

        return true
    }

    // The cashier's passcode opens the owner's wallets, but only Merchant Mode is reachable: the
    // navigation takes the cashier there and keeps them there (see Nav3).
    private suspend fun unlockAsCashier(pin: String): Boolean {
        val isCashierPin = _isCashierModeOnFlow.value && withContext(Dispatchers.IO) { cashierPins.matches(pin) }
        if (!isCashierPin) return false
        // A wallet action asked for while locked is not the cashier's to finish.
        App.lockGate.cancelUnlockRequest()
        isCashierSession = true
        lockManager.unlock()
        userManager.setUserLevel(cashierPins.ownerLevel)
        return true
    }

    override val isCashierModeOnFlow: StateFlow<Boolean>
        get() = _isCashierModeOnFlow

    override fun isCashierPinFree(pin: String): Boolean = pinManager.getPinLevelSync(pin) == null

    override fun setCashierPin(pin: String) {
        // Without the owner's passcode nothing could keep the cashier in Merchant Mode.
        check(isPinSet) { "Cashier mode needs the owner's passcode first" }
        cashierPins.store(pin, userManager.getUserLevel())
        _isCashierModeOnFlow.value = true
        // The phone is about to be handed over: whoever takes it starts with a passcode.
        lockManager.lock()
    }

    override fun disableCashierMode() {
        isCashierSession = false
        cashierPins.clear()
        _isCashierModeOnFlow.value = false
    }

    override fun takeOverAsOwner() {
        isCashierSession = false
    }

    override fun lockNow() {
        lockManager.lock()
    }

    override fun onBiometricUnlock() {
        isCashierSession = false
        lockManager.unlock()
        userManager.setUserLevel(pinManager.getPinLevelLast())
    }

    override fun initDefaultPinLevel() {
        userManager.setUserLevel(pinManager.getPinLevelLast())
    }

    // Lifecycle methods
    override fun willEnterForeground() {
        lockManager.onAppForeground()
    }

    override fun didEnterBackground() {
        lockManager.onAppBackground()
    }

    override fun updateLastExitDateBeforeRestart() {
        lockManager.updateLastExitDate()
    }

    override fun keepUnlocked() {
        lockManager.setKeepUnlocked()
    }

    // Cleanup
    fun dispose() {
        scope.cancel()
    }
}