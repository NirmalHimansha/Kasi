package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AccountDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.CreditCardDetailDao
import com.example.data.local.dao.DebtDao
import com.example.data.local.dao.LoanDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CreditCardDetailEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.LoanInstallmentEntity
import com.example.data.local.entity.TransactionEntity

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        CreditCardDetailEntity::class,
        LoanEntity::class,
        LoanInstallmentEntity::class,
        DebtEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(KasiConverters::class)
abstract class KasiDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun creditCardDetailDao(): CreditCardDetailDao
    abstract fun loanDao(): LoanDao
    abstract fun debtDao(): DebtDao

    companion object {
        const val DB_NAME = "kasi.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `credit_card_details` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `accountId` INTEGER NOT NULL,
                        `creditLimitCents` INTEGER NOT NULL,
                        `statementDay` INTEGER NOT NULL,
                        `dueDay` INTEGER NOT NULL,
                        `minPaymentBps` INTEGER NOT NULL,
                        `defaultPaymentAccountId` INTEGER,
                        `issuerName` TEXT NOT NULL,
                        `lastFourDigits` TEXT NOT NULL,
                        FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`defaultPaymentAccountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_credit_card_details_accountId` ON `credit_card_details` (`accountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_credit_card_details_defaultPaymentAccountId` ON `credit_card_details` (`defaultPaymentAccountId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `loans` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `lenderName` TEXT NOT NULL,
                        `currency` TEXT NOT NULL,
                        `principalCents` INTEGER NOT NULL,
                        `annualRateBps` INTEGER NOT NULL,
                        `method` TEXT NOT NULL,
                        `termMonths` INTEGER NOT NULL,
                        `startDateEpochDay` INTEGER NOT NULL,
                        `installmentCents` INTEGER NOT NULL,
                        `dueDay` INTEGER NOT NULL,
                        `disbursementAccountId` INTEGER,
                        `linkedCardAccountId` INTEGER,
                        `isExistingOpening` INTEGER NOT NULL,
                        `openingOutstandingCents` INTEGER NOT NULL,
                        `isClosed` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`disbursementAccountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                        FOREIGN KEY(`linkedCardAccountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loans_disbursementAccountId` ON `loans` (`disbursementAccountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loans_linkedCardAccountId` ON `loans` (`linkedCardAccountId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `loan_installments` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `loanId` INTEGER NOT NULL,
                        `installmentNumber` INTEGER NOT NULL,
                        `dueDateEpochDay` INTEGER NOT NULL,
                        `principalCents` INTEGER NOT NULL,
                        `interestCents` INTEGER NOT NULL,
                        `isUserEdited` INTEGER NOT NULL,
                        `paidGroupId` TEXT,
                        `status` TEXT NOT NULL,
                        FOREIGN KEY(`loanId`) REFERENCES `loans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_installments_loanId` ON `loan_installments` (`loanId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loan_installments_dueDateEpochDay` ON `loan_installments` (`dueDateEpochDay`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `debts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `personName` TEXT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `currency` TEXT NOT NULL,
                        `amountCents` INTEGER NOT NULL,
                        `accountId` INTEGER,
                        `dateEpochDay` INTEGER NOT NULL,
                        `dueDateEpochDay` INTEGER,
                        `isExistingOpening` INTEGER NOT NULL,
                        `writeOffCents` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_accountId` ON `debts` (`accountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_personName` ON `debts` (`personName`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_debts_dueDateEpochDay` ON `debts` (`dueDateEpochDay`)")
            }
        }
    }
}
