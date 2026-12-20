package io.horizontalsystems.pin

import android.content.Context
import android.text.format.DateFormat
import io.horizontalsystems.bankwallet.core.managers.InMemoryPreferences
import io.horizontalsystems.walletkit.CoreApp
import io.horizontalsystems.walletkit.CurrentDateProvider
import io.horizontalsystems.walletkit.ILockoutStorage
import io.horizontalsystems.walletkit.IPinSettingsStorage
import io.horizontalsystems.walletkit.ISystemInfoManager
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.core.BackgroundManager
import io.horizontalsystems.walletkit.core.managers.LocalStorageManager
import io.horizontalsystems.walletkit.core.managers.UserManager
import io.horizontalsystems.walletkit.modules.pin.PinComponent
import io.horizontalsystems.walletkit.modules.pin.core.CashierPin
import io.horizontalsystems.walletkit.modules.pin.core.CashierPinDao
import io.horizontalsystems.walletkit.modules.pin.core.CashierPinStorage
import io.horizontalsystems.walletkit.modules.pin.core.LockGate
import io.horizontalsystems.walletkit.modules.pin.core.LockoutManager
import io.horizontalsystems.walletkit.modules.pin.core.LockoutUntilDateFactory
import io.horizontalsystems.walletkit.modules.pin.core.OneTimeTimer
import io.horizontalsystems.walletkit.modules.pin.core.Pin
import io.horizontalsystems.walletkit.modules.pin.core.PinDao
import io.horizontalsystems.walletkit.modules.pin.core.PinDbStorage
import io.horizontalsystems.walletkit.modules.pin.core.UptimeProvider
import io.horizontalsystems.walletkit.modules.pin.unlock.PinConfirmViewModel
import io.horizontalsystems.walletkit.modules.pin.unlock.PinUnlockViewModel
import io.horizontalsystems.walletkit.modules.settings.security.autolock.AutoLockInterval
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito

/** What a cashier who has their own passcode can do about the owner's. */
@OptIn(ExperimentalCoroutinesApi::class)
class CashierModeTest {

    private val storage = LocalStorageManager(InMemoryPreferences())
    private val attempts = InMemoryLockoutStorage()
    private var uptime = 1_000_000L
    private val lockoutManager = LockoutManager(
        attempts,
        Mockito.mock(UptimeProvider::class.java).also { Mockito.`when`(it.uptime).thenAnswer { uptime } },
        LockoutUntilDateFactory(CurrentDateProvider()),
    )
    private val lockPrefs = InMemoryPreferences()
    private val pinDao = InMemoryPinDao()
    private val cashierPinDao = InMemoryCashierPinDao()
    private val pin = pinComponent()
    private val dateFormat = Mockito.mockStatic(DateFormat::class.java) {
        if (it.method.name == "getBestDateTimePattern") it.arguments[1] else false
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        // The view models ask it how to write the time a wait ends.
        CoreApp.instance = Mockito.mock(App::class.java)
        App.lockGate = Mockito.mock(LockGate::class.java)
        storage.autoLockInterval = AutoLockInterval.AFTER_1_HOUR
        runBlocking { pin.unlock(OWNER) }
        pin.setCashierPin(CASHIER)
    }

    @After
    fun tearDown() {
        dateFormat.close()
        Dispatchers.resetMain()
    }

    @Test
    fun turningCashierModeOn_locksTheApp() {
        assertTrue(pin.isLocked)
    }

    @Test
    fun ownerSession_endsWhenTheAppIsLeft() {
        runBlocking { pin.unlock(OWNER) }
        leaveAndReturn()

        assertTrue(pin.isLocked)
    }

    @Test
    fun cashierSession_followsTheAutoLockSetting() {
        runBlocking { pin.unlock(CASHIER) }
        leaveAndReturn()

        assertTrue(pin.isCashierSession)
        assertFalse(pin.isLocked)
    }

    @Test
    fun ownerTakingOverACashierSession_endsItWhenTheAppIsLeft() {
        runBlocking { pin.unlock(CASHIER) }
        // The owner's passcode let the session out of Merchant Mode.
        pin.takeOverAsOwner()
        leaveAndReturn()

        assertFalse(pin.isCashierSession)
        assertTrue(pin.isLocked)
    }

    @Test
    fun keepUnlockedLeftByTheCashier_doesNotHoldTheOwnersSessionOpen() {
        runBlocking { pin.unlock(CASHIER) }
        // The Share button under an invoice.
        pin.keepUnlocked()
        pin.didEnterBackground()
        pin.lockNow()

        runBlocking { pin.unlock(OWNER) }
        leaveAndReturn()

        assertTrue(pin.isLocked)
    }

