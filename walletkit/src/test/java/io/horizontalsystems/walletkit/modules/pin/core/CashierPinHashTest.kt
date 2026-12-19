package io.horizontalsystems.walletkit.modules.pin.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CashierPinHashTest {

    @Test
    fun `the same passcode and salt give the same hash`() {
        assertEquals(CashierPinHash.of("123456", "aa"), CashierPinHash.of("123456", "aa"))
        assertEquals(64, CashierPinHash.of("123456", "aa").length)
    }

    @Test
    fun `another passcode or salt gives another hash`() {
        assertNotEquals(CashierPinHash.of("123456", "aa"), CashierPinHash.of("123457", "aa"))
        assertNotEquals(CashierPinHash.of("123456", "aa"), CashierPinHash.of("123456", "ab"))
    }

    @Test
    fun `each salt is new`() {
        assertEquals(32, CashierPinHash.newSalt().length)
        assertNotEquals(CashierPinHash.newSalt(), CashierPinHash.newSalt())
    }
}
