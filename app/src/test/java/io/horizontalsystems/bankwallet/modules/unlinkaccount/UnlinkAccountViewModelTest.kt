package io.horizontalsystems.bankwallet.modules.unlinkaccount

import io.horizontalsystems.walletkit.core.IAccountManager
import io.horizontalsystems.walletkit.entities.Account
import io.horizontalsystems.walletkit.modules.unlinkaccount.ConfirmationType
import io.horizontalsystems.walletkit.modules.unlinkaccount.UnlinkAccountViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito

class UnlinkAccountViewModelTest {

    @Test
    fun walletWithSales_isDeletedOnlyOnceTheirLossIsConfirmed() {
        val viewModel = viewModel(hasSales = true)
        assertEquals(ConfirmationType.ConfirmationSales, viewModel.confirmations.last().confirmationType)

        viewModel.confirmations.dropLast(1).forEach(viewModel::toggleConfirm)
        assertFalse(viewModel.unlinkEnabled)

        viewModel.toggleConfirm(viewModel.confirmations.last())
        assertTrue(viewModel.unlinkEnabled)
    }

    @Test
    fun walletWithoutSales_saysNothingOfThem() {
        val types = viewModel(hasSales = false).confirmations.map { it.confirmationType }

        assertFalse(ConfirmationType.ConfirmationSales in types)
    }

    private fun viewModel(hasSales: Boolean): UnlinkAccountViewModel {
        val account = Mockito.mock(Account::class.java)
        Mockito.`when`(account.name).thenReturn("Shop")
        return UnlinkAccountViewModel(account, Mockito.mock(IAccountManager::class.java), hasSales)
    }
}
