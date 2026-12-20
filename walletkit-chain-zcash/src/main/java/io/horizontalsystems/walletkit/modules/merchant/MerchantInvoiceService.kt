package io.horizontalsystems.walletkit.modules.merchant

import androidx.compose.runtime.Immutable
import io.horizontalsystems.walletkit.core.AdapterState
import io.horizontalsystems.walletkit.core.adapters.zcash.IZcashInvoiceAdapter
import io.horizontalsystems.walletkit.core.adapters.zcash.ZcashPayments
import io.horizontalsystems.walletkit.core.storage.MerchantInvoiceDao
import io.horizontalsystems.walletkit.core.storage.SecretString
import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantRate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import java.math.BigDecimal
import java.util.UUID
import kotlinx.coroutines.flow.shareIn

/**
 * An invoice and where it stands now. Its record is never changed in place, only copied, so the
 * screens may skip a row whose invoice is equal to the last one.
 */
@Immutable
data class MerchantInvoice(
    val record: MerchantInvoiceRecord,
    val status: InvoiceStatus,
    /** Blocks on top of the newest payment, its own included; 0 while none is in a block. */
    val confirmations: Long = 0,
)

/**
 * The invoices of one wallet account.
 *
 * It keeps no state and runs nothing in the background: what an invoice was paid is worked out
 * from the wallet's own transactions whenever someone looks, so a payment that arrived while
 * the app was closed is found the next time a Merchant Mode screen opens.
 *
 * @param adapters the Zcash wallet's adapter, again each time the wallet is rebuilt.
 * @param now time in seconds.
 * @param sharingScope where the invoices are worked out once for everyone who looks at them; null
 * to work them out again for each.
 */
