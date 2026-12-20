package io.horizontalsystems.walletkit.modules.merchant

import io.horizontalsystems.walletkit.core.adapters.zcash.IZcashRefundQuoteAdapter
import io.horizontalsystems.walletkit.core.adapters.zcash.ZcashAdapter.ZCashAddressType
import io.horizontalsystems.walletkit.entities.MerchantInvoiceRecord
import java.math.BigDecimal

/**
 * What can be sent back to the customer, and where.
 *
 * A shielded payment does not show who sent it, so a refund always needs an address from the
 * customer, which they show at the counter. It is never taken from a memo, which anyone who saw
 * the invoice's code could write.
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
     * Whether the payment is deep enough in the chain to be returned. A refund is paid from all the
     * wallet holds, so one made too early is the merchant's loss if the payment is undone. The price
     * says nothing about how much is returned, so small sales wait for it too.
     */
    fun isSettled(invoice: MerchantInvoice): Boolean = invoice.confirmations >= SafePayment.SAFE_CONFIRMATIONS

    /** What [owed] says, or null while the payment is not settled. */
    fun due(invoice: MerchantInvoice, scope: Scope): Long? = owed(invoice, scope)?.takeIf { isSettled(invoice) }

    /**
     * Zatoshi to return, the fee still included, or null when there is nothing that can be
     * returned: money not yet in a block is not there to send, and what a transfer costs more
     * than it carries stays.
     */
    fun owed(invoice: MerchantInvoice, scope: Scope): Long? {
        val record = invoice.record
        if (record.confirmedZatoshi < record.receivedZatoshi) return null
        val due = when (scope) {
            Scope.Overpayment -> (invoice.status as? InvoiceStatus.Paid)?.overpaidZatoshi
            Scope.Everything -> record.heldZatoshi
        }
        return due?.takeIf { it > InvoiceAmount.MIN_ZATOSHI }
    }

    /** What was already sent back for a sale that is closed by it, or null when nothing was. */
    fun returned(invoice: MerchantInvoice): Scope? = when {
        invoice.record.refundedZatoshi <= 0 -> null
        invoice.status is InvoiceStatus.Refunded -> Scope.Everything
        invoice.status is InvoiceStatus.Paid -> Scope.Overpayment
        else -> null
    }

    /**
     * The transfer to [address] that returns [scope] of [invoice], with the fee taken out of what
     * the customer gets: the merchant keeps exactly the price. Throws when [wallet] cannot tell
     * the fee.
     *
     * @param ownAddresses those the wallet made for its invoices: a refund to one of them would
     * come back to the shop, and the customer would get nothing.
     */
    suspend fun prepare(
        invoice: MerchantInvoice,
        scope: Scope,
        wallet: IZcashRefundQuoteAdapter,
        address: String,
        ownAddresses: Set<String>,
    ): RefundResult {
        val due = due(invoice, scope)
        return when {
            due == null -> RefundResult.Failed
            wallet.isOwnAddress(address, ownAddresses) -> RefundResult.OwnAddress
            // A transparent transfer is public and cannot carry the memo the refund is found by.
            wallet.validate(address) == ZCashAddressType.Transparent -> RefundResult.NotShielded
            wallet.availableBalance < InvoiceAmount.zec(due) -> RefundResult.NotSpendable
            else -> lessFee(invoice.record, due, wallet, address)
        }
    }

    private suspend fun lessFee(
        record: MerchantInvoiceRecord,
        due: Long,
        wallet: IZcashRefundQuoteAdapter,
        address: String,
    ): RefundResult {
        // The fee grows with the number of notes spent, so it is asked for and not assumed.
        // It does not depend on what the memo says, so the receipt can be written after it.
        val marker = InvoiceMemo.composeRefund(record.reference)
        val fee = wallet.fee(InvoiceAmount.zec(due - InvoiceAmount.MIN_ZATOSHI), address, marker)
        val amount = InvoiceAmount.zec(due) - fee
        if (amount.signum() <= 0) return RefundResult.TooSmall

        val returned = InvoiceAmount.zatoshi(amount)
        val memo = InvoiceMemo.composeRefund(record.reference, receipt(record, returned, due - returned))
        return RefundResult.Ready(amount.stripTrailingZeros(), memo)
    }

    /**
     * What the customer gets in the encrypted memo of a refund: what they bought, what they
     * paid, and how the amount sent back was made up. In English, as the CSV report, since the
     * customer's language is not known.
     */
    fun receipt(record: MerchantInvoiceRecord, returnedZatoshi: Long, feeZatoshi: Long): List<String> = listOfNotNull(
        record.note?.value?.trim()?.takeIf { it.isNotEmpty() }?.let { "Order: $it" },
        "Price: ${fiat(record.fiatAmount, record)} = ${InvoiceAmount.format(record.priceZatoshi)}",
        "Tip: ${fiat(record.tipFiat, record)} = ${InvoiceAmount.format(record.tipZatoshi)}".takeIf { record.tipZatoshi > 0 },
        "Received: ${InvoiceAmount.format(record.receivedZatoshi)}",
        "Returned: ${InvoiceAmount.format(returnedZatoshi)}",
        "Network fee: ${InvoiceAmount.format(feeZatoshi)}",
    )

    private fun fiat(amount: BigDecimal, record: MerchantInvoiceRecord): String =
        "${amount.stripTrailingZeros().toPlainString()} ${record.fiatCode}"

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
}

sealed class RefundResult {
    /** [amount] is what the customer gets. */
    data class Ready(val amount: BigDecimal, val memo: String) : RefundResult()

    sealed class Problem : RefundResult()

    data object NotShielded : Problem()

    /** The address is the shop's own, as when its invoice was scanned instead of the customer's code. */
    data object OwnAddress : Problem()

    /** The wallet holds the money, but it has too few confirmations to be sent on. */
    data object NotSpendable : Problem()
    data object TooSmall : Problem()
    data object Failed : Problem()
}
