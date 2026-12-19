package io.horizontalsystems.walletkit.modules.nav3

import org.junit.Assert.assertEquals
import org.junit.Test

class CashierHomeStepTest {

    private data class Page(val name: String)

    private val main = Page("main")
    private val home = Page("sale of wallet A")
    private val send = Page("send")

    @Test
    fun `the cashier gets the home page when it is not in the stack`() {
        assertEquals(CashierHomeStep.Push, cashierHomeStep(listOf(main, send), home, isCashierSession = true))
    }

    @Test
    fun `the cashier never lands on a page the owner left above home`() {
        assertEquals(
            CashierHomeStep.DropAbove(1),
            cashierHomeStep(listOf(main, home, send), home, isCashierSession = true)
        )
    }

    @Test
    fun `the cashier on the home page stays there`() {
        assertEquals(CashierHomeStep.Stay, cashierHomeStep(listOf(main, home), home, isCashierSession = true))
    }

    @Test
    fun `the owner keeps the pages above home`() {
        assertEquals(CashierHomeStep.Stay, cashierHomeStep(listOf(main, home, send), home, isCashierSession = false))
    }

    @Test
    fun `merchant mode of another wallet is not home`() {
        val otherWallet = Page("sale of wallet B")
        assertEquals(
            CashierHomeStep.Push,
            cashierHomeStep(listOf(main, otherWallet), home, isCashierSession = true)
        )
    }
}
