package com.example.data.repository

import com.example.data.local.KasStabilDao
import com.example.data.local.KasStabilDatabase
import com.example.data.local.MergeCounts
import com.example.data.local.PreferencesRepository
import com.example.data.local.toDomain
import com.example.data.local.toEntity
import com.example.domain.BackupPayload
import com.example.domain.BackupSerializer
import com.example.domain.DebtTransactionSync
import com.example.domain.model.AppSettings
import com.example.domain.model.Category
import com.example.domain.model.DebtKind
import com.example.domain.model.DebtPayment
import com.example.domain.model.DebtRecord
import com.example.domain.model.DebtStatus
import com.example.domain.model.FixedCost
import com.example.domain.model.HistoryViewMode
import com.example.domain.model.ThemeMode
import com.example.domain.model.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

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

    val debtsFlow: Flow<List<DebtRecord>> = combine(
        dao.observeDebts(),
        dao.observeDebtPayments()
    ) { debtEntities, paymentEntities ->
        val paymentsByDebt = paymentEntities.map { it.toDomain() }.groupBy { it.debtId }
        debtEntities.map { entity ->
            entity.toDomain(paymentsByDebt[entity.id].orEmpty())
        }
    }

    val settingsFlow: Flow<AppSettings> = preferences.settingsFlow

    suspend fun saveTransaction(transaction: Transaction) {
        dao.upsertTransaction(transaction.toEntity())
    }

    suspend fun deleteTransaction(id: String) {
        dao.deleteTransactionAndUnlinkPayment(id)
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

    suspend fun ensureDefaultDebtCategories() {
        dao.insertCategoriesIgnore(KasStabilDatabase.DEBT_CATEGORIES)
    }

    suspend fun saveDebtRecord(
        debt: DebtRecord,
        createLinkedTransaction: Boolean,
        isNew: Boolean,
        createdAtUtcIso: String
    ) {
        ensureDefaultDebtCategories()
        val linkedTx = if (isNew && createLinkedTransaction) {
            DebtTransactionSync.buildInitialTransaction(
                debt = debt,
                transactionId = UUID.randomUUID().toString(),
                createdAtUtcIso = createdAtUtcIso
            ).toEntity()
        } else {
            null
        }
        dao.saveDebtWithOptionalTransaction(
            debt = debt.toEntity(),
            linkedTransaction = linkedTx
        )
    }

    suspend fun updateDebtStatus(debtId: String, newStatus: DebtStatus) {
        val current = dao.getDebtById(debtId) ?: return
        val payments = dao.getPaymentsForDebt(debtId).map { it.toDomain() }
        val kind = DebtKind.fromWire(current.kind) ?: DebtKind.DEBT
        val safeStatus = when {
            payments.sumOf { it.amount } >= current.totalAmount -> DebtStatus.PAID
            kind == DebtKind.DEBT && newStatus == DebtStatus.BAD -> DebtStatus.OPEN
            else -> newStatus
        }
        dao.upsertDebt(current.copy(status = safeStatus.wireValue))
    }

    suspend fun addDebtPayment(
        debtId: String,
        amount: Long,
        dateIso: String,
        note: String,
        createdAtUtcIso: String
    ): Result<DebtRecord> {
        ensureDefaultDebtCategories()
        val debtEntity = dao.getDebtById(debtId)
            ?: return Result.failure(IllegalArgumentException("DEBT_NOT_FOUND"))
        val currentPayments = dao.getPaymentsForDebt(debtId).map { it.toDomain() }
        val debt = debtEntity.toDomain(currentPayments)

        val payment = DebtPayment(
            id = UUID.randomUUID().toString(),
            debtId = debtId,
            date = dateIso,
            amount = amount,
            note = note.trim()
        )
        val syncResult = DebtTransactionSync.applyAddPayment(
            debt = debt,
            payment = payment,
            existingTransactions = emptyList(),
            createLinkedTransaction = true,
            newTransactionId = UUID.randomUUID().toString(),
            createdAtUtcIso = createdAtUtcIso
        ).getOrElse { return Result.failure(it) }

        val savedPayment = syncResult.updatedDebt.payments.first { it.id == payment.id }
        dao.savePaymentWithTransaction(
            updatedDebt = syncResult.updatedDebt.toEntity(),
            payment = savedPayment.toEntity(),
            linkedTransaction = syncResult.changedTransaction?.toEntity()
        )
        return Result.success(syncResult.updatedDebt)
    }

    suspend fun updateDebtPayment(
        debtId: String,
        paymentId: String,
        amount: Long,
        dateIso: String,
        note: String,
        fallbackCreatedAtUtcIso: String
    ): Result<DebtRecord> {
        ensureDefaultDebtCategories()
        val debtEntity = dao.getDebtById(debtId)
            ?: return Result.failure(IllegalArgumentException("DEBT_NOT_FOUND"))
        val currentPayments = dao.getPaymentsForDebt(debtId).map { it.toDomain() }
        val debt = debtEntity.toDomain(currentPayments)
        val oldPayment = currentPayments.firstOrNull { it.id == paymentId }
            ?: return Result.failure(IllegalArgumentException("PAYMENT_NOT_FOUND"))

        val existingLinkedTx = oldPayment.transactionId?.let { txId ->
            dao.getTransactionById(txId)?.toDomain()
        }
        val syncResult = DebtTransactionSync.applyUpdatePayment(
            debt = debt,
            updatedPayment = oldPayment.copy(date = dateIso, amount = amount, note = note.trim()),
            existingTransactions = listOfNotNull(existingLinkedTx),
            fallbackCreatedAtUtcIso = fallbackCreatedAtUtcIso
        ).getOrElse { return Result.failure(it) }

        val savedPayment = syncResult.updatedDebt.payments.first { it.id == paymentId }
        dao.savePaymentWithTransaction(
            updatedDebt = syncResult.updatedDebt.toEntity(),
            payment = savedPayment.toEntity(),
            linkedTransaction = syncResult.changedTransaction?.toEntity()
        )
        return Result.success(syncResult.updatedDebt)
    }

    suspend fun deleteDebtPayment(debtId: String, paymentId: String): DebtRecord? {
        val debtEntity = dao.getDebtById(debtId) ?: return null
        val currentPayments = dao.getPaymentsForDebt(debtId).map { it.toDomain() }
        val debt = debtEntity.toDomain(currentPayments)
        val syncResult = DebtTransactionSync.applyDeletePayment(
            debt = debt,
            paymentId = paymentId,
            existingTransactions = emptyList()
        )
        dao.deletePaymentWithTransaction(
            updatedDebt = syncResult.updatedDebt.toEntity(),
            paymentId = paymentId,
            transactionId = syncResult.removedTransactionId
        )
        return syncResult.updatedDebt
    }

    suspend fun deleteDebt(debtId: String, deleteLinkedTransactions: Boolean) {
        dao.deleteDebtWithTransactions(debtId, deleteLinkedTransactions)
    }

    suspend fun setTheme(theme: ThemeMode) = preferences.setTheme(theme)
    suspend fun setLanguage(language: String) = preferences.setLanguage(language)
    suspend fun setHistoryView(mode: HistoryViewMode) = preferences.setHistoryView(mode)
    suspend fun setBufferPercent(percent: Int) = preferences.setBufferPercent(percent)
    suspend fun setBufferTargetDays(days: Int) = preferences.setBufferTargetDays(days)
    suspend fun setInitialBalance(balance: Long) = preferences.setInitialBalance(balance)
    suspend fun setBackupReminderEnabled(enabled: Boolean) =
        preferences.setBackupReminderEnabled(enabled)
    suspend fun setDueReminderEnabled(enabled: Boolean) =
        preferences.setDueReminderEnabled(enabled)

    suspend fun buildExportJson(): String {
        val settings = preferences.settingsFlow.first()
        val categories = dao.getAllCategories().map { it.toDomain() }
        val fixedCosts = dao.getAllFixedCosts().map { it.toDomain() }
        val transactions = dao.getAllTransactions().map { it.toDomain() }
        val paymentsByDebt = dao.getAllDebtPayments().map { it.toDomain() }.groupBy { it.debtId }
        val debts = dao.getAllDebts().map { it.toDomain(paymentsByDebt[it.id].orEmpty()) }
        return BackupSerializer.encode(
            settings = settings,
            categories = categories,
            fixedCosts = fixedCosts,
            transactions = transactions,
            debts = debts
        )
    }

    /**
     * Merges incoming backup skipping duplicate IDs across categories, fixed costs,
     * transactions, debts, and nested payments.
     */
    suspend fun mergeBackup(payload: BackupPayload): MergeCounts {
        ensureDefaultDebtCategories()
        val existingCats = dao.getAllCategories().map { it.toDomain() }
        val existingFixed = dao.getAllFixedCosts().map { it.toDomain() }
        val existingTxs = dao.getAllTransactions().map { it.toDomain() }
        val existingPaymentsByDebt = dao.getAllDebtPayments().map { it.toDomain() }.groupBy { it.debtId }
        val existingDebts = dao.getAllDebts().map { it.toDomain(existingPaymentsByDebt[it.id].orEmpty()) }

        val merged = BackupSerializer.mergeData(
            existingCategories = existingCats,
            existingFixedCosts = existingFixed,
            existingTransactions = existingTxs,
            existingDebts = existingDebts,
            incoming = payload
        )

        // Update any existing debts that received newly merged non-duplicate payments
        val existingDebtIds = existingDebts.mapTo(HashSet()) { it.id }
        val newOrUpdatedDebts = merged.debts.filter { mergedDebt ->
            mergedDebt.id !in existingDebtIds ||
                mergedDebt.payments.size != existingPaymentsByDebt[mergedDebt.id].orEmpty().size
        }
        val mergedPayments = merged.debts.flatMap { it.payments }

        val counts = dao.mergeData(
            categories = payload.categories.map { it.toEntity() },
            fixedCosts = payload.fixedCosts.map { it.toEntity() },
            transactions = payload.transactions.map { it.toEntity() },
            debts = merged.debts.filter { it.id !in existingDebtIds }.map { it.toEntity() },
            debtPayments = mergedPayments.map { it.toEntity() }
        )
        // Persist recomputed status for pre-existing debts that gained payments
        for (updated in newOrUpdatedDebts) {
            if (updated.id in existingDebtIds) {
                dao.upsertDebt(updated.toEntity())
            }
        }
        return counts
    }

    suspend fun replaceAllWithBackup(payload: BackupPayload) {
        val allPayments = payload.debts.flatMap { it.payments }.map { it.toEntity() }
        dao.replaceAllData(
            categories = payload.categories.map { it.toEntity() },
            fixedCosts = payload.fixedCosts.map { it.toEntity() },
            transactions = payload.transactions.map { it.toEntity() },
            debts = payload.debts.map { it.toEntity() },
            debtPayments = allPayments
        )
        ensureDefaultDebtCategories()
        preferences.applySettings(payload.settings)
    }
}