    @Test
    fun keepUnlockedLeftBeforeTheAppWasClosed_doesNotHoldTheOwnersSessionOpen() {
        runBlocking { pin.unlock(CASHIER) }
        pin.keepUnlocked()
        pin.didEnterBackground()

        // The app is closed and started again: what was kept on disk is still there.
        val restarted = pinComponent()
        runBlocking { restarted.unlock(OWNER) }
        restarted.didEnterBackground()
        restarted.willEnterForeground()

        assertTrue(restarted.isLocked)
    }

    @Test
    fun keepUnlocked_stillCoversAShareSheetOfTheSameSession() {
        runBlocking { pin.unlock(OWNER) }
        pin.keepUnlocked()
        leaveAndReturn()

        assertFalse(pin.isLocked)
    }

    @Test
    fun cashierUnlock_doesNotClearGuessesAtTheOwnersPasscode() {
        repeat(4) { guessOwnerPasscode() }
        unlock(CASHIER)
        guessOwnerPasscode()

        assertEquals(5, attempts.failedAttempts)
        assertFalse("a guess is taken during the wait", confirm(OWNER))
        unlock(CASHIER)
        assertEquals("the cashier's passcode ends the wait", 5, attempts.failedAttempts)

        uptime += 5 * 60 * 1000
        assertTrue(confirm(OWNER))
        assertEquals(null, attempts.failedAttempts)
    }

    @Test
    fun ownerUnlock_clearsTheFailedAttempts() {
        repeat(4) { guessOwnerPasscode() }
        unlock(OWNER)

        assertEquals(null, attempts.failedAttempts)
    }

    private fun guessOwnerPasscode() = confirm("000000")

    private fun confirm(passcode: String): Boolean {
        val viewModel = PinConfirmViewModel(pin, lockoutManager, Mockito.mock(OneTimeTimer::class.java), storage)
        passcode.forEach { viewModel.onKeyClick(it.digitToInt()) }
        return viewModel.uiState.unlocked
    }

    private fun unlock(passcode: String) {
        val viewModel = PinUnlockViewModel(
            pin,
            lockoutManager,
            Mockito.mock(ISystemInfoManager::class.java),
            Mockito.mock(OneTimeTimer::class.java),
            storage,
        )
        passcode.forEach { viewModel.onKeyClick(it.digitToInt()) }
        // The passcode is checked on a coroutine of the view model.
        Thread.sleep(300)
    }

    private fun leaveAndReturn() {
        pin.didEnterBackground()
        pin.willEnterForeground()
    }

    private fun pinComponent(): PinComponent {
        val context = Mockito.mock(Context::class.java)
        Mockito.`when`(context.getSharedPreferences(anyString(), anyInt())).thenReturn(lockPrefs)
        val background = Mockito.mock(BackgroundManager::class.java)
        Mockito.`when`(background.stateFlow).thenReturn(MutableSharedFlow())
        val pins = PinDbStorage(pinDao).also { it.store(OWNER, 0) }
        return PinComponent(
            context = context,
            pinSettingsStorage = Mockito.mock(IPinSettingsStorage::class.java),
            userManager = Mockito.mock(UserManager::class.java),
            pinDbStorage = pins,
            cashierPins = CashierPinStorage(cashierPinDao),
            backgroundManager = background,
            localStorage = storage,
        )
    }

    private class InMemoryLockoutStorage : ILockoutStorage {
        override var failedAttempts: Int? = null
        override var lockoutUptime: Long? = null
    }

    private class InMemoryPinDao : PinDao {
        private val pins = mutableMapOf<Int, Pin>()
        override fun insert(pin: Pin) { pins[pin.level] = pin }
        override fun get(level: Int): Pin? = pins[level]
        override fun getAll(): List<Pin> = pins.values.toList()
        override fun getLastLevelPin(): Pin? = pins.maxByOrNull { it.key }?.value
        override fun deleteAllFromLevel(level: Int) { pins.keys.removeAll { it >= level } }
    }

    private class InMemoryCashierPinDao : CashierPinDao {
        private var pin: CashierPin? = null
        override fun insert(pin: CashierPin) { this.pin = pin }
        override fun get(): CashierPin? = pin
        override fun isSet(): Boolean = pin != null
        override fun clear() { pin = null }
    }

    private companion object {
        const val OWNER = "147258"
        const val CASHIER = "963852"
    }
}
