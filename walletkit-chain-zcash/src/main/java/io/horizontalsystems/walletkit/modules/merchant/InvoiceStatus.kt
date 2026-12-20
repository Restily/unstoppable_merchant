package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord

/**
 * Where a sale stands. What has arrived always wins over the clock and over a cancellation:
 * money that came in must be shown, whatever happened to the invoice before it.
 */
sealed class InvoiceStatus {
    /**
     * Nothing has arrived yet. [secondsLeft] is the time left to pay; at 0 the code is gone,
     * but a payment sent in time can still show up (see [GRACE_SECONDS]).
     */
    data class Waiting(val secondsLeft: Long) : InvoiceStatus()

    /**
     * Less than the price has arrived.
     *
     * @param canPayRest whether the customer may still send the rest at the locked rate: not once the
     * time to pay is up, nor when the merchant has canceled the sale.
     */
    data class Underpaid(val missingZatoshi: Long, val canPayRest: Boolean = true) : InvoiceStatus()

    /** The price has been sent, but a part of it is in no block yet and could still be dropped. */
    data object Seen : InvoiceStatus()

    /**
     * The price is in the blockchain, or the part of it the merchant settled for.
     *
     * @param overpaidZatoshi what is above the price and was not sent back.
     * @param forgivenZatoshi what is missing from the price, accepted by the merchant.
     */
    data class Paid(
        val confirmations: Long,
        val overpaidZatoshi: Long = 0,
        val forgivenZatoshi: Long = 0,
    ) : InvoiceStatus()

    /**
     * The price is in a block, but a large sale waits for more blocks before it counts as paid:
     * until then a reorganization of the chain could still undo the payment.
     */
    data class Confirming(val confirmations: Long, val required: Int) : InvoiceStatus()

    /** The customer was sent the money back, so the price is not covered any more. */
    data object Refunded : InvoiceStatus()

    data object Expired : InvoiceStatus()
    data object Canceled : InvoiceStatus()

    companion object {
        /**
         * The customer has [MerchantInvoiceService.LIFETIME_SECONDS] to pay, and a payment sent
         * by then may take this much longer to reach the wallet: a block, and the wallet's scan.
         */
        const val GRACE_SECONDS = 5 * 60L

        /**
         * @param isSynced whether the wallet has scanned up to the chain tip. Until it has, a
         * payment may be there unseen, so the invoice is not given up on.
         */
        fun of(
            invoice: MerchantInvoiceRecord,
            now: Long,
            chainTip: Long?,
            isSynced: Boolean = true,
        ): InvoiceStatus = when {
            invoice.receivedZatoshi > 0 -> ofReceived(invoice, now, chainTip)
            invoice.canceledAt != null -> Canceled
            now >= invoice.closesAt && isSynced -> Expired
            else -> Waiting((invoice.expiresAt - now).coerceAtLeast(0))
        }

        private fun ofReceived(invoice: MerchantInvoiceRecord, now: Long, chainTip: Long?): InvoiceStatus {
            // The fee of a refund comes out of what is returned, so it is not missing from the price.
            val kept = invoice.receivedZatoshi - invoice.refundedZatoshi
            val missing = invoice.zatoshi - kept
            val isAccepted = invoice.acceptedZatoshi?.let { kept >= it } == true
            val confirmations = confirmations(invoice, chainTip).coerceAtLeast(1)
            return when {
                missing > 0 && invoice.refundedZatoshi > 0 && invoice.heldZatoshi <= InvoiceAmount.MIN_ZATOSHI -> Refunded
                missing > 0 && !isAccepted ->
                    Underpaid(missing, canPayRest = invoice.canceledAt == null && now < invoice.expiresAt)
                invoice.confirmedZatoshi < minOf(invoice.zatoshi, invoice.receivedZatoshi) -> Seen
                confirmations < invoice.requiredConfirmations -> Confirming(confirmations, invoice.requiredConfirmations)
                else -> Paid(
                    confirmations = confirmations,
                    overpaidZatoshi = (-missing - invoice.refundFeeZatoshi).coerceAtLeast(0),
                    forgivenZatoshi = missing.coerceAtLeast(0),
                )
            }
        }

        /**
         * Blocks on top of the newest payment of [invoice], 0 while none is in a block. A block that
         * holds the payment is one confirmation, even before the tip is known.
         */
        fun confirmations(invoice: MerchantInvoiceRecord, chainTip: Long?): Long {
            val minedHeight = invoice.minedHeight ?: return 0
            return if (chainTip == null) 1 else (chainTip - minedHeight + 1).coerceAtLeast(1)
        }
    }
}

/** What is left in the wallet of the money received for the invoice. */
val MerchantInvoiceRecord.heldZatoshi: Long
    get() = receivedZatoshi - refundedZatoshi - refundFeeZatoshi

/** When an invoice stops waiting: the time to pay, and the grace after it. */
val MerchantInvoiceRecord.closesAt: Long
    get() = expiresAt + InvoiceStatus.GRACE_SECONDS

/**
 * The payment came after the invoice was closed, so the locked rate no longer stood behind it
 * and the merchant has to decide whether to accept it.
 */
val MerchantInvoiceRecord.isPaidLate: Boolean
    get() {
        val paidAt = firstPaymentAt ?: return false
        return paidAt >= minOf(closesAt, canceledAt ?: Long.MAX_VALUE)
    }
