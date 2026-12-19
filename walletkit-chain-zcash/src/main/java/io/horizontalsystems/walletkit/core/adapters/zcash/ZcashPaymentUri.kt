package io.horizontalsystems.walletkit.core.adapters.zcash

import java.math.BigDecimal
import java.util.Base64

/** The ZIP 321 payment request for [outputs], which the SDK turns into one proposal. */
internal fun zcashPaymentUri(outputs: List<ZcashAdapter.TransferOutput>): String {
    val queryParams = mutableListOf<String>()

    outputs.forEachIndexed { index, output ->
        if (index == 0) {
            queryParams.add("address=${output.address}")
            queryParams.add("amount=${output.amount.toPlainString()}")
            if (output.memo.isNotEmpty()) {
                queryParams.add("memo=${encodeBase64Url(output.memo)}")
            }
        } else {
            queryParams.add("address.$index=${output.address}")
            queryParams.add("amount.$index=${output.amount.toPlainString()}")
            if (output.memo.isNotEmpty()) {
                queryParams.add("memo.$index=${encodeBase64Url(output.memo)}")
            }
        }
    }

    return "zcash:?${queryParams.joinToString("&")}"
}

/**
 * The ZIP 321 payment request a payer scans: one recipient, in the form that names the address
 * in the path, which every wallet that reads ZIP 321 understands.
 */
internal fun zcashPaymentRequest(address: String, amount: BigDecimal, memo: String): String {
    val params = buildList {
        add("amount=${amount.stripTrailingZeros().toPlainString()}")
        if (memo.isNotEmpty()) add("memo=${encodeBase64Url(memo)}")
    }
    return "zcash:$address?${params.joinToString("&")}"
}

private fun encodeBase64Url(string: String): String {
    val encoded = Base64.getEncoder().encodeToString(string.toByteArray(Charsets.UTF_8))
    return encoded
        .replace("+", "-")
        .replace("/", "_")
        .replace("=", "")
}
