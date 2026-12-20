package io.horizontalsystems.bankwallet.core.managers

import android.content.SharedPreferences
import io.horizontalsystems.walletkit.IPinComponent
import io.horizontalsystems.walletkit.core.BackgroundManager
import io.horizontalsystems.walletkit.core.managers.BalanceHiddenManager
import io.horizontalsystems.walletkit.core.managers.LocalStorageManager
import io.horizontalsystems.walletkit.core.managers.MerchantModeManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito

class MerchantModeManagerTest {

    private val preferences = InMemoryPreferences()
    private val storage = LocalStorageManager(preferences)
    private val cashierMode = MutableStateFlow(false)
    private val pinComponent = Mockito.mock(IPinComponent::class.java).also { pin ->
        Mockito.`when`(pin.isCashierModeOnFlow).thenReturn(cashierMode)
        Mockito.doAnswer { cashierMode.value = false }.`when`(pin).disableCashierMode()
    }
    private val backgroundManager = Mockito.mock(BackgroundManager::class.java).also {
        Mockito.`when`(it.stateFlow).thenReturn(MutableSharedFlow())
    }

    @Test
    fun offByDefault_walletIsLeftAsItWas() {
        val manager = manager()

        assertFalse(manager.isOnFlow.value)
        assertFalse(storage.balanceHidden)
        assertFalse(storage.balanceAutoHideEnabled)
        assertTrue(storage.marketsTabEnabled)
    }

    @Test
    fun turnOn_hidesBalanceAndMarketsTabAtOnce() {
        val balance = balanceHiddenManager()
        val manager = MerchantModeManager(storage, pinComponent, balance)

        manager.turnOn()

        assertTrue(manager.isOnFlow.value)
        assertTrue(balance.balanceHiddenFlow.value)
        assertTrue(balance.balanceAutoHidden)
        assertFalse(storage.marketsTabEnabledFlow.value)
    }

    @Test
    fun turnOn_keepsWhatTheUserSet() {
        storage.marketsTabEnabled = true
        storage.balanceAutoHideEnabled = false

        manager().turnOn()

        assertTrue(storage.marketsTabEnabledFlow.value)
        assertFalse(storage.balanceAutoHideEnabled)
    }

    @Test
    fun turnOff_endsCashierModeAndRestoresDefaults() {
        val manager = manager().apply { turnOn() }
        cashierMode.value = true

        manager.turnOff()

        assertFalse(manager.isOnFlow.value)
        assertFalse(cashierMode.value)
        assertFalse(storage.balanceAutoHideEnabled)
        assertTrue(storage.marketsTabEnabledFlow.value)
    }

    @Test
    fun staysOnAfterRestart() {
        manager().turnOn()

        assertEquals(true, manager(LocalStorageManager(preferences)).isOnFlow.value)
    }

    @Test
    fun phoneAlreadyInCashierMode_startsTurnedOn() {
        cashierMode.value = true

        assertTrue(manager().isOnFlow.value)
        assertTrue(cashierMode.value)
        assertTrue(storage.merchantModeEnabled)
    }

    private fun manager(storage: LocalStorageManager = this.storage) =
        MerchantModeManager(storage, pinComponent, balanceHiddenManager(storage))

    private fun balanceHiddenManager(storage: LocalStorageManager = this.storage) =
        BalanceHiddenManager(storage, backgroundManager)

    private class InMemoryPreferences : SharedPreferences {
        private val values = mutableMapOf<String, Any?>()

        override fun getAll(): Map<String, *> = values
        override fun contains(key: String) = key in values
        override fun getBoolean(key: String, defValue: Boolean) = values[key] as Boolean? ?: defValue
        override fun getInt(key: String, defValue: Int) = values[key] as Int? ?: defValue
        override fun getLong(key: String, defValue: Long) = values[key] as Long? ?: defValue
        override fun getFloat(key: String, defValue: Float) = values[key] as Float? ?: defValue
        override fun getString(key: String, defValue: String?) = values[key] as String? ?: defValue

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String, defValues: Set<String>?) = values[key] as Set<String>? ?: defValues
        override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

        override fun edit() = object : SharedPreferences.Editor {
            private fun put(key: String, value: Any?) = apply { values[key] = value }

            override fun putBoolean(key: String, value: Boolean) = put(key, value)
            override fun putInt(key: String, value: Int) = put(key, value)
            override fun putLong(key: String, value: Long) = put(key, value)
            override fun putFloat(key: String, value: Float) = put(key, value)
            override fun putString(key: String, value: String?) = put(key, value)
            override fun putStringSet(key: String, value: Set<String>?) = put(key, value)
            override fun remove(key: String) = apply { values.remove(key) }
            override fun clear() = apply { values.clear() }
            override fun commit() = true
            override fun apply() = Unit
        }
    }
}
