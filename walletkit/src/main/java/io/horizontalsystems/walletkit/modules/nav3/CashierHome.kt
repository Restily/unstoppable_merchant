package io.horizontalsystems.walletkit.modules.nav3

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import io.horizontalsystems.walletkit.core.App
import io.horizontalsystems.walletkit.core.chain.ChainRegistry
import io.horizontalsystems.designkit.theme.ComposeAppTheme

internal suspend fun openCashierHome(navigation: HSNavigation) {
    val page = ChainRegistry.all.firstNotNullOfOrNull { it.cashierHomePage() }
    if (page == null) {
        // Nowhere to keep the cashier, so the cashier's passcode opens nothing.
        if (App.pinComponent.isCashierSession) App.pinComponent.lockNow()
        return
    }
    when (val step = cashierHomeStep(navigation.backStack, page, App.pinComponent.isCashierSession)) {
        CashierHomeStep.Push -> {
            // The owner's pages do not stay under the cashier's: a page of the same kind opened
            // later shares their view models, so a refund would show a send the owner left unfinished.
            if (App.pinComponent.isCashierSession) {
                while (navigation.backStack.size > 1) navigation.backStack.removeAt(navigation.backStack.lastIndex)
            }
            navigation.slideFromRight(page)
        }
        is CashierHomeStep.DropAbove -> repeat(navigation.backStack.lastIndex - step.index) {
            navigation.backStack.removeAt(navigation.backStack.lastIndex)
        }
        CashierHomeStep.Stay -> Unit
    }
}

/**
 * Takes the phone to a page the cashier may see after each unlock with the cashier's passcode (the
 * one they left, or their home page, see [cashierHomeStep]), and says whether the pages must stay
 * covered until it is there. The owner's passcode opens the wallet as usual. Outside cashier mode, [onUnlock] runs on each unlock and when cashier mode is
 * turned off.
 */
@Composable
internal fun cashierHomePending(isLocked: Boolean, navigation: HSNavigation, onUnlock: () -> Unit): Boolean {
    val isCashierMode by App.pinComponent.isCashierModeOnFlow.collectAsState()
    val currentOnUnlock by rememberUpdatedState(onUnlock)
    // Saved, so that a rotation or a theme change is not taken for an unlock. A new activity
    // counts as one: its back stack starts again from the main page.
    var wasLocked by rememberSaveable { mutableStateOf(true) }
    var pending by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(isLocked, isCashierMode) {
        val justUnlocked = wasLocked && !isLocked
        wasLocked = isLocked
        when {
            isLocked -> Unit
            isCashierMode -> if (justUnlocked && App.pinComponent.isCashierSession) pending = true
            else -> currentOnUnlock()
        }
    }
    LaunchedEffect(pending, isLocked) {
        if (pending && !isLocked) {
            openCashierHome(navigation)
            pending = false
        }
    }
    // Until the effect above has run, the frame right after an unlock is covered too.
    val justUnlocked = wasLocked && isCashierMode && App.pinComponent.isCashierSession
    return (pending || justUnlocked) && !isLocked
}

/** Hides the pages and takes every touch and back press while the cashier's page is on its way. */
@Composable
internal fun CashierCover(modifier: Modifier = Modifier) {
    BackHandler {}
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ComposeAppTheme.colors.tyler)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent().changes.forEach { it.consume() }
                    }
                }
            }
    )
}
