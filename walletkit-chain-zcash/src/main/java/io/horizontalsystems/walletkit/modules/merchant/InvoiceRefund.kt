package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.core.adapters.zcash.ISendZcashAdapter
import io.horizontalsystems.walletkit.core.adapters.zcash.ZcashAdapter.ZCashAddressType
import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord
import java.math.BigDecimal

/**
 * What can be sent back to the customer, and where.
 *
 * A shielded payment does not show who sent it, so a refund always needs an address from the
 * customer: one they left in the memo, or one they show at the counter.
 */
object InvoiceRefund {

    /** What a refund returns. */
    enum class Scope {
        /** Only what was paid above the price. */
        Overpayment,

        /** All that was paid. The sale is off. */
        Everything,
    }

    /**
     * Zatoshi to return, the fee still included, or null when there is nothing that can be
     * returned: money not yet in a block is not there to send, and what a transfer costs more
     * than it carries stays.
     */
    fun due(invoice: MerchantInvoice, scope: Scope): Long? {
        val record = invoice.record
        if (record.confirmedZatoshi < record.receivedZatoshi) return null
        val due = when (scope) {
            Scope.Overpayment -> (invoice.status as? InvoiceStatus.Paid)?.overpaidZatoshi
            Scope.Everything -> record.heldZatoshi
        }
        return due?.takeIf { it > InvoiceAmount.MIN_ZATOSHI }
    }

    /**
     * The transfer to [address] that returns [scope] of [invoice], with the fee taken out of what
     * the customer gets: the merchant keeps exactly the price. Throws when [wallet] cannot tell
     * the fee.
     */
    suspend fun prepare(
        invoice: MerchantInvoice,
        scope: Scope,
        wallet: ISendZcashAdapter,
        address: String,
    ): RefundResult {
        val due = due(invoice, scope)
        return when {
            due == null -> RefundResult.Failed
            // A transparent transfer is public and cannot carry the memo the refund is found by.
            wallet.validate(address) == ZCashAddressType.Transparent -> RefundResult.NotShielded
            wallet.availableBalance < InvoiceAmount.zec(due) -> RefundResult.NotSpendable
            else -> lessFee(invoice.record, due, wallet, address)
        }
    }

    private suspend fun lessFee(
        record: MerchantInvoiceRecord,
        due: Long,
        wallet: ISendZcashAdapter,
        address: String,
    ): RefundResult {
        // The fee grows with the number of notes spent, so it is asked for and not assumed.
        // It does not depend on what the memo says, so the receipt can be written after it.
        val marker = InvoiceMemo.composeRefund(record.reference)
        val fee = wallet.fee(InvoiceAmount.zec(due - InvoiceAmount.MIN_ZATOSHI), address, marker)
        val amount = InvoiceAmount.zec(due) - fee
        if (amount.signum() <= 0) return RefundResult.TooSmall

        val returned = amount.movePointRight(ZEC_DECIMALS).longValueExact()
        val memo = InvoiceMemo.composeRefund(record.reference, receipt(record, returned, due - returned))
        return RefundResult.Ready(amount.stripTrailingZeros(), memo)
    }

    /**
     * What the customer gets in the encrypted memo of a refund: what they bought, what they
     * paid, and how the amount sent back was made up. In English, as the CSV report, since the
     * customer's language is not known.
     */
    fun receipt(record: MerchantInvoiceRecord, returnedZatoshi: Long, feeZatoshi: Long): List<String> = listOfNotNull(
        record.note?.value?.trim()?.takeIf { it.isNotEmpty() }?.let { "Item: $it" },
        "Price: ${fiat(record.fiatAmount, record)} = ${zec(record.priceZatoshi)}",
        "Tip: ${fiat(record.tipFiat, record)} = ${zec(record.tipZatoshi)}".takeIf { record.tipZatoshi > 0 },
        "Received: ${zec(record.receivedZatoshi)}",
        "Returned: ${zec(returnedZatoshi)}",
        "Network fee: ${zec(feeZatoshi)}",
    )

    private fun fiat(amount: BigDecimal, record: MerchantInvoiceRecord): String =
        "${amount.stripTrailingZeros().toPlainString()} ${record.fiatCode}"

    private fun zec(zatoshi: Long): String = "${InvoiceAmount.zec(zatoshi).stripTrailingZeros().toPlainString()} ZEC"

    private const val ZEC_DECIMALS = 8

    /**
     * The address the customer left in the memo of the payment to get money back to. Null when
     * there is none, or more than one to choose from.
     */
    fun replyAddress(memos: List<String>): String? =
        memos.flatMap { memo -> unifiedAddressRegex.findAll(memo).map { it.value } }.distinct().singleOrNull()

    /**
     * The address in what was scanned off the customer's phone: a bare address, or a ZIP 321
     * request that names one, as a wallet's receive screen shows it. Null when there is none.
     */
    fun scannedAddress(text: String): String? {
        val trimmed = text.trim()
        val address = if (trimmed.startsWith(URI_SCHEME, ignoreCase = true)) {
            uriAddress(trimmed.substring(URI_SCHEME.length))
        } else {
            trimmed
        }
        return address?.ifEmpty { null }
    }

    private fun uriAddress(rest: String): String? = rest.substringBefore('?').ifEmpty {
        rest.substringAfter('?', "").split('&').firstOrNull { it.startsWith("address=") }?.substringAfter('=')
    }

    private const val URI_SCHEME = "zcash:"

    // Unified addresses of mainnet and testnet: Bech32m, at least one receiver long.
    private val unifiedAddressRegex = Regex("""\b(?:u1|utest1)[02-9ac-hj-np-z]{60,}\b""")
}

sealed class RefundResult {
    /** [amount] is what the customer gets. */
    data class Ready(val amount: BigDecimal, val memo: String) : RefundResult()

    sealed class Problem : RefundResult()

    data object NotShielded : Problem()

    /** The wallet holds the money, but it has too few confirmations to be sent on. */
    data object NotSpendable : Problem()
    data object TooSmall : Problem()
    data object Failed : Problem()
}
