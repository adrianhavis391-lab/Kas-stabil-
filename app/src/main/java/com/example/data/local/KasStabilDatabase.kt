package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.domain.model.DefaultCategoryIds

@Database(
    entities = [
        CategoryEntity::class,
        FixedCostEntity::class,
        TransactionEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class KasStabilDatabase : RoomDatabase() {

    abstract fun dao(): KasStabilDao

    companion object {
        private const val DB_NAME = "kas_stabil.db"

        @Volatile
        private var INSTANCE: KasStabilDatabase? = null

        val DEBT_CATEGORIES = listOf(
            CategoryEntity(id = DefaultCategoryIds.INCOME_DEBT, name = "Hutang", type = "income"),
            CategoryEntity(id = DefaultCategoryIds.EXPENSE_RECEIVABLE, name = "Piutang", type = "expense"),
            CategoryEntity(id = DefaultCategoryIds.EXPENSE_PAY_DEBT, name = "Bayar Hutang", type = "expense"),
            CategoryEntity(id = DefaultCategoryIds.INCOME_RECEIVE_RECEIVABLE, name = "Terima Piutang", type = "income")
        )

        val DEFAULT_CATEGORIES = listOf(
            CategoryEntity(id = "cat-exp-makan", name = "Makan", type = "expense"),
            CategoryEntity(id = "cat-exp-bensin", name = "Bensin & Transport", type = "expense"),
            CategoryEntity(id = "cat-exp-jajan", name = "Kopi & Jajan", type = "expense"),
            CategoryEntity(id = "cat-exp-pulsa", name = "Pulsa & Data", type = "expense"),
            CategoryEntity(id = "cat-exp-kebutuhan", name = "Kebutuhan", type = "expense"),
            CategoryEntity(id = "cat-inc-upah", name = "Upah Harian", type = "income"),
            CategoryEntity(id = "cat-inc-bonus", name = "Bonus & Tips", type = "income"),
            CategoryEntity(id = "cat-inc-lain", name = "Lainnya", type = "income")
        ) + DEBT_CATEGORIES

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `transactions` ADD COLUMN `debtId` TEXT")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_debtId` ON `transactions` (`debtId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `debts` (
                        `id` TEXT NOT NULL,
                        `kind` TEXT NOT NULL,
                        `person` TEXT NOT NULL,
                        `totalAmount` INTEGER NOT NULL,
                        `createdAt` TEXT NOT NULL,
                        `dueDate` TEXT,
                        `note` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `debt_payments` (
                        `id` TEXT NOT NULL,
                        `debtId` TEXT NOT NULL,
                        `date` TEXT NOT NULL,
                        `amount` INTEGER NOT NULL,
                        `note` TEXT NOT NULL,
                        `transactionId` TEXT,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_debt_payments_debtId` ON `debt_payments` (`debtId`)")
                DEBT_CATEGORIES.forEach { cat ->
                    val cv = ContentValues().apply {
                        put("id", cat.id)
                        put("name", cat.name)
                        put("type", cat.type)
                    }
                    db.insert("categories", SQLiteDatabase.CONFLICT_IGNORE, cv)
                }
            }
        }

        fun getInstance(context: Context): KasStabilDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KasStabilDatabase::class.java,
                    DB_NAME
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            DEFAULT_CATEGORIES.forEach { cat ->
                                val cv = ContentValues().apply {
                                    put("id", cat.id)
                                    put("name", cat.name)
                                    put("type", cat.type)
                                }
                                db.insert("categories", SQLiteDatabase.CONFLICT_IGNORE, cv)
                            }
                        }
                    })
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
