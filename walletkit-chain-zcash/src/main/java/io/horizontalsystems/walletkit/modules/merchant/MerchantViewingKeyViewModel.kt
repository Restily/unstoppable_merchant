package io.horizontalsystems.walletkit.modules.merchant

import androidx.lifecycle.viewModelScope
import io.horizontalsystems.walletkit.chain.zcash.zcashViewingKey
import io.horizontalsystems.walletkit.core.ViewModelUiState
import io.horizontalsystems.walletkit.entities.Account
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/** The key a merchant hands to their accountant: it shows the payments, but cannot spend them. */
class MerchantViewingKeyViewModel(private val account: Account) : ViewModelUiState<MerchantViewingKeyUiState>() {

    private var key: String? = null
    private var isRevealed = false

    init {
        viewModelScope.launch {
            key = try {
                withContext(Dispatchers.IO) { zcashViewingKey(account) }
            } catch (e: CancellationException) {
                throw e
            } catch (expected: Exception) {
                Timber.w(expected, "Viewing key was not derived")
                null
            }
            emitState()
        }
    }

    override fun createState() = MerchantViewingKeyUiState(key = key, isRevealed = isRevealed)

    // Hidden until asked for, so that a glance at the screen does not give it away.
    fun onReveal() {
        isRevealed = true
        emitState()
    }
}

/** [key] is null until it is derived, or when the account has none. */
data class MerchantViewingKeyUiState(val key: String?, val isRevealed: Boolean)
