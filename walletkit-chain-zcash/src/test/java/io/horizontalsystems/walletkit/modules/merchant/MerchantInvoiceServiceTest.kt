package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.core.AdapterState
import io.horizontalsystems.walletkit.core.adapters.zcash.IZcashInvoiceAdapter
import io.horizontalsystems.walletkit.core.adapters.zcash.ZcashIncomingPayment
import io.horizontalsystems.walletkit.core.adapters.zcash.ZcashOutgoingPayment
import io.horizontalsystems.walletkit.core.adapters.zcash.ZcashPayments
import io.horizontalsystems.walletkit.core.storage.MerchantInvoiceDao
import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantCurrency
import io.horizontalsystems.walletkit.modules.merchant.rate.MerchantRate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

/** The path of a sale, from the price to the confirmed payment, with a stand-in for the wallet. */
class MerchantInvoiceServiceTest {

    private val dao = FakeDao()
    private val wallet = FakeWallet()
    private val adapters = MutableStateFlow<IZcashInvoiceAdapter?>(wallet)
    private var time = NOW
    private val service = MerchantInvoiceService("account", dao, adapters, now = { time })

    @Test
    fun `a sale goes from waiting to seen to paid`() = runBlocking {
        val id = create()
        assertEquals(InvoiceStatus.Waiting(900), status(id))

        val address = record(id).address!!.value
        wallet.payments.value = listOf(payment("tx", addresses = setOf(address)))
        assertEquals(InvoiceStatus.Seen, status(id) { it !is InvoiceStatus.Waiting })

        wallet.payments.value = listOf(payment("tx", addresses = setOf(address), minedHeight = 100))
        assertEquals(InvoiceStatus.Paid(confirmations = 1, overpaidZatoshi = 0), status(id) { it is InvoiceStatus.Paid })
        assertEquals("tx", record(id).txIds)
    }

    @Test
    fun `a payment made while the app was closed is found later`() = runBlocking {
        val id = create()
        val address = record(id).address!!.value
        wallet.payments.value = listOf(
            payment("tx", addresses = setOf(address), minedHeight = 100, timestamp = NOW + 60)
        )
        time = NOW + 86_400

        val reopened = MerchantInvoiceService("account", dao, adapters, now = { time })
        val invoice = withTimeout(5_000) { reopened.invoice(id).first { it?.status is InvoiceStatus.Paid } }

        assertFalse(invoice!!.record.isPaidLate)
    }

    @Test
    fun `a large sale paid long ago is not seen becoming paid after a start`() = runBlocking {
        dao.insertAll(listOf(invoice(id = "large").copy(requiredConfirmations = 3)))
        val address = record("large").address!!.value
        wallet.payments.value = listOf(payment("tx", addresses = setOf(address), minedHeight = 50))
        wallet.chainTip = null
        status("large") { it is InvoiceStatus.Confirming }

        val seen = async(start = CoroutineStart.UNDISPATCHED) { service.invoicesAtKnownHeight.first() }
        delay(50)
        assertFalse(seen.isCompleted)

        wallet.chainTip = 100
        wallet.lastBlock.emit(Unit)
        val first = withTimeout(5_000) { seen.await() }.single()
        assertEquals(InvoiceStatus.Paid(confirmations = 51), first.status)
    }

    @Test
    fun `the history is shown while the wallet is not available`() = runBlocking {
        val id = create()
        adapters.value = null

        assertEquals(InvoiceStatus.Waiting(900), status(id))
        assertFalse(service.isReady.first())
    }

    @Test
    fun `each invoice has its own address and reference`() = runBlocking {
        val first = record(create())
        val second = record(create())

        assertNotEquals(first.address!!.value, second.address!!.value)
        assertNotEquals(first.reference, second.reference)
    }

    @Test
    fun `no invoice is made when the wallet repeats an address`() {
        wallet.nextAddress = { "u1same" }
        runBlocking { create() }

        assertThrows(IllegalStateException::class.java) { runBlocking { create() } }
        assertEquals(1, dao.records.value.size)
    }

    @Test
    fun `no invoice is made without a new address`() {
        wallet.nextAddress = { error("Wait for the wallet to finish syncing") }

        assertThrows(IllegalStateException::class.java) { runBlocking { create() } }
        assertTrue(dao.records.value.isEmpty())
    }

    @Test
    fun `an overpayment is returned once and the sale stays paid`() = runBlocking {
        val id = create()
        val record = record(id)
        wallet.payments.value = listOf(
            payment("tx", zatoshi = 1_500_000, addresses = setOf(record.address!!.value), minedHeight = 100)
        )
        assertEquals(InvoiceStatus.Paid(1, overpaidZatoshi = 500_000), status(id) { it is InvoiceStatus.Paid })

        wallet.refunds.value = listOf(refund("back", "Refund INV-${record.reference}"))
        assertEquals(InvoiceStatus.Paid(1), status(id) { it is InvoiceStatus.Paid && it.overpaidZatoshi == 0L })
        assertEquals("back", record(id).refundTxIds)
    }

