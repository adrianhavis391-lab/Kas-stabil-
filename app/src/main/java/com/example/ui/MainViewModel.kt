package com.example.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.KasStabilDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.notification.DueReminderNotifier
import com.example.data.notification.WeeklyBackupNotifier
import com.example.data.repository.KasStabilRepository
import com.example.domain.BackupParseResult
import com.example.domain.BackupPayload
import com.example.domain.BackupPreview
import com.example.domain.BackupSerializer
import com.example.domain.BudgetCalculator
import com.example.domain.DebtCalculator
import com.example.domain.model.AppSettings
import com.example.domain.model.BudgetSnapshot
import com.example.domain.model.Category
import com.example.domain.model.DebtKind
import com.example.domain.model.DebtRecord
import com.example.domain.model.DebtStatus
import com.example.domain.model.FixedCost
import com.example.domain.model.HistoryViewMode
import com.example.domain.model.PeriodFilter
import com.example.domain.model.ThemeMode
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.domain.util.DateUtils
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

enum class AppDestination {
    HOME,
    HISTORY,
    SUMMARY,
    DEBTS,
    FIXED_COSTS,
    SETTINGS
}

data class PendingImportState(
    val payload: BackupPayload,
    val preview: BackupPreview
)

data class KasStabilUiState(
    val isLoading: Boolean = true,
    val todayIso: String = DateUtils.todayIso(),
    val settings: AppSettings = AppSettings(),
    val categories: List<Category> = emptyList(),
    val fixedCosts: List<FixedCost> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val debts: List<DebtRecord> = emptyList(),
    val dueDebtBadgeCount: Int = 0,
    val snapshot: BudgetSnapshot = BudgetCalculator.computeSnapshot(
        transactions = emptyList(),
        fixedCosts = emptyList(),
        settings = AppSettings(),
        todayIso = DateUtils.todayIso(),
        debts = emptyList()
    ),
    val historyPeriod: PeriodFilter = PeriodFilter.MONTHLY,
    val historyAnchorDate: String = DateUtils.todayIso(),
    val historySearchQuery: String = "",
    val summaryPeriod: PeriodFilter = PeriodFilter.WEEKLY,
    val summaryAnchorDate: String = DateUtils.todayIso(),
    val lastDeletedTransaction: Transaction? = null
)

sealed class UiEvent {
    data class ShowMessage(val message: String, val showUndoDelete: Boolean = false) : UiEvent()
    data class ShowMessageRes(
        @param:StringRes val resId: Int,
        val formatArgs: List<Any> = emptyList(),
        val showUndoDelete: Boolean = false
    ) : UiEvent()
    data class ImportError(val message: String) : UiEvent()
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val database = KasStabilDatabase.getInstance(application)
    private val prefsRepo = PreferencesRepository(application)
    private val repository = KasStabilRepository(database.dao(), prefsRepo)

    private val _todayIso = MutableStateFlow(DateUtils.todayIso())
    private val _historyPeriod = MutableStateFlow(PeriodFilter.MONTHLY)
    private val _historyAnchorDate = MutableStateFlow(DateUtils.todayIso())
    private val _historySearchQuery = MutableStateFlow("")
    private val _summaryPeriod = MutableStateFlow(PeriodFilter.WEEKLY)
    private val _summaryAnchorDate = MutableStateFlow(DateUtils.todayIso())
    private val _lastDeleted = MutableStateFlow<Transaction?>(null)

    private val _pendingImport = MutableStateFlow<PendingImportState?>(null)
    val pendingImport: StateFlow<PendingImportState?> = _pendingImport.asStateFlow()

    private val _importError = MutableStateFlow<String?>(null)
    val importError: StateFlow<String?> = _importError.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>()
    val events = _events.asSharedFlow()

    private val dataFlow = combine(
        repository.settingsFlow,
        repository.categoriesFlow,
        repository.fixedCostsFlow,
        repository.transactionsFlow,
        repository.debtsFlow
    ) { settings, categories, fixedCosts, transactions, debts ->
        DataBundle(settings, categories, fixedCosts, transactions, debts)
    }

    private val filterFlow = combine(
        _todayIso,
        _historyPeriod,
        _historyAnchorDate,
        _historySearchQuery,
        combine(_summaryPeriod, _summaryAnchorDate, _lastDeleted) { sp, sa, ld ->
            Triple(sp, sa, ld)
        }
    ) { today, hp, ha, hq, extra ->
        FilterBundle(today, hp, ha, hq, extra.first, extra.second, extra.third)
    }

