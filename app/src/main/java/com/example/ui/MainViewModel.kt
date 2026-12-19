package com.example.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.local.KasStabilDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.notification.WeeklyBackupNotifier
import com.example.data.repository.KasStabilRepository
import com.example.domain.BackupParseResult
import com.example.domain.BackupPayload
import com.example.domain.BackupPreview
import com.example.domain.BackupSerializer
import com.example.domain.BudgetCalculator
import com.example.domain.model.AppSettings
import com.example.domain.model.BudgetSnapshot
import com.example.domain.model.Category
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
    val snapshot: BudgetSnapshot = BudgetCalculator.computeSnapshot(
        transactions = emptyList(),
        fixedCosts = emptyList(),
        settings = AppSettings(),
        todayIso = DateUtils.todayIso()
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

    val uiState: StateFlow<KasStabilUiState> = combine(
        repository.settingsFlow,
        repository.categoriesFlow,
        repository.fixedCostsFlow,
        repository.transactionsFlow,
        combine(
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
    ) { settings, categories, fixedCosts, transactions, filters ->
        val snapshot = BudgetCalculator.computeSnapshot(
            transactions = transactions,
            fixedCosts = fixedCosts,
            settings = settings,
            todayIso = filters.todayIso
        )
        KasStabilUiState(
            isLoading = false,
            todayIso = filters.todayIso,
            settings = settings,
            categories = categories,
            fixedCosts = fixedCosts,
            transactions = transactions,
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
        dateIso: String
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
            createdAt = existingCreatedAt ?: DateUtils.nowUtcIso()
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
            _events.emit(
                UiEvent.ShowMessageRes(R.string.msg_transaction_deleted, showUndoDelete = true)
            )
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

    // Filters
    fun setHistoryPeriod(period: PeriodFilter) {
        _historyPeriod.value = period
    }

    fun shiftHistoryPeriod(direction: Int) {
        _historyAnchorDate.value = shiftDate(_historyAnchorDate.value, _historyPeriod.value, direction)
    }

    fun resetHistoryToToday() {
        _historyAnchorDate.value = _todayIso.value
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
            if (enabled) {
                WeeklyBackupNotifier.schedule(app)
            } else {
                WeeklyBackupNotifier.cancel(app)
            }
        }
    }

    // Backup / Restore JSON v1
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
            val (added, skipped) = repository.mergeBackup(pending.payload)
            _events.emit(
                UiEvent.ShowMessageRes(
                    R.string.backup_import_merge_success,
                    formatArgs = listOf(added, skipped)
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
            if (pending.payload.settings.backupReminderEnabled) {
                WeeklyBackupNotifier.schedule(app)
            } else {
                WeeklyBackupNotifier.cancel(app)
            }
            _events.emit(
                UiEvent.ShowMessageRes(
                    R.string.backup_import_replace_success,
                    formatArgs = listOf(pending.payload.transactions.size)
                )
            )
        }
    }
}
