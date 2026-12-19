package io.horizontalsystems.walletkit.modules.merchant

import java.security.SecureRandom

/**
 * The encrypted memo of a payment request. It names the invoice, so that a payment can be
 * recognized even when the wallet cannot tell which address it was sent to.
 */
object InvoiceMemo {
    // No letters or digits that are easily mistaken for one another when read aloud.
    private const val ALPHABET = "23456789ABCDEFGHJKMNPQRSTVWXYZ"
    private const val REFERENCE_LENGTH = 8
    private const val PREFIX = "INV-"
    private const val SEPARATOR = " "
    private const val REFUND_PREFIX = "Refund "

    /** ZIP 302 */
    private const val MAX_BYTES = 512

    private val referenceRegex = Regex("""\bINV-([$ALPHABET]{$REFERENCE_LENGTH})\b""")
    private val refundRegex = Regex("""^${REFUND_PREFIX}INV-([$ALPHABET]{$REFERENCE_LENGTH})\b""")
    private val random = SecureRandom()

    fun newReference(): String =
        String(CharArray(REFERENCE_LENGTH) { ALPHABET[random.nextInt(ALPHABET.length)] })

    fun compose(reference: String, note: String?): String {
        val head = PREFIX + reference
        if (note.isNullOrBlank()) return head
        return (head + SEPARATOR + note.trim()).truncateToBytes(MAX_BYTES)
    }

    /** The references [memo] names. A payer may add text of their own around one. */
    fun references(memo: String): Set<String> =
        referenceRegex.findAll(memo).map { it.groupValues[1] }.toSet()

    /**
     * The memo of money sent back. Its first line is also how the wallet's history tells what
     * was returned for which sale; [receipt] lines follow it, for the customer to keep.
     */
    fun composeRefund(reference: String, receipt: List<String> = emptyList()): String =
        (listOf(REFUND_PREFIX + PREFIX + reference) + receipt).joinToString("\n").truncateToBytes(MAX_BYTES)

    fun refundReference(memo: String): String? = refundRegex.find(memo)?.groupValues?.get(1)

    private fun String.truncateToBytes(maxBytes: Int): String {
        var end = 0
        var bytes = 0
        while (end < length) {
            val codePoint = codePointAt(end)
            val chars = Character.charCount(codePoint)
            bytes += substring(end, end + chars).toByteArray().size
            if (bytes > maxBytes) break
            end += chars
        }
        return substring(0, end)
    }
}
