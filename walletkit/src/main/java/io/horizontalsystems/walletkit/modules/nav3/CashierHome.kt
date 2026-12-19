package io.horizontalsystems.walletkit.modules.nav3

import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.core.chain.ChainRegistry

// Puts the cashier's page on top unless it is already in the stack, where a page above it (an
// invoice) is part of the cashier's work.
internal suspend fun openCashierHome(navigation: HSNavigation) {
    val page = ChainRegistry.all.firstNotNullOfOrNull { it.cashierHomePage() }
    if (page == null) {
        // Nowhere to keep the cashier, so the cashier's passcode opens nothing.
        if (App.pinComponent.isCashierSession) App.pinComponent.lockNow()
        return
    }
    if (navigation.backStack.none { it::class == page::class }) {
        navigation.slideFromRight(page)
    }
}