    val uiState: StateFlow<KasStabilUiState> = combine(dataFlow, filterFlow) { data, filters ->
        val snapshot = BudgetCalculator.computeSnapshot(
            transactions = data.transactions,
            fixedCosts = data.fixedCosts,
            settings = data.settings,
            todayIso = filters.todayIso,
            debts = data.debts
        )
        val badgeCount = DebtCalculator.dueOrOverdueCount(data.debts, filters.todayIso)
        KasStabilUiState(
            isLoading = false,
            todayIso = filters.todayIso,
            settings = data.settings,
            categories = data.categories,
            fixedCosts = data.fixedCosts,
            transactions = data.transactions,
            debts = data.debts,
            dueDebtBadgeCount = badgeCount,
            snapshot = snapshot,
            historyPeriod = filters.historyPeriod,
            historyAnchorDate = filters.historyAnchorDate,
            historySearchQuery = filters.historySearchQuery,
            summaryPeriod = filters.summaryPeriod,
            summaryAnchorDate = filters.summaryAnchorDate,
            lastDeletedTransaction = filters.lastDeleted
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = KasStabilUiState()
    )

    private data class DataBundle(
        val settings: AppSettings,
        val categories: List<Category>,
        val fixedCosts: List<FixedCost>,
        val transactions: List<Transaction>,
        val debts: List<DebtRecord>
    )

    private data class FilterBundle(
        val todayIso: String,
        val historyPeriod: PeriodFilter,
        val historyAnchorDate: String,
        val historySearchQuery: String,
        val summaryPeriod: PeriodFilter,
        val summaryAnchorDate: String,
        val lastDeleted: Transaction?
    )

    fun refreshTodayDate() {
        val fresh = DateUtils.todayIso()
        if (fresh != _todayIso.value) {
            _todayIso.value = fresh
        }
    }

    // Transactions
    fun saveTransaction(
        existingId: String?,
        existingCreatedAt: String?,
        type: TransactionType,
        amount: Long,
        categoryId: String?,
        note: String,
        dateIso: String,
        debtId: String? = null
    ) {
        if (amount <= 0L) return
        val isEdit = existingId != null
        val tx = Transaction(
            id = existingId ?: UUID.randomUUID().toString(),
            date = dateIso,
            type = type,
            amount = amount,
            categoryId = categoryId,
            note = note.trim(),
            createdAt = existingCreatedAt ?: DateUtils.nowUtcIso(),
            debtId = debtId
        )
        viewModelScope.launch {
            repository.saveTransaction(tx)
            _events.emit(
                UiEvent.ShowMessageRes(
                    if (isEdit) R.string.msg_transaction_updated else R.string.msg_transaction_saved
                )
            )
        }
    }

    fun deleteTransaction(tx: Transaction) {
        viewModelScope.launch {
            _lastDeleted.value = tx
            repository.deleteTransaction(tx.id)
            val msgRes = if (tx.debtId != null) {
                R.string.msg_linked_tx_deleted
            } else {
                R.string.msg_transaction_deleted
            }
            _events.emit(UiEvent.ShowMessageRes(msgRes, showUndoDelete = tx.debtId == null))
        }
    }

    fun undoDeleteTransaction() {
        val tx = _lastDeleted.value ?: return
        viewModelScope.launch {
            _lastDeleted.value = null
            repository.saveTransaction(tx)
            _events.emit(UiEvent.ShowMessageRes(R.string.msg_transaction_restored))
        }
    }

    // Debts & Receivables
    fun saveDebt(
        existing: DebtRecord?,
        kind: DebtKind,
        person: String,
        totalAmount: Long,
        createdAtIso: String,
        dueDateIso: String?,
        note: String,
        recordAsTransaction: Boolean
    ) {
        val cleanPerson = person.trim()
        if (cleanPerson.isEmpty() || totalAmount <= 0L) return
        val isNew = existing == null
        val updatedStatus = if (existing != null) {
            val paid = existing.paidAmount
            when {
                paid >= totalAmount -> DebtStatus.PAID
                existing.status == DebtStatus.PAID -> DebtStatus.OPEN
                kind == DebtKind.DEBT && existing.status == DebtStatus.BAD -> DebtStatus.OPEN
                else -> existing.status
            }
        } else {
            DebtStatus.OPEN
        }
        val record = DebtRecord(
            id = existing?.id ?: UUID.randomUUID().toString(),
            kind = kind,
            person = cleanPerson,
            totalAmount = totalAmount,
            createdAt = createdAtIso,
            dueDate = dueDateIso?.takeIf { it.isNotBlank() },
            note = note.trim(),
            status = updatedStatus,
            payments = existing?.payments.orEmpty()
        )
        viewModelScope.launch {
            repository.saveDebtRecord(
                debt = record,
                createLinkedTransaction = isNew && recordAsTransaction,
                isNew = isNew,
                createdAtUtcIso = DateUtils.nowUtcIso()
            )
            _events.emit(UiEvent.ShowMessageRes(R.string.msg_debt_saved))
        }
    }

    fun deleteDebt(debtId: String, deleteLinkedTransactions: Boolean) {
        viewModelScope.launch {
            repository.deleteDebt(debtId, deleteLinkedTransactions)
            _events.emit(UiEvent.ShowMessageRes(R.string.msg_debt_deleted))
        }
    }

    fun setDebtStatus(debtId: String, newStatus: DebtStatus) {
        viewModelScope.launch {
            repository.updateDebtStatus(debtId, newStatus)
            _events.emit(UiEvent.ShowMessageRes(R.string.msg_debt_status_updated))
        }
    }

    fun addDebtPayment(debtId: String, amount: Long, dateIso: String, note: String) {
        if (amount <= 0L) return
        viewModelScope.launch {
            val result = repository.addDebtPayment(
                debtId = debtId,
                amount = amount,
                dateIso = dateIso,
                note = note,
                createdAtUtcIso = DateUtils.nowUtcIso()
            )
            result.onSuccess { updated ->
                val msg = if (updated.status == DebtStatus.PAID) {
                    R.string.msg_debt_paid_off
                } else {
                    R.string.msg_payment_saved
                }
                _events.emit(UiEvent.ShowMessageRes(msg))
            }
        }
    }

    fun updateDebtPayment(debtId: String, paymentId: String, amount: Long, dateIso: String, note: String) {
        if (amount <= 0L) return
        viewModelScope.launch {
            val result = repository.updateDebtPayment(
                debtId = debtId,
                paymentId = paymentId,
                amount = amount,
                dateIso = dateIso,
                note = note,
                fallbackCreatedAtUtcIso = DateUtils.nowUtcIso()
            )
            result.onSuccess { updated ->
                val msg = if (updated.status == DebtStatus.PAID) {
                    R.string.msg_debt_paid_off
                } else {
                    R.string.msg_payment_updated
                }
                _events.emit(UiEvent.ShowMessageRes(msg))
            }
        }
    }

    fun deleteDebtPayment(debtId: String, paymentId: String) {
        viewModelScope.launch {
            repository.deleteDebtPayment(debtId, paymentId)
            _events.emit(UiEvent.ShowMessageRes(R.string.msg_payment_deleted))
        }
    }

    // Filters
    fun setHistoryPeriod(period: PeriodFilter) {
        _historyPeriod.value = period
    }

    fun shiftHistoryPeriod(direction: Int) {
        _historyAnchorDate.value = shiftDate(_historyAnchorDate.value, _historyPeriod.value, direction)
    }

    fun setHistorySearchQuery(query: String) {
        _historySearchQuery.value = query
    }

    fun setSummaryPeriod(period: PeriodFilter) {
        _summaryPeriod.value = period
    }

    fun shiftSummaryPeriod(direction: Int) {
        _summaryAnchorDate.value = shiftDate(_summaryAnchorDate.value, _summaryPeriod.value, direction)
    }

    private fun shiftDate(anchor: String, period: PeriodFilter, direction: Int): String {
        val step = if (direction >= 0) 1 else -1
        return when (period) {
            PeriodFilter.DAILY -> DateUtils.addDays(anchor, step.toLong())
            PeriodFilter.WEEKLY -> DateUtils.addDays(anchor, (step * 7).toLong())
            PeriodFilter.MONTHLY -> DateUtils.addMonths(anchor, step)
        }
    }

    // Fixed Costs
    fun saveFixedCost(existingId: String?, name: String, monthlyAmount: Long) {
        val cleanName = name.trim()
        if (cleanName.isEmpty() || monthlyAmount <= 0L) return
        val item = FixedCost(
            id = existingId ?: UUID.randomUUID().toString(),
            name = cleanName,
            monthlyAmount = monthlyAmount
        )
        viewModelScope.launch {
            repository.saveFixedCost(item)
        }
    }

    fun deleteFixedCost(id: String) {
        viewModelScope.launch {
            repository.deleteFixedCost(id)
        }
    }

    // Categories
    fun addCategory(name: String, type: TransactionType) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return
        val item = Category(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            type = type
        )
        viewModelScope.launch {
            repository.saveCategory(item)
        }
    }

