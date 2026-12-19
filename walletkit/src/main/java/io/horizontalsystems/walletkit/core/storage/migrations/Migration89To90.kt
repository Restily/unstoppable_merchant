package io.horizontalsystems.walletkit.core.storage.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// What became of an invoice that was paid too much or too little.
object Migration89To90 : Migration(89, 90) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `MerchantInvoiceRecord` ADD COLUMN `acceptedAt` INTEGER")
        db.execSQL("ALTER TABLE `MerchantInvoiceRecord` ADD COLUMN `refundedZatoshi` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `MerchantInvoiceRecord` ADD COLUMN `refundFeeZatoshi` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `MerchantInvoiceRecord` ADD COLUMN `refundTxIds` TEXT NOT NULL DEFAULT ''")
    }
}
