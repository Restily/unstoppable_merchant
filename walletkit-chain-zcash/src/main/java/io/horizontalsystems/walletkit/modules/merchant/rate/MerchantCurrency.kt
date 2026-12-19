package io.horizontalsystems.walletkit.modules.merchant.rate

/**
 * The currencies a price can be entered in. Kept apart from the wallet's own list: the price
 * server does not quote KZT, so as a wallet currency it would leave every other screen empty.
 */
enum class MerchantCurrency(val code: String, val symbol: String) {
    KZT("KZT", "₸"),
    USD("USD", "$"),
    EUR("EUR", "€");

    companion object {
        fun of(code: String?): MerchantCurrency? = entries.firstOrNull { it.code == code }
    }
}
