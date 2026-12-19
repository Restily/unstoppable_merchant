package io.horizontalsystems.walletkit.core.storage.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// When each payment of an invoice was first seen, and the blocks a large sale waits for.
object Migration92To93 : Migration(92, 93) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `MerchantInvoiceRecord` ADD COLUMN `paymentsSeenAt` TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE `MerchantInvoiceRecord` ADD COLUMN `requiredConfirmations` INTEGER NOT NULL DEFAULT 1")
    }
}
