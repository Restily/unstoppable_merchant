package io.horizontalsystems.walletkit.modules.nav3

/** What an unlock in cashier mode does to the back stack. */
internal sealed interface CashierHomeStep {
    data object Push : CashierHomeStep
    data class DropAbove(val index: Int) : CashierHomeStep
    data object Stay : CashierHomeStep
}

/**
 * The cashier always starts on the home page: whatever the owner left open above it (a send
 * screen, the viewing key) is closed. The owner keeps their pages and only gets the home page back
 * when it is gone. Only the same page counts as home, not Merchant Mode of another wallet.
 */
internal fun cashierHomeStep(stack: List<Any>, home: Any, isCashierSession: Boolean): CashierHomeStep {
    val index = stack.indexOfLast { it == home }
    return when {
        index == -1 -> CashierHomeStep.Push
        isCashierSession && index < stack.lastIndex -> CashierHomeStep.DropAbove(index)
        else -> CashierHomeStep.Stay
    }
}
