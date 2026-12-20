package io.horizontalsystems.walletkit.modules.merchant.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester

/**
 * Opens the keyboard on a field by itself, once, so that a cashier types without tapping first.
 *
 * @param isReady when false, the keyboard waits, so as not to cover a notice on the screen.
 */
@Composable
internal fun rememberFocusOnOpen(isReady: Boolean = true): FocusRequester {
    val focusRequester = remember { FocusRequester() }
    var isDone by remember { mutableStateOf(false) }
    LaunchedEffect(isReady) {
        if (isReady && !isDone) {
            isDone = true
            focusRequester.requestFocus()
        }
    }
    return focusRequester
}
