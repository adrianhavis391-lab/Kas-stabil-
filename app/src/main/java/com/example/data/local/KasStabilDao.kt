package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface KasStabilDao {

    // Categories
    @Query("SELECT * FROM categories ORDER BY type ASC, name ASC")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun getAllCategories(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategoriesIgnore(categories: List<CategoryEntity>): List<Long>

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategoryById(id: String)

    @Query("UPDATE transactions SET categoryId = NULL WHERE categoryId = :categoryId")
    suspend fun clearCategoryFromTransactions(categoryId: String)

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()

    // Fixed costs
    @Query("SELECT * FROM fixed_costs ORDER BY monthlyAmount DESC, name ASC")
    fun observeFixedCosts(): Flow<List<FixedCostEntity>>

    @Query("SELECT * FROM fixed_costs")
    suspend fun getAllFixedCosts(): List<FixedCostEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFixedCost(fixedCost: FixedCostEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFixedCostsIgnore(fixedCosts: List<FixedCostEntity>): List<Long>

    @Query("DELETE FROM fixed_costs WHERE id = :id")
    suspend fun deleteFixedCostById(id: String)

    @Query("DELETE FROM fixed_costs")
    suspend fun deleteAllFixedCosts()

    // Transactions
    @Query("SELECT * FROM transactions ORDER BY date DESC, createdAt DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactions(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(transaction: TransactionEntity)

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactionsIgnore(transactions: List<TransactionEntity>): List<Long>

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: String)

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()

    // Atomic bulk operations for JSON import
    @Transaction
    suspend fun replaceAllData(
        categories: List<CategoryEntity>,
        fixedCosts: List<FixedCostEntity>,
        transactions: List<TransactionEntity>
    ) {
        deleteAllTransactions()
        deleteAllFixedCosts()
        deleteAllCategories()
        insertCategoriesIgnore(categories)
        insertFixedCostsIgnore(fixedCosts)
        insertTransactionsIgnore(transactions)
    }

    @Transaction
    suspend fun mergeData(
        categories: List<CategoryEntity>,
        fixedCosts: List<FixedCostEntity>,
        transactions: List<TransactionEntity>
    ): Pair<Int, Int> {
        insertCategoriesIgnore(categories)
        insertFixedCostsIgnore(fixedCosts)
        val results = insertTransactionsIgnore(transactions)
        val inserted = results.count { it != -1L }
        val skipped = results.size - inserted
        return inserted to skipped
    }
}
