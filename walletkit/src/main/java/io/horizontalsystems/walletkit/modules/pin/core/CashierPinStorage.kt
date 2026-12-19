package io.horizontalsystems.walletkit.modules.pin.core

import android.content.Context
import androidx.core.content.edit
import java.security.MessageDigest

/**
 * The cashier's passcode of Merchant Mode. It unlocks the app into Merchant Mode only: the owner's
 * passcode is still asked for anything else.
 *
 * Only a salted hash is kept, and the user level of the owner who set it, which is the one the
 * cashier's unlock opens.
 */
class CashierPinStorage(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).also { prefs ->
        // A passcode kept by the first version (a plain SHA-256) cannot be checked any more:
        // cashier mode is off until the owner sets a new one.
        if (prefs.contains(KEY_LEGACY_HASH)) prefs.edit { clear() }
    }

    val isSet: Boolean
        get() = prefs.contains(KEY_HASH)

    val ownerLevel: Int
        get() = prefs.getInt(KEY_OWNER_LEVEL, 0)

    fun store(pin: String, ownerLevel: Int) {
        val salt = CashierPinHash.newSalt()
        prefs.edit {
            putString(KEY_SALT, salt)
            putString(KEY_HASH, CashierPinHash.of(pin, salt))
            putInt(KEY_OWNER_LEVEL, ownerLevel)
        }
    }

    fun matches(pin: String): Boolean {
        val salt = prefs.getString(KEY_SALT, null)
        val stored = prefs.getString(KEY_HASH, null)
        return salt != null && stored != null &&
            MessageDigest.isEqual(CashierPinHash.of(pin, salt).toByteArray(), stored.toByteArray())
    }

    fun clear() {
        prefs.edit { clear() }
    }

    companion object {
        private const val PREFS_NAME = "cashier_pin_prefs"
        private const val KEY_SALT = "salt"
        private const val KEY_LEGACY_HASH = "hash"
        private const val KEY_HASH = "pbkdf2_hash"
        private const val KEY_OWNER_LEVEL = "owner_level"
    }
}
