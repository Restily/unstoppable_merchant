package io.horizontalsystems.walletkit.core.adapters.zcash

import cash.z.ecc.android.sdk.model.Proposal
import java.math.BigDecimal

interface ISendZcashAdapter : IZcashRefundQuoteAdapter {
    suspend fun proposeTransfer(amount: BigDecimal, address: String, memo: String): Proposal
    suspend fun sendProposal(proposal: Proposal): String?
}
