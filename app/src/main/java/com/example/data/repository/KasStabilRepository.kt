package com.example.data.repository

import com.example.data.local.KasStabilDao
import com.example.data.local.PreferencesRepository
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.domain.BackupPayload
import com.example.domain.BackupSerializer
import com.example.domain.model.AppSettings
import com.example.domain.model.Category
import com.example.domain.model.FixedCost
import com.example.domain.model.HistoryViewMode
import com.example.domain.model.ThemeMode
import com.example.domain.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class KasStabilRepository(
    private val dao: KasStabilDao,
    private val preferences: PreferencesRepository
) {
    val transactionsFlow: Flow<List<Transaction>> =
        dao.observeTransactions().map { list -> list.map { it.toDomain() } }

    val categoriesFlow: Flow<List<Category>> =
        dao.observeCategories().map { list -> list.map { it.toDomain() } }

    val fixedCostsFlow: Flow<List<FixedCost>> =
        dao.observeFixedCosts().map { list -> list.map { it.toDomain() } }

    val settingsFlow: Flow<AppSettings> = preferences.settingsFlow

    suspend fun saveTransaction(transaction: Transaction) {
        dao.upsertTransaction(transaction.toEntity())
    }

    suspend fun deleteTransaction(id: String) {
        dao.deleteTransactionById(id)
    }

    suspend fun saveCategory(category: Category) {
        dao.upsertCategory(category.toEntity())
    }

    suspend fun deleteCategory(id: String) {
        dao.clearCategoryFromTransactions(id)
        dao.deleteCategoryById(id)
    }

    suspend fun saveFixedCost(fixedCost: FixedCost) {
        dao.upsertFixedCost(fixedCost.toEntity())
    }

    suspend fun deleteFixedCost(id: String) {
        dao.deleteFixedCostById(id)
    }

    suspend fun setTheme(theme: ThemeMode) = preferences.setTheme(theme)
    suspend fun setLanguage(language: String) = preferences.setLanguage(language)
    suspend fun setHistoryView(mode: HistoryViewMode) = preferences.setHistoryView(mode)
    suspend fun setBufferPercent(percent: Int) = preferences.setBufferPercent(percent)
    suspend fun setBufferTargetDays(days: Int) = preferences.setBufferTargetDays(days)
    suspend fun setInitialBalance(balance: Long) = preferences.setInitialBalance(balance)
    suspend fun setBackupReminderEnabled(enabled: Boolean) =
        preferences.setBackupReminderEnabled(enabled)

    suspend fun buildExportJson(): String {
        val settings = preferences.settingsFlow.first()
        val categories = dao.getAllCategories().map { it.toDomain() }
        val fixedCosts = dao.getAllFixedCosts().map { it.toDomain() }
        val transactions = dao.getAllTransactions().map { it.toDomain() }
        return BackupSerializer.encode(
            settings = settings,
            categories = categories,
            fixedCosts = fixedCosts,
            transactions = transactions
        )
    }

    /**
     * Merges incoming backup skipping duplicate UUIDs.
     * Returns Pair(addedTransactions, skippedTransactions).
     */
    suspend fun mergeBackup(payload: BackupPayload): Pair<Int, Int> {
        return dao.mergeData(
            categories = payload.categories.map { it.toEntity() },
            fixedCosts = payload.fixedCosts.map { it.toEntity() },
            transactions = payload.transactions.map { it.toEntity() }
        )
    }

    suspend fun replaceAllWithBackup(payload: BackupPayload) {
        dao.replaceAllData(
            categories = payload.categories.map { it.toEntity() },
            fixedCosts = payload.fixedCosts.map { it.toEntity() },
            transactions = payload.transactions.map { it.toEntity() }
        )
        preferences.applySettings(payload.settings)
    }
}
