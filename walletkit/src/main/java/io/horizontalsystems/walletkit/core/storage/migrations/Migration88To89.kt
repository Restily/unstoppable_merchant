package io.horizontalsystems.walletkit.core.storage.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// The invoices of Merchant Mode.
object Migration88To89 : Migration(88, 89) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `MerchantInvoiceRecord` (`id` TEXT NOT NULL, `accountId` TEXT NOT NULL, " +
                "`reference` TEXT NOT NULL, `address` TEXT, `note` TEXT, `zatoshi` INTEGER NOT NULL, " +
                "`fiatCode` TEXT NOT NULL, `fiatAmount` TEXT NOT NULL, `rate` TEXT NOT NULL, " +
                "`rateIsManual` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `expiresAt` INTEGER NOT NULL, " +
                "`canceledAt` INTEGER, `receivedZatoshi` INTEGER NOT NULL, `confirmedZatoshi` INTEGER NOT NULL, " +
                "`firstPaymentAt` INTEGER, `minedHeight` INTEGER, `txIds` TEXT NOT NULL, PRIMARY KEY(`id`))"
        )
        db.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_MerchantInvoiceRecord_accountId` ON `MerchantInvoiceRecord` (`accountId`)"
        )
    }
}
