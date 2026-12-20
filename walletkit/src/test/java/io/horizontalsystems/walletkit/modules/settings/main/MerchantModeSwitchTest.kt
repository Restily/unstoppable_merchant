package io.horizontalsystems.walletkit.modules.settings.main

import io.horizontalsystems.walletkit.entities.Account
import io.horizontalsystems.walletkit.entities.AccountOrigin
import io.horizontalsystems.walletkit.entities.AccountType
import org.junit.Assert.assertEquals
import org.junit.Test

class MerchantModeSwitchTest {

    private val wallet = account("wallet", AccountType.Mnemonic(List(12) { "abandon" }, ""))
    private val watch = account("watch", AccountType.ZcashViewingKey("uview1", birthdayHeight = 0))

    @Test
    fun walletWithKeys_canTurnTheModeOnAndOff() {
        listOf(false, true).forEach { isOn ->
            assertEquals(
                MerchantModeSwitch(isOn, isEnabled = true, isWatchWallet = false),
                MerchantModeSwitch.create(isOn, wallet, listOf(wallet, watch)),
            )
        }
    }

    @Test
    fun watchWallet_isDisabledAndSaysWhy() {
        listOf(false, true).forEach { isOn ->
            assertEquals(
                MerchantModeSwitch(isOn, isEnabled = false, isWatchWallet = true),
                MerchantModeSwitch.create(isOn, watch, listOf(wallet, watch)),
            )
        }
    }

    @Test
    fun onlyWatchWalletsLeft_modeCanBeTurnedOffButNotOn() {
        assertEquals(true, MerchantModeSwitch.create(true, watch, listOf(watch)).isEnabled)
        assertEquals(false, MerchantModeSwitch.create(false, watch, listOf(watch)).isEnabled)
    }

    @Test
    fun noWallet_canTurnTheModeOn() {
        assertEquals(
            MerchantModeSwitch(isOn = false, isEnabled = true, isWatchWallet = false),
            MerchantModeSwitch.create(false, null, emptyList()),
        )
    }

    private fun account(id: String, type: AccountType) = Account(id, id, type, AccountOrigin.Restored, 0)
}
