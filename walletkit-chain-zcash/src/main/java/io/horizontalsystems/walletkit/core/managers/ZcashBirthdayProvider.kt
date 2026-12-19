package io.horizontalsystems.walletkit.core.managers

import android.content.Context
import cash.z.ecc.android.sdk.model.BlockHeight
import io.horizontalsystems.walletkit.core.adapters.zcash.walletZcashNetwork
import kotlinx.coroutines.runBlocking

class ZcashBirthdayProvider(
    private val context: Context,
) {
    fun getLatestCheckpointBlockHeight(): Long {
        val walletBirthday = runBlocking {
            BlockHeight.ofLatestCheckpoint(context, walletZcashNetwork)
        }
        return walletBirthday.value
    }
}
