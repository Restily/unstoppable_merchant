package io.horizontalsystems.walletkit.modules.pin.core

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import io.horizontalsystems.walletkit.core.storage.SecretString

/**
 * The cashier's passcode of Merchant Mode. It unlocks the app into Merchant Mode only: the owner's
 * passcode is still asked for anything else.
 *
 * It is kept as the owner's is, encrypted with the device keystore, so a copy of the app's files
 * does not give it away.
 */
class CashierPinStorage(private val dao: CashierPinDao) {

    val isSet: Boolean
        get() = dao.isSet()

    /** The user level of the owner who set the passcode, which is the one the cashier's unlock opens. */
    val ownerLevel: Int
        get() = dao.get()?.ownerLevel ?: 0

    fun store(pin: String, ownerLevel: Int) = dao.insert(CashierPin(SecretString(pin), ownerLevel))

    fun matches(pin: String): Boolean = dao.get()?.passcode?.value == pin

    fun clear() = dao.clear()
}

@Dao
interface CashierPinDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun insert(pin: CashierPin)

    @Query("SELECT * FROM CashierPin LIMIT 1")
    fun get(): CashierPin?

    @Query("SELECT EXISTS(SELECT 1 FROM CashierPin)")
    fun isSet(): Boolean

    @Query("DELETE FROM CashierPin")
    fun clear()
}

/** There is one at most, hence the fixed [id]. */
@Entity
data class CashierPin(
    val passcode: SecretString,
    val ownerLevel: Int,
    @PrimaryKey val id: Int = 0,
)
