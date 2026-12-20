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

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: String): TransactionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(transaction: TransactionEntity)

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTransactionsIgnore(transactions: List<TransactionEntity>): List<Long>

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: String)

    @Query("DELETE FROM transactions WHERE debtId = :debtId")
    suspend fun deleteTransactionsByDebtId(debtId: String)

    @Query("UPDATE transactions SET debtId = NULL WHERE debtId = :debtId")
    suspend fun clearDebtIdFromTransactions(debtId: String)

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()

    // Debts & Receivables
    @Query("SELECT * FROM debts ORDER BY createdAt DESC, person ASC")
    fun observeDebts(): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts")
    suspend fun getAllDebts(): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :id LIMIT 1")
    suspend fun getDebtById(id: String): DebtEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDebt(debt: DebtEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDebtsIgnore(debts: List<DebtEntity>): List<Long>

    @Query("DELETE FROM debts WHERE id = :id")
    suspend fun deleteDebtById(id: String)

    @Query("DELETE FROM debts")
    suspend fun deleteAllDebts()

    // Debt payments
    @Query("SELECT * FROM debt_payments ORDER BY date DESC, id ASC")
    fun observeDebtPayments(): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debt_payments")
    suspend fun getAllDebtPayments(): List<DebtPaymentEntity>

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId ORDER BY date DESC, id ASC")
    suspend fun getPaymentsForDebt(debtId: String): List<DebtPaymentEntity>

    @Query("SELECT * FROM debt_payments WHERE id = :id LIMIT 1")
    suspend fun getPaymentById(id: String): DebtPaymentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDebtPayment(payment: DebtPaymentEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDebtPaymentsIgnore(payments: List<DebtPaymentEntity>): List<Long>

    @Query("DELETE FROM debt_payments WHERE id = :id")
    suspend fun deleteDebtPaymentById(id: String)

    @Query("DELETE FROM debt_payments WHERE debtId = :debtId")
    suspend fun deletePaymentsByDebtId(debtId: String)

    @Query("UPDATE debt_payments SET transactionId = NULL WHERE transactionId = :transactionId")
    suspend fun clearTransactionLinkFromPayments(transactionId: String)

    @Query("DELETE FROM debt_payments")
    suspend fun deleteAllDebtPayments()

    // Atomic operations keeping debt/payment/transaction strictly synchronized
    @Transaction
    suspend fun saveDebtWithOptionalTransaction(
        debt: DebtEntity,
        linkedTransaction: TransactionEntity?
    ) {
        upsertDebt(debt)
        if (linkedTransaction != null) {
            upsertTransaction(linkedTransaction)
        }
    }

    @Transaction
    suspend fun savePaymentWithTransaction(
        updatedDebt: DebtEntity,
        payment: DebtPaymentEntity,
        linkedTransaction: TransactionEntity?
    ) {
        upsertDebt(updatedDebt)
        upsertDebtPayment(payment)
        if (linkedTransaction != null) {
            upsertTransaction(linkedTransaction)
        }
    }

    @Transaction
    suspend fun deletePaymentWithTransaction(
        updatedDebt: DebtEntity,
        paymentId: String,
        transactionId: String?
    ) {
        upsertDebt(updatedDebt)
        deleteDebtPaymentById(paymentId)
        if (transactionId != null) {
            deleteTransactionById(transactionId)
        }
    }

    @Transaction
    suspend fun deleteDebtWithTransactions(
        debtId: String,
        deleteLinkedTransactions: Boolean
    ) {
        deletePaymentsByDebtId(debtId)
        deleteDebtById(debtId)
        if (deleteLinkedTransactions) {
            deleteTransactionsByDebtId(debtId)
        } else {
            clearDebtIdFromTransactions(debtId)
        }
    }

    @Transaction
    suspend fun deleteTransactionAndUnlinkPayment(transactionId: String) {
        clearTransactionLinkFromPayments(transactionId)
        deleteTransactionById(transactionId)
    }

    // Atomic bulk operations for JSON import
    @Transaction
    suspend fun replaceAllData(
        categories: List<CategoryEntity>,
        fixedCosts: List<FixedCostEntity>,
        transactions: List<TransactionEntity>,
        debts: List<DebtEntity>,
        debtPayments: List<DebtPaymentEntity>
    ) {
        deleteAllDebtPayments()
        deleteAllDebts()
        deleteAllTransactions()
        deleteAllFixedCosts()
        deleteAllCategories()
        insertCategoriesIgnore(categories)
        insertFixedCostsIgnore(fixedCosts)
        insertTransactionsIgnore(transactions)
        insertDebtsIgnore(debts)
        insertDebtPaymentsIgnore(debtPayments)
    }

    @Transaction
    suspend fun mergeData(
        categories: List<CategoryEntity>,
        fixedCosts: List<FixedCostEntity>,
        transactions: List<TransactionEntity>,
        debts: List<DebtEntity>,
        debtPayments: List<DebtPaymentEntity>
    ): MergeCounts {
        insertCategoriesIgnore(categories)
        insertFixedCostsIgnore(fixedCosts)
        val txResults = insertTransactionsIgnore(transactions)
        val addedTx = txResults.count { it != -1L }
        val skippedTx = txResults.size - addedTx

        val debtResults = insertDebtsIgnore(debts)
        val addedDebts = debtResults.count { it != -1L }

        val paymentResults = insertDebtPaymentsIgnore(debtPayments)
        val addedPayments = paymentResults.count { it != -1L }

        return MergeCounts(
            addedTransactions = addedTx,
            skippedTransactions = skippedTx,
            addedDebts = addedDebts,
            addedPayments = addedPayments
        )
    }
}

data class MergeCounts(
    val addedTransactions: Int,
    val skippedTransactions: Int,
    val addedDebts: Int,
    val addedPayments: Int
)