    @Test
    fun `an underpayment can be completed by a second payment`() = runBlocking {
        val id = create()
        val address = setOf(record(id).address!!.value)
        val first = payment("a", zatoshi = 600_000, addresses = address, minedHeight = 100)
        wallet.payments.value = listOf(first)
        assertEquals(InvoiceStatus.Underpaid(400_000), status(id) { it !is InvoiceStatus.Waiting })

        wallet.payments.value = listOf(first, payment("b", zatoshi = 400_000, addresses = address, minedHeight = 100))
        assertEquals(InvoiceStatus.Paid(1), status(id) { it is InvoiceStatus.Paid })
    }

    @Test
    fun `an underpayment can be accepted`() = runBlocking {
        val id = create()
        val address = setOf(record(id).address!!.value)
        wallet.payments.value = listOf(payment("a", zatoshi = 600_000, addresses = address, minedHeight = 100))
        status(id) { it is InvoiceStatus.Underpaid }

        service.accept(id, zatoshi = 600_000)

        assertEquals(InvoiceStatus.Paid(1, forgivenZatoshi = 400_000), status(id) { it is InvoiceStatus.Paid })
    }

    @Test
    fun `accepting one amount does not accept a smaller one`() = runBlocking {
        val id = create()
        val address = setOf(record(id).address!!.value)
        wallet.payments.value = listOf(payment("a", zatoshi = 900_000, addresses = address))
        status(id) { it is InvoiceStatus.Underpaid }
        service.accept(id, zatoshi = 900_000)
        status(id) { it is InvoiceStatus.Seen }

        // The accepted payment never made it into a block, and a token one came instead.
        wallet.payments.value = listOf(payment("b", zatoshi = 10_000, addresses = address, minedHeight = 100))

        assertEquals(InvoiceStatus.Underpaid(990_000), status(id) { it is InvoiceStatus.Underpaid })
    }

    @Test
    fun `an invoice says how deep its payment is, also when it is not enough`() = runBlocking {
        val id = create()
        wallet.payments.value = listOf(
            payment("a", zatoshi = 600_000, addresses = setOf(record(id).address!!.value), minedHeight = 99)
        )

        val invoice = withTimeout(5_000) { service.invoice(id).first { it?.status is InvoiceStatus.Underpaid } }

        assertEquals(2L, invoice?.confirmations)
    }

    @Test
    fun `a tip is added to what the customer is asked for until they pay`() = runBlocking {
        val id = create()

        service.setTip(id, 10)
        assertEquals(1_100_000, record(id).zatoshi)
        assertEquals(100_000, record(id).tipZatoshi)

        service.setTip(id, 5)
        assertEquals(1_050_000, record(id).zatoshi)

        val address = setOf(record(id).address!!.value)
        wallet.payments.value = listOf(payment("tx", zatoshi = 1_050_000, addresses = address, minedHeight = 100))
        status(id) { it is InvoiceStatus.Paid }

        service.setTip(id, 0)
        assertEquals(1_050_000, record(id).zatoshi)
    }

    @Test
    fun `a split sale is shared by invoices with their own addresses`() = runBlocking {
        val splitId = createSplit(parts = 3)

        val parts = withTimeout(5_000) { service.split(splitId).first { it.size == 3 } }

        assertEquals(listOf(1, 2, 3), parts.map { it.record.splitIndex })
        assertEquals(1_000_000, parts.sumOf { it.record.zatoshi })
        assertEquals(BigDecimal("3000.00"), parts.sumOf { it.record.fiatAmount })
        assertEquals(3, parts.map { it.record.address!!.value }.distinct().size)
        assertEquals(3, parts.map { it.record.reference }.distinct().size)
        assertTrue(parts.all { it.record.splitCount == 3 })
    }

    @Test
    fun `each part of a split is paid on its own`() = runBlocking {
        val splitId = createSplit(parts = 2)
        val parts = withTimeout(5_000) { service.split(splitId).first { it.size == 2 } }
        val first = parts.first().record

        wallet.payments.value = listOf(
            payment("tx", zatoshi = first.zatoshi, addresses = setOf(first.address!!.value), minedHeight = 100)
        )

        val paid = withTimeout(5_000) {
            service.split(splitId).first { list -> list.first().status is InvoiceStatus.Paid }
        }
        assertTrue(paid.last().status is InvoiceStatus.Waiting)
    }

    @Test
    fun `no part is saved when the wallet repeats an address`() {
        wallet.nextAddress = { "u1same" }

        assertThrows(IllegalStateException::class.java) { runBlocking { createSplit(parts = 2) } }
        assertTrue(dao.records.value.isEmpty())
    }

