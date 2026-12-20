package io.horizontalsystems.walletkit.modules.pin.unlock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import io.horizontalsystems.walletkit.IPinComponent
import io.horizontalsystems.walletkit.ISystemInfoManager
import io.horizontalsystems.walletkit.core.ILocalStorage
import io.horizontalsystems.walletkit.core.ViewModelUiState
import io.horizontalsystems.walletkit.helpers.DateHelper
import io.horizontalsystems.walletkit.modules.pin.PinModule
import io.horizontalsystems.walletkit.modules.pin.core.ILockoutManager
import io.horizontalsystems.walletkit.modules.pin.core.LockoutState
import io.horizontalsystems.walletkit.modules.pin.core.OneTimeTimer
import io.horizontalsystems.walletkit.modules.pin.core.OneTimerDelegate
import io.horizontalsystems.walletkit.modules.pin.unlock.PinUnlockModule.PinUnlockViewState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class PinUnlockViewModel(
    private val pinComponent: IPinComponent,
    private val lockoutManager: ILockoutManager,
    private val systemInfoManager: ISystemInfoManager,
    private val timer: OneTimeTimer,
    private val localStorage: ILocalStorage,
) : ViewModelUiState<PinUnlockViewState>(), OneTimerDelegate {

    private var attemptsLeft: Int? = null

    var pinRandomized by mutableStateOf(localStorage.pinRandomized)
        private set

    private var enteredCount = 0
    private var biometricEnabled = biometricAllowed

    private var unlocked = false
    private var showShakeAnimation = false
    private var inputState: PinUnlockModule.InputState = PinUnlockModule.InputState.Enabled(attemptsLeft)

    init {
        viewModelScope.launch {
            combine(pinComponent.isBiometricAuthEnabledFlow, pinComponent.isCashierModeOnFlow) { _, _ -> }
                .collect {
                    biometricEnabled = biometricAllowed
                    emitState()
                }
        }
    }

    // Any fingerprint enrolled on a cashier's phone could be an employee's, and it would count as
    // the owner's: in cashier mode only a passcode unlocks.
    private val biometricAllowed
        get() = systemInfoManager.biometricAuthSupported &&
            pinComponent.isBiometricAuthEnabled &&
            !pinComponent.isCashierModeOnFlow.value

    override fun createState() = PinUnlockViewState(
        enteredCount = enteredCount,
        biometricEnabled = biometricEnabled,
        unlocked = unlocked,
        showShakeAnimation = showShakeAnimation,
        inputState = inputState
    )

    private var enteredPin = ""

    init {
        timer.delegate = this
        updateLockoutState()
    }

    override fun onFire() {
        updateLockoutState()
    }

    fun updatePinRandomized(random: Boolean) {
        localStorage.pinRandomized = random
        pinRandomized = random
    }

    fun onBiometricsUnlock() {
        pinComponent.onBiometricUnlock()
        lockoutManager.dropFailedAttempts()

        unlocked = true
        emitState()
    }

    fun onKeyClick(number: Int) {
        if (enteredPin.length < PinModule.PIN_COUNT) {

            enteredPin += number.toString()

            enteredCount = enteredPin.length
            emitState()

            if (enteredPin.length == PinModule.PIN_COUNT) {
                val pin = enteredPin
                viewModelScope.launch {
                    if (unlock(pin)) {
                        unlocked = true
                        emitState()
                    } else {
                        showShakeAnimation = true
                        emitState()

                        delay(500)
                        enteredPin = ""

                        enteredCount = enteredPin.length
                        showShakeAnimation = false
                        emitState()
                    }
                }
            }
        }
    }

    fun onDelete() {
        if (enteredPin.isNotEmpty()) {
            enteredPin = enteredPin.dropLast(1)

            enteredCount = enteredPin.length
            showShakeAnimation = false
            emitState()
        }
    }

    fun unlocked() {
        resetState()
        // The attempts a cashier's unlock leaves counted show again on the next lock.
        updateLockoutState()
    }

    fun onShakeAnimationFinish() {
        showShakeAnimation = false
        emitState()
    }

    private fun resetState() {
        attemptsLeft = null
        enteredPin = ""

        unlocked = false
        enteredCount = 0
        showShakeAnimation = false
        inputState = PinUnlockModule.InputState.Enabled(attemptsLeft)
        emitState()
    }

    private fun updateLockoutState() {
        when (val state = lockoutManager.currentState) {
            is LockoutState.Unlocked -> {
                attemptsLeft = state.attemptsLeft
                inputState = PinUnlockModule.InputState.Enabled(attemptsLeft)
                emitState()
            }

            is LockoutState.Locked -> {
                timer.schedule(state.until)

                inputState = PinUnlockModule.InputState.Locked(
                    until = DateHelper.getOnlyTime(state.until)
                )
                emitState()
            }
        }
    }

    private suspend fun unlock(pin: String): Boolean {
        // The keypad may have been drawn before the last attempts, made on a page that asks for the
        // owner's passcode: while they cost a wait, not even a right passcode is taken.
        val mustWait = lockoutManager.currentState is LockoutState.Locked
        val isUnlocked = !mustWait && pinComponent.unlock(pin)
        when {
            mustWait -> updateLockoutState()
            !isUnlocked -> {
                lockoutManager.didFailUnlock()
                updateLockoutState()
            }
            pinComponent.isCashierSession -> lockoutManager.onCashierUnlock()
            else -> lockoutManager.dropFailedAttempts()
        }
        return isUnlocked
    }
}
