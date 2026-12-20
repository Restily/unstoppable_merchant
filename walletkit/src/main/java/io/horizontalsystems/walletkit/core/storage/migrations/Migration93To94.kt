package io.horizontalsystems.walletkit.core.storage.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// What the merchant settled for, and the cashier's passcode, kept encrypted as the owner's is.
object Migration93To94 : Migration(93, 94) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `MerchantInvoiceRecord` ADD COLUMN `acceptedZatoshi` INTEGER")
        db.execSQL(
            "UPDATE `MerchantInvoiceRecord` SET `acceptedZatoshi` = `receivedZatoshi` - `refundedZatoshi` " +
                "WHERE `acceptedAt` IS NOT NULL"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `CashierPin` (`passcode` TEXT NOT NULL, `ownerLevel` INTEGER NOT NULL, " +
                "`id` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}
