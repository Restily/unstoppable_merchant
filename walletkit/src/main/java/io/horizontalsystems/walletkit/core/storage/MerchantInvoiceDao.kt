package io.horizontalsystems.walletkit.core.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord
import kotlinx.coroutines.flow.Flow

@Dao
interface MerchantInvoiceDao {

    // The parts of a split sale are saved together or not at all.
    @Insert
    suspend fun insertAll(records: List<MerchantInvoiceRecord>)

    @Query("SELECT * FROM MerchantInvoiceRecord WHERE accountId = :accountId ORDER BY createdAt DESC")
    fun observe(accountId: String): Flow<List<MerchantInvoiceRecord>>

    // Only the columns the wallet's transactions change, so that a decision made meanwhile is not
    // undone. In one statement, so that nobody reads a row with its payment but not its refund.
    @Query(
        "UPDATE MerchantInvoiceRecord SET receivedZatoshi = :receivedZatoshi, confirmedZatoshi = :confirmedZatoshi, " +
            "firstPaymentAt = :firstPaymentAt, minedHeight = :minedHeight, txIds = :txIds, " +
            "paymentsSeenAt = :paymentsSeenAt, refundedZatoshi = :refundedZatoshi, " +
            "refundFeeZatoshi = :refundFeeZatoshi, refundTxIds = :refundTxIds WHERE id = :id"
    )
    suspend fun updateTracked(
        id: String,
        receivedZatoshi: Long,
        confirmedZatoshi: Long,
        firstPaymentAt: Long?,
        minedHeight: Long?,
        txIds: String,
        paymentsSeenAt: String,
        refundedZatoshi: Long,
        refundFeeZatoshi: Long,
        refundTxIds: String,
    )

    // Only before anything has arrived: a tip changes what the customer is asked for.
    @Query(
        "UPDATE MerchantInvoiceRecord SET zatoshi = :zatoshi, tipPercent = :tipPercent, tipZatoshi = :tipZatoshi " +
            "WHERE id = :id AND receivedZatoshi = 0 AND canceledAt IS NULL"
    )
    suspend fun updateTip(id: String, zatoshi: Long, tipPercent: Int, tipZatoshi: Long)

    @Query("UPDATE MerchantInvoiceRecord SET acceptedAt = :acceptedAt, acceptedZatoshi = :zatoshi WHERE id = :id")
    suspend fun accept(id: String, acceptedAt: Long, zatoshi: Long)

    @Query("UPDATE MerchantInvoiceRecord SET canceledAt = :canceledAt WHERE id = :id AND canceledAt IS NULL")
    suspend fun cancel(id: String, canceledAt: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM MerchantInvoiceRecord WHERE accountId = :accountId)")
    fun hasInvoices(accountId: String): Boolean

    @Query("DELETE FROM MerchantInvoiceRecord WHERE accountId = :accountId")
    fun deleteByAccount(accountId: String)
}