    fun deleteCategory(id: String) {
        viewModelScope.launch {
            repository.deleteCategory(id)
        }
    }

    // Settings
    fun setTheme(theme: ThemeMode) {
        viewModelScope.launch { repository.setTheme(theme) }
    }

    fun toggleQuickTheme(currentlyDark: Boolean) {
        val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        setTheme(next)
    }

    fun setHistoryViewMode(mode: HistoryViewMode) {
        viewModelScope.launch { repository.setHistoryView(mode) }
    }

    fun setInitialBalance(balance: Long) {
        viewModelScope.launch { repository.setInitialBalance(balance.coerceAtLeast(0L)) }
    }

    fun setBufferPercent(percent: Int) {
        viewModelScope.launch { repository.setBufferPercent(percent.coerceIn(0, 100)) }
    }

    fun setBufferTargetDays(days: Int) {
        viewModelScope.launch { repository.setBufferTargetDays(days.coerceIn(1, 365)) }
    }

    fun setBackupReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBackupReminderEnabled(enabled)
            val app = getApplication<Application>()
            if (enabled && WeeklyBackupNotifier.hasNotificationPermission(app)) {
                WeeklyBackupNotifier.schedule(app)
            } else {
                WeeklyBackupNotifier.cancel(app)
            }
        }
    }

    fun setDueReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setDueReminderEnabled(enabled)
            val app = getApplication<Application>()
            if (enabled) {
                DueReminderNotifier.rescheduleAll(
                    context = app,
                    debts = uiState.value.debts,
                    todayIso = _todayIso.value,
                    enabled = true
                )
            } else {
                DueReminderNotifier.cancelAll(app)
            }
        }
    }

    // Backup / Restore JSON v2 (with automatic v1 migration)
    suspend fun buildBackupJson(): String = repository.buildExportJson()

    fun suggestedBackupFileName(): String = BackupSerializer.exportFileName(_todayIso.value)

    fun notifyMessage(message: String) {
        viewModelScope.launch { _events.emit(UiEvent.ShowMessage(message)) }
    }

    fun inspectImportJson(rawJson: String) {
        when (val result = BackupSerializer.parseAndValidate(rawJson)) {
            is BackupParseResult.Success -> {
                _pendingImport.value = PendingImportState(
                    payload = result.payload,
                    preview = result.preview
                )
            }
            is BackupParseResult.Error -> {
                _importError.value = result.message
            }
        }
    }

    fun dismissImportPreview() {
        _pendingImport.value = null
    }

    fun dismissImportError() {
        _importError.value = null
    }

    fun confirmImportMerge() {
        val pending = _pendingImport.value ?: return
        _pendingImport.value = null
        viewModelScope.launch {
            val counts = repository.mergeBackup(pending.payload)
            _events.emit(
                UiEvent.ShowMessageRes(
                    R.string.backup_import_merge_success,
                    formatArgs = listOf(
                        counts.addedTransactions,
                        counts.addedDebts,
                        counts.skippedTransactions
                    )
                )
            )
        }
    }

    fun confirmImportReplace() {
        val pending = _pendingImport.value ?: return
        _pendingImport.value = null
        viewModelScope.launch {
            repository.replaceAllWithBackup(pending.payload)
            val app = getApplication<Application>()
            val hasPermission = WeeklyBackupNotifier.hasNotificationPermission(app)
            if (pending.payload.settings.backupReminderEnabled && hasPermission) {
                WeeklyBackupNotifier.schedule(app)
            } else {
                WeeklyBackupNotifier.cancel(app)
            }
            DueReminderNotifier.rescheduleAll(
                context = app,
                debts = pending.payload.debts,
                todayIso = _todayIso.value,
                enabled = pending.payload.settings.dueReminderEnabled && hasPermission
            )
            _events.emit(
                UiEvent.ShowMessageRes(
                    R.string.backup_import_replace_success,
                    formatArgs = listOf(
                        pending.payload.transactions.size,
                        pending.payload.debts.size
                    )
                )
            )
        }
    }
}