    @Test
    fun `screens that share a service have the wallet read once`() = runBlocking {
        var reads = 0
        wallet.onRead = { reads++ }
        val scope = CoroutineScope(Job() + Dispatchers.Default)
        val shared = MerchantInvoiceService("account", dao, adapters, now = { time }, sharingScope = scope)
        val id = create()

        val first = launch(Dispatchers.Default) { shared.invoices.collect {} }
        val second = launch(Dispatchers.Default) { shared.invoices.collect {} }
        wallet.payments.value = listOf(
            payment("tx", addresses = setOf(record(id).address!!.value), minedHeight = 100)
        )
        withTimeout(5_000) { shared.invoice(id).first { it?.status is InvoiceStatus.Paid } }

        assertEquals(1, reads)
        first.cancel()
        second.cancel()
        scope.cancel()
    }

    private suspend fun createSplit(parts: Int) = service.createSplit(
        fiatAmount = BigDecimal("3000"),
        currency = MerchantCurrency.KZT,
        rate = MerchantRate(BigDecimal("300000"), NOW),
        note = "Dinner",
        parts = parts,
    )

    private suspend fun create() = service.create(
        fiatAmount = BigDecimal("3000"),
        currency = MerchantCurrency.KZT,
        rate = MerchantRate(BigDecimal("300000"), NOW),
        note = "Latte",
    )

    private fun record(id: String) = dao.records.value.first { it.id == id }

    private suspend fun status(id: String, until: (InvoiceStatus) -> Boolean = { true }): InvoiceStatus =
        withTimeout(5_000) { service.invoice(id).first { it != null && until(it.status) }!!.status }

    private class FakeWallet : IZcashInvoiceAdapter {
        val payments = MutableStateFlow<List<ZcashIncomingPayment>>(emptyList())
        val refunds = MutableStateFlow<List<ZcashOutgoingPayment>>(emptyList())
        private var addresses = 0
        var nextAddress: () -> String = { "u1address${addresses++}" }

        override val balanceState: AdapterState = AdapterState.Synced
        override val balanceStateUpdatedFlow: Flow<Unit> = MutableSharedFlow()
        override var chainTip: Long? = 100
        val lastBlock = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
        override val lastBlockUpdatedFlow: Flow<Unit> = lastBlock
        var onRead: () -> Unit = {}
        override val paymentsFlow: Flow<ZcashPayments> =
            combine(payments, refunds, ::ZcashPayments).onStart { onRead() }
        override suspend fun newInvoiceAddress(): String = nextAddress()
    }

    private class FakeDao : MerchantInvoiceDao {
        val records = MutableStateFlow<List<MerchantInvoiceRecord>>(emptyList())

        override suspend fun insertAll(records: List<MerchantInvoiceRecord>) =
            this.records.update { records + it }

        override fun observe(accountId: String): Flow<List<MerchantInvoiceRecord>> =
            records.map { list -> list.filter { it.accountId == accountId } }

        override suspend fun updatePayment(
            id: String,
            receivedZatoshi: Long,
            confirmedZatoshi: Long,
            firstPaymentAt: Long?,
            minedHeight: Long?,
            txIds: String,
            paymentsSeenAt: String,
        ) = change(id) {
            it.copy(
                receivedZatoshi = receivedZatoshi,
                confirmedZatoshi = confirmedZatoshi,
                firstPaymentAt = firstPaymentAt,
                minedHeight = minedHeight,
                txIds = txIds,
                paymentsSeenAt = paymentsSeenAt,
            )
        }

        override suspend fun updateRefund(
            id: String,
            refundedZatoshi: Long,
            refundFeeZatoshi: Long,
            refundTxIds: String,
        ) = change(id) {
            it.copy(
                refundedZatoshi = refundedZatoshi,
                refundFeeZatoshi = refundFeeZatoshi,
                refundTxIds = refundTxIds,
            )
        }

        override suspend fun updateTip(id: String, zatoshi: Long, tipPercent: Int, tipZatoshi: Long) = change(id) {
            if (it.receivedZatoshi != 0L || it.canceledAt != null) {
                it
            } else {
                it.copy(zatoshi = zatoshi, tipPercent = tipPercent, tipZatoshi = tipZatoshi)
            }
        }

        override suspend fun accept(id: String, acceptedAt: Long, zatoshi: Long) =
            change(id) { it.copy(acceptedAt = acceptedAt, acceptedZatoshi = zatoshi) }

        override suspend fun cancel(id: String, canceledAt: Long) = change(id) { it.copy(canceledAt = canceledAt) }

        override fun hasInvoices(accountId: String) = records.value.any { it.accountId == accountId }

        override fun deleteByAccount(accountId: String) =
            records.update { list -> list.filter { it.accountId != accountId } }

        private fun change(id: String, transform: (MerchantInvoiceRecord) -> MerchantInvoiceRecord) =
            records.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }
}
