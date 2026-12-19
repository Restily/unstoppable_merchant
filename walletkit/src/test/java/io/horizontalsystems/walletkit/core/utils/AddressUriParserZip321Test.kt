package io.horizontalsystems.walletkit.core.utils

import io.horizontalsystems.marketkit.models.BlockchainType
import io.horizontalsystems.walletkit.entities.AddressUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import java.math.BigDecimal

/** Payment requests of Zcash, ZIP 321. */
class AddressUriParserZip321Test {

    private val parser = AddressUriParser(BlockchainType.Zcash, null)

    @Test
    fun `the memo of a payment request is decoded`() {
        val uri = parse("zcash:u1abc?amount=0.004712&memo=SU5WLUFBQUEyMjIy")

        assertEquals("u1abc", uri.address.removePrefix("zcash:"))
        assertEquals(AddressUri.Amount.Decimals(BigDecimal("0.004712")), uri.amount)
        assertEquals("INV-AAAA2222", uri.memo)
    }

    @Test
    fun `a memo may hold any text`() {
        assertEquals("Латте ☕", parse("zcash:u1abc?memo=0JvQsNGC0YLQtSDimJU").memo)
        assertEquals("???>>>~", parse("zcash:u1abc?memo=Pz8_Pj4-fg").memo)
    }

    @Test
    fun `a memo that is not text is left out`() {
        assertNull(parse("zcash:u1abc?memo=!!!").memo)
        // 0xFF, no text in UTF-8
        assertNull(parse("zcash:u1abc?memo=_w").memo)
        assertNull(parse("zcash:u1abc?amount=1").memo)
    }

    @Test
    fun `the address may stand among the parameters`() {
        val uri = parse("zcash:?address=u1abc&amount=1.5")

        assertEquals("u1abc", uri.address.removePrefix("zcash:"))
        assertEquals(AddressUri.Amount.Decimals(BigDecimal("1.5")), uri.amount)
    }

    @Test
    fun `a request without an address is refused`() = assertRefused("zcash:?amount=1")

    @Test
    fun `a request for several recipients is not paid in part`() {
        assertRefused("zcash:?address=u1abc&amount=1&address.1=u1def&amount.1=2")
        assertRefused("zcash:u1abc?amount=1&address.1=u1def&amount.1=2")
    }

    @Test
    fun `a required parameter the wallet does not know is refused`() = assertRefused("zcash:u1abc?amount=1&req-expiry=5")

    @Test
    fun `an optional parameter the wallet does not know is ignored`() {
        assertEquals("u1abc", parse("zcash:u1abc?amount=1&other=5").address.removePrefix("zcash:"))
    }

    @Test
    fun `the memo parameter of other chains is not taken for base64`() {
        val result = AddressUriParser(BlockchainType.Stellar, null).parse("stellar:GABC?memo=SU5W")

        assertNull((result as AddressUriResult.Uri).addressUri.memo)
    }

    private fun parse(uri: String): AddressUri = (parser.parse(uri) as AddressUriResult.Uri).addressUri

    private fun assertRefused(uri: String) = assertSame(AddressUriResult.WrongUri, parser.parse(uri))
}