class MerchantInvoiceService(
    private val accountId: String,
    private val dao: MerchantInvoiceDao,
    private val adapters: Flow<IZcashInvoiceAdapter?>,
    private val now: () -> Long = { System.currentTimeMillis() / 1000 },
    private val safeThresholds: () -> Map<MerchantCurrency, BigDecimal> = { SafePayment.DEFAULT_THRESHOLDS },
    sharingScope: CoroutineScope? = null,
) {
    /** Whether a new address can be made, which takes a synced wallet. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val isReady: Flow<Boolean> = adapters
        .flatMapLatest { adapter ->
            adapter?.balanceStateUpdatedFlow?.onStart { emit(Unit) }?.map { adapter.isSynced } ?: flowOf(false)
        }
        .distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val wallet: Flow<WalletState> = adapters.flatMapLatest { adapter ->
        if (adapter == null) flowOf(WalletState(payments = null, isSynced = false, chainTip = null)) else states(adapter)
    }

    private val snapshots: Flow<Snapshot> =
        combine(tracked(), everySecond(now)) { tracked, time ->
            val invoices = tracked.records.map {
                val status = InvoiceStatus.of(it, time, tracked.chainTip, tracked.isSynced)
                MerchantInvoice(it, status, InvoiceStatus.confirmations(it, tracked.chainTip))
            }
            Snapshot(invoices, isChainTipKnown = tracked.chainTip != null)
        }.distinctUntilChanged().let { flow ->
            // Nothing is replayed once the last screen is gone: statuses go by the clock.
            val whileLookedAt = SharingStarted.WhileSubscribed(stopTimeoutMillis = 0, replayExpirationMillis = 0)
            if (sharingScope == null) flow else flow.shareIn(sharingScope, whileLookedAt, replay = 1)
        }

    /** Newest first. */
    val invoices: Flow<List<MerchantInvoice>> = snapshots.map { it.invoices }.distinctUntilChanged()

    /**
     * [invoices], but only while the height of the chain is known. Until it is, right after a start,
     * a large sale paid long ago reads as one block deep and would seem to become paid just now.
     */
    val invoicesAtKnownHeight: Flow<List<MerchantInvoice>> =
        snapshots.filter { it.isChainTipKnown }.map { it.invoices }.distinctUntilChanged()

    /** The addresses of all invoices, which this wallet made. */
    val invoiceAddresses: Flow<Set<String>> =
        dao.observe(accountId).map { records -> records.mapNotNull { it.address?.value }.toSet() }

    fun invoice(id: String): Flow<MerchantInvoice?> =
        invoices.map { list -> list.firstOrNull { it.record.id == id } }.distinctUntilChanged()

    /**
     * Makes an invoice with an address of its own and the rate locked in.
     *
     * @return the id of the invoice.
     */
    suspend fun create(
        fiatAmount: BigDecimal,
        currency: MerchantCurrency,
        rate: MerchantRate,
        note: String?,
    ): String = createAll(fiatAmount, currency, rate, note, parts = 1).single().id

    /**
     * Splits a sale equally among [parts] people: each gets an invoice with an address of its
     * own, and the invoices add up to the price.
     *
     * @return the id of the split, which [split] takes.
     */
    suspend fun createSplit(
        fiatAmount: BigDecimal,
        currency: MerchantCurrency,
        rate: MerchantRate,
        note: String?,
        parts: Int,
    ): String {
        require(parts > 1) { "A split needs two parts or more" }
        return checkNotNull(createAll(fiatAmount, currency, rate, note, parts).first().splitId)
    }

    /** The invoices of a split sale, in their order. */
    fun split(splitId: String): Flow<List<MerchantInvoice>> =
        invoices.map { list -> list.filter { it.record.splitId == splitId }.sortedBy { it.record.splitIndex } }
            .distinctUntilChanged()

    private suspend fun createAll(
        fiatAmount: BigDecimal,
        currency: MerchantCurrency,
        rate: MerchantRate,
        note: String?,
        parts: Int,
    ): List<MerchantInvoiceRecord> {
        val zatoshi = requireNotNull(InvoiceAmount.zatoshi(fiatAmount, rate.value)) { "The amount cannot be paid in ZEC" }
        val shares = requireNotNull(InvoiceSplit.split(fiatAmount, zatoshi, parts)) { "A part cannot be paid in ZEC" }
        val adapter = checkNotNull(adapters.first()) { "The Zcash wallet is not available" }
        val addresses = List(parts) { adapter.newInvoiceAddress() }
        // Two invoices on one address could not be told apart, so a repeated one is refused.
        val known = invoiceAddresses.first()
        check(addresses.distinct().size == parts && addresses.none { it in known }) { "The wallet repeated an address" }

        val createdAt = now()
        val splitId = if (parts > 1) UUID.randomUUID().toString() else null
        // A split sale is as large as its whole price, whoever pays each part.
        val confirmations = SafePayment.confirmations(fiatAmount, currency, safeThresholds())
        val records = shares.mapIndexed { index, share ->
            MerchantInvoiceRecord(
                id = UUID.randomUUID().toString(),
                accountId = accountId,
                reference = InvoiceMemo.newReference(),
                address = SecretString(addresses[index]),
                note = note?.trim()?.takeIf { it.isNotEmpty() }?.let(::SecretString),
                zatoshi = share.zatoshi,
                fiatCode = currency.code,
                fiatAmount = share.fiatAmount,
                rate = rate.value,
                rateIsManual = rate.isManual,
                createdAt = createdAt,
                expiresAt = createdAt + LIFETIME_SECONDS,
                splitId = splitId,
                splitIndex = index + 1,
                splitCount = parts,
                requiredConfirmations = confirmations,
            )
        }
        dao.insertAll(records)
        return records
    }

    suspend fun cancel(invoiceId: String) = dao.cancel(invoiceId, now())

    /**
     * Adds the tip the customer chose to what the invoice asks for. Nothing changes once a
     * payment has arrived or the invoice is closed.
     */
    suspend fun setTip(invoiceId: String, percent: Int) {
        require(percent in 0..InvoiceTip.MAX_PERCENT) { "No such tip" }
        val record = dao.observe(accountId).first().firstOrNull { it.id == invoiceId } ?: return
        val isOpen = record.receivedZatoshi == 0L && record.canceledAt == null && now() < record.expiresAt
        if (!isOpen) return
        val tip = InvoiceTip.zatoshi(record.priceZatoshi, percent)
        dao.updateTip(invoiceId, record.priceZatoshi + tip, percent, tip)
    }

    /**
     * Settles for what was paid although it is less than the price.
     *
     * @param zatoshi what the merchant saw when they agreed. Should it shrink later, as when a
     * payment never makes it into a block, the sale is underpaid again.
     */
    suspend fun accept(invoiceId: String, zatoshi: Long) = dao.accept(invoiceId, now(), zatoshi)

    // The stored invoices with what the wallet knows about their payments, saved as it changes.
    private fun tracked(): Flow<Tracked> = combine(dao.observe(accountId), wallet) { records, wallet ->
        val payments = wallet.payments ?: return@combine Tracked(records, wallet.chainTip, isSynced = false)
        val matches = InvoicePaymentMatcher.match(records, payments.incoming)
        val time = now()
        Tracked(
            records = records.map { record ->
                val paid = InvoicePaymentMatcher.apply(record, matches[record.id].orEmpty(), time, wallet.isSynced)
                val updated = InvoicePaymentMatcher.applyRefunds(paid, payments.outgoing)
                if (updated != record) save(updated)
                updated
            },
            chainTip = wallet.chainTip,
            isSynced = wallet.isSynced,
        )
    }

    private suspend fun save(record: MerchantInvoiceRecord) {
        dao.updateTracked(
            id = record.id,
            receivedZatoshi = record.receivedZatoshi,
            confirmedZatoshi = record.confirmedZatoshi,
            firstPaymentAt = record.firstPaymentAt,
            minedHeight = record.minedHeight,
            txIds = record.txIds,
            paymentsSeenAt = record.paymentsSeenAt,
            refundedZatoshi = record.refundedZatoshi,
            refundFeeZatoshi = record.refundFeeZatoshi,
            refundTxIds = record.refundTxIds,
        )
    }

    private fun states(adapter: IZcashInvoiceAdapter): Flow<WalletState> = combine(
        adapter.paymentsFlow
            // The wallet database may not be open yet right after a restore, see ZcashAdapter.
            .retryWhen { _, _ ->
                delay(RETRY_MILLIS)
                true
            }
            .map<ZcashPayments, ZcashPayments?> { it }
            .onStart { emit(null) },
        adapter.balanceStateUpdatedFlow.onStart { emit(Unit) },
        adapter.lastBlockUpdatedFlow.onStart { emit(Unit) },
    ) { payments, _, _ ->
        WalletState(payments, adapter.isSynced, adapter.chainTip)
    }.distinctUntilChanged()

    private val IZcashInvoiceAdapter.isSynced: Boolean
        get() = balanceState == AdapterState.Synced

    /** [payments] is null until the wallet has answered, which is not the same as none. */
    private data class WalletState(
        val payments: ZcashPayments?,
        val isSynced: Boolean,
        val chainTip: Long?,
    )

    private data class Snapshot(val invoices: List<MerchantInvoice>, val isChainTipKnown: Boolean)

    private class Tracked(
        val records: List<MerchantInvoiceRecord>,
        val chainTip: Long?,
        val isSynced: Boolean,
    )

    companion object {
        const val LIFETIME_SECONDS = 15 * 60L
        private const val RETRY_MILLIS = 2_000L
    }
}

private fun everySecond(now: () -> Long): Flow<Long> = flow {
    while (true) {
        emit(now())
        delay(1_000)
    }
}
