package io.horizontalsystems.walletkit.modules.nav3

import io.horizontalsystems.walletkit.modules.pin.ConfirmPinPage

/** What an unlock in cashier mode does to the back stack. */
internal sealed interface CashierHomeStep {
    data object Push : CashierHomeStep
    data class DropAbove(val index: Int) : CashierHomeStep
    data object Stay : CashierHomeStep
}

/**
 * Whoever unlocks comes back to the page that was open. For the cashier it has to be one above the
 * home page, and from the first page that is the owner's only (see [isOwnerOnly]) everything is
 * closed. The other pages above home are those the cashier opens alone: what they guard, they guard
 * for as long as cashier mode is on, whoever unlocked the app. Only the same page counts as home,
 * not Merchant Mode of another wallet.
 */
internal fun cashierHomeStep(stack: List<HSPage>, home: HSPage, isCashierSession: Boolean): CashierHomeStep {
    val index = stack.indexOfLast { it == home }
    val lastToKeep = index + stack.drop(index + 1).takeWhile { !it.isOwnerOnly }.size
    return when {
        index == -1 -> CashierHomeStep.Push
        isCashierSession && lastToKeep < stack.lastIndex -> CashierHomeStep.DropAbove(lastToKeep)
        else -> CashierHomeStep.Stay
    }
}

// A page opened with the owner's passcode stays open for whoever comes back to it, and the passcode
// screen keeps the digits already typed.
private val HSPage.isOwnerOnly: Boolean
    get() = requireAuthorization || this is ConfirmPinPage
