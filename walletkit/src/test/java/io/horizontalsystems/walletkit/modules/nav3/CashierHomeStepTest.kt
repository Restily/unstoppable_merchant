package io.horizontalsystems.walletkit.modules.nav3

import androidx.compose.runtime.Composable
import io.horizontalsystems.walletkit.modules.pin.ConfirmPinPage
import org.junit.Assert.assertEquals
import org.junit.Test

class CashierHomeStepTest {

    private class Page(ownerOnly: Boolean = false) : HSPage(requireAuthorization = ownerOnly) {
        @Composable
        override fun GetContent(navigation: HSNavigation) = Unit
    }

    private val main = Page()
    private val home = Page()
    private val sales = Page()
    private val invoice = Page()
    private val settings = Page(ownerOnly = true)
    private val settingsSubpage = Page()

    private fun step(vararg stack: HSPage, isCashierSession: Boolean = true) =
        cashierHomeStep(stack.toList(), home, isCashierSession)

    @Test
    fun `the cashier gets the home page when it is not in the stack`() {
        assertEquals(CashierHomeStep.Push, step(main, invoice))
    }

    @Test
    fun `the cashier comes back to the page that was open`() {
        assertEquals(CashierHomeStep.Stay, step(main, home))
        assertEquals(CashierHomeStep.Stay, step(main, home, sales, invoice))
    }

    @Test
    fun `the cashier never lands on a page opened with the owner's passcode`() {
        assertEquals(CashierHomeStep.DropAbove(1), step(main, home, settings))
        assertEquals(CashierHomeStep.DropAbove(2), step(main, home, sales, settings))
    }

    @Test
    fun `what was opened from the owner's page is closed with it`() {
        assertEquals(CashierHomeStep.DropAbove(1), step(main, home, settings, settingsSubpage))
    }

    @Test
    fun `the cashier comes back to the page under the passcode screen`() {
        assertEquals(CashierHomeStep.DropAbove(2), step(main, home, invoice, ConfirmPinPage))
    }

    @Test
    fun `the owner comes back to the page that was open`() {
        assertEquals(CashierHomeStep.Stay, step(main, home, settings, isCashierSession = false))
        assertEquals(CashierHomeStep.Stay, step(main, home, invoice, ConfirmPinPage, isCashierSession = false))
    }

    @Test
    fun `merchant mode of another wallet is not home`() {
        val otherWallet = Page()
        assertEquals(CashierHomeStep.Push, step(main, otherWallet, invoice))
    }
}
