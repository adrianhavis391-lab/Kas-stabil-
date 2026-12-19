package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        CategoryEntity::class,
        FixedCostEntity::class,
        TransactionEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class KasStabilDatabase : RoomDatabase() {

    abstract fun dao(): KasStabilDao

    companion object {
        private const val DB_NAME = "kas_stabil.db"

        @Volatile
        private var INSTANCE: KasStabilDatabase? = null

        val DEFAULT_CATEGORIES = listOf(
            CategoryEntity(id = "cat-exp-makan", name = "Makan", type = "expense"),
            CategoryEntity(id = "cat-exp-bensin", name = "Bensin & Transport", type = "expense"),
            CategoryEntity(id = "cat-exp-jajan", name = "Kopi & Jajan", type = "expense"),
            CategoryEntity(id = "cat-exp-pulsa", name = "Pulsa & Data", type = "expense"),
            CategoryEntity(id = "cat-exp-kebutuhan", name = "Kebutuhan", type = "expense"),
            CategoryEntity(id = "cat-inc-upah", name = "Upah Harian", type = "income"),
            CategoryEntity(id = "cat-inc-bonus", name = "Bonus & Tips", type = "income"),
            CategoryEntity(id = "cat-inc-lain", name = "Lainnya", type = "income")
        )

        fun getInstance(context: Context): KasStabilDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    KasStabilDatabase::class.java,
                    DB_NAME
                )
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // Seed synchronously inside onCreate so default categories exist before first read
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
