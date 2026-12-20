package io.horizontalsystems.walletkit.core.adapters.zcash

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ZcashProvenHeightTest {

    @Test
    fun `a height the server only claims is not counted`() {
        assertEquals(100L, provenHeight(claimed = 110, scanned = 100))
    }

    @Test
    fun `a scanned block the chain no longer has is not counted`() {
        assertEquals(98L, provenHeight(claimed = 98, scanned = 100))
    }

    @Test
    fun `unknown until the wallet has scanned`() {
        assertNull(provenHeight(claimed = 110, scanned = null))
        assertEquals(100L, provenHeight(claimed = null, scanned = 100))
    }
}
