package io.horizontalsystems.walletkit.core.storage.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// A sale split among several people, each paying an invoice of their own.
object Migration90To91 : Migration(90, 91) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `MerchantInvoiceRecord` ADD COLUMN `splitId` TEXT")
        db.execSQL("ALTER TABLE `MerchantInvoiceRecord` ADD COLUMN `splitIndex` INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE `MerchantInvoiceRecord` ADD COLUMN `splitCount` INTEGER NOT NULL DEFAULT 1")
    }
}
