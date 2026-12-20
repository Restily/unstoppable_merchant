package io.horizontalsystems.walletkit

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Date
import javax.crypto.SecretKey

interface ICoreApp {
    var encryptionManager: IEncryptionManager
    var systemInfoManager: ISystemInfoManager
    var keyStoreManager: IKeyStoreManager
    var keyProvider: IKeyProvider
    var pinComponent: IPinComponent
    var pinSettingsStorage: IPinSettingsStorage
    var lockoutStorage: ILockoutStorage
    var thirdKeyboardStorage: IThirdKeyboard
    var instance: CoreApp
}

interface IEncryptionManager {
    fun encrypt(data: String): String
    fun decrypt(data: String): String
}

interface ISystemInfoManager {
    val appVersion: String
    val isSystemLockOff: Boolean
    val biometricAuthSupported: Boolean
    val deviceModel: String
    val osVersion: String
}

interface IPinComponent {
    var isBiometricAuthEnabled: Boolean
    val isBiometricAuthEnabledFlow: StateFlow<Boolean>
    val isPinSet: Boolean
    val isLockedFlow: StateFlow<Boolean>
    val isLocked: Boolean
    val pinSetFlow: SharedFlow<Unit>

    fun willEnterForeground()
    fun didEnterBackground()
    fun setPin(pin: String)
    fun setDuressPin(pin: String)
    fun disablePin()
    fun disableDuressPin()
    fun isDuressPinSet(): Boolean

    /** Opens the app with the owner's passcode, or Merchant Mode with the cashier's, see [isCashierSession]. */
    suspend fun unlock(pin: String): Boolean
    fun validateCurrentLevel(pin: String): Boolean
    fun onBiometricUnlock()
    fun initDefaultPinLevel()
    fun updateLastExitDateBeforeRestart()
    fun isUnique(pin: String, forDuress: Boolean): Boolean
    fun keepUnlocked()

    /**
     * Whether Merchant Mode is locked for a cashier: their passcode unlocks the app into Merchant
     * Mode, and leaving it takes the owner's passcode.
     */
    val isCashierModeOnFlow: StateFlow<Boolean>

    /** A cashier's passcode must not be one that already unlocks the wallet. */
    fun isCashierPinFree(pin: String): Boolean

    /** Turns cashier mode on and locks the app. */
    fun setCashierPin(pin: String)
    fun disableCashierMode()

    /** Whether the app was last unlocked with the cashier's passcode rather than the owner's. */
    val isCashierSession: Boolean

    /**
     * Makes a cashier's session the owner's, once the owner's passcode let it out of Merchant
     * Mode: from then on it ends when the app is left, as any owner's session in cashier mode.
     */
    fun takeOverAsOwner()

    /** Locks the app at once, as after the auto-lock time. */
    fun lockNow()
}

interface ILockoutStorage {
    var failedAttempts: Int?
    var lockoutUptime: Long?
}

interface IPinSettingsStorage {
    var biometricAuthEnabled: Boolean
    var pin: String?
}

interface IThirdKeyboard {
    var isThirdPartyKeyboardAllowed: Boolean
}

interface IKeyStoreManager {
    fun validateKeyStore()
    fun removeKey()
    fun resetApp(reason: String)
}

interface IKeyStoreCleaner {
    var encryptedSampleText: String?
    fun cleanApp()
}

interface IKeyProvider {
    fun getKey(): SecretKey
    fun getLegacyKey(): SecretKey?
}

interface ICurrentDateProvider {
    val currentDate: Date
}
