package io.horizontalsystems.walletkit.modules.pin.core

import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * How the cashier's passcode is kept: PBKDF2 of the passcode with a random salt, in hex. A
 * passcode has only six digits, so the many rounds are what slows down guessing it from a copy
 * of the settings file.
 */
object CashierPinHash {
    private const val SALT_BYTES = 16
    private const val ITERATIONS = 50_000
    private const val KEY_BITS = 256

    fun newSalt(): String = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }.toHex()

    fun of(pin: String, salt: String): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt.toByteArray(), ITERATIONS, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded.toHex()
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
