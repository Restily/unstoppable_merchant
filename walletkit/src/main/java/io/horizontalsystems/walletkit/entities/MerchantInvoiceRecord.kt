package io.horizontalsystems.walletkit.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import io.horizontalsystems.walletkit.core.storage.SecretString
import java.math.BigDecimal

/**
 * A sale of Merchant Mode: what the customer was asked to pay, and what has arrived for it.
 *
 * [address] and [note] say who was paid for what, so they are stored encrypted with the device
 * keystore. The price is kept next to the rate it was converted at, because the rate is locked
 * when the invoice is made and cannot be looked up again.
 *
 * Times are in seconds, amounts of ZEC in zatoshi.
 */
@Entity(indices = [Index("accountId")])
data class MerchantInvoiceRecord(
    @PrimaryKey val id: String,
    val accountId: String,
    /** The code in the payment memo that names this invoice. */
    val reference: String,
    val address: SecretString?,
    val note: SecretString?,
    /** What the customer is asked for: the price, and the tip they chose ([tipZatoshi]). */
    val zatoshi: Long,
    val fiatCode: String,
    val fiatAmount: BigDecimal,
    val rate: BigDecimal,
    val rateIsManual: Boolean,
    val createdAt: Long,
    val expiresAt: Long,
    val canceledAt: Long? = null,
    /** Everything seen for this invoice, payments still in the mempool included. */
    val receivedZatoshi: Long = 0,
    /** The part of [receivedZatoshi] that is in a block. */
    val confirmedZatoshi: Long = 0,
    val firstPaymentAt: Long? = null,
    /** Height of the newest block that holds a payment of this invoice. */
    val minedHeight: Long? = null,
    val txIds: String = "",
    /** When the merchant settled for less than the price. */
    val acceptedAt: Long? = null,
    /** What the merchant settled for then: less than this is an underpayment again. */
    val acceptedZatoshi: Long? = null,
    /** What the customer was sent back, without the fee. */
    @ColumnInfo(defaultValue = "0") val refundedZatoshi: Long = 0,
    @ColumnInfo(defaultValue = "0") val refundFeeZatoshi: Long = 0,
    @ColumnInfo(defaultValue = "") val refundTxIds: String = "",
    /** Shared by the invoices of a sale split among several people; null for a sale paid by one. */
    val splitId: String? = null,
    /** Which part of the split this is, from 1, out of [splitCount]. */
    @ColumnInfo(defaultValue = "1") val splitIndex: Int = 1,
    @ColumnInfo(defaultValue = "1") val splitCount: Int = 1,
    /** The tip the customer chose, in percent of the price; its ZEC is in [zatoshi] too. */
    @ColumnInfo(defaultValue = "0") val tipPercent: Int = 0,
    @ColumnInfo(defaultValue = "0") val tipZatoshi: Long = 0,
    /**
     * When each transaction paying this invoice was first seen, as `txId:seconds` pairs. Kept
     * when the wallet loses sight of a transaction, so that [firstPaymentAt] does not move.
     */
    @ColumnInfo(defaultValue = "") val paymentsSeenAt: String = "",
    /** Blocks the payment must be under before the sale counts as paid, set when it is made. */
    @ColumnInfo(defaultValue = "1") val requiredConfirmations: Int = 1,
)
