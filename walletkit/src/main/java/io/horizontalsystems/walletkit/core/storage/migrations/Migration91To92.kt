package io.horizontalsystems.walletkit.core.storage.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// The tip a customer adds to an invoice.
object Migration91To92 : Migration(91, 92) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `MerchantInvoiceRecord` ADD COLUMN `tipPercent` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `MerchantInvoiceRecord` ADD COLUMN `tipZatoshi` INTEGER NOT NULL DEFAULT 0")
    }
}
