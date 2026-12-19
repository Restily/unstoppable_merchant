package io.horizontalsystems.walletkit.modules.pin.core

import java.security.MessageDigest
import java.security.SecureRandom

/** How the cashier's passcode is kept: SHA-256 of a random salt and the passcode, in hex. */
object CashierPinHash {
    private const val SALT_BYTES = 16

    fun newSalt(): String = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }.toHex()

    fun of(pin: String, salt: String): String =
        MessageDigest.getInstance("SHA-256").digest((salt + pin).toByteArray()).toHex()

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
