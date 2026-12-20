package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppSettings
import com.example.domain.model.HistoryViewMode
import com.example.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kasStabilDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kas_stabil_prefs"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val THEME = stringPreferencesKey("theme")
        val HISTORY_VIEW = stringPreferencesKey("history_view")
        val BUFFER_PERCENT = intPreferencesKey("buffer_percent")
        val BUFFER_TARGET_DAYS = intPreferencesKey("buffer_target_days")
        val INITIAL_BALANCE = longPreferencesKey("initial_balance")
        val BACKUP_REMINDER_ENABLED = booleanPreferencesKey("backup_reminder_enabled")
        val DUE_REMINDER_ENABLED = booleanPreferencesKey("due_reminder_enabled")
    }

    val settingsFlow: Flow<AppSettings> = context.kasStabilDataStore.data.map { prefs ->
        AppSettings(
            language = prefs[Keys.LANGUAGE] ?: "id",
            theme = ThemeMode.fromWire(prefs[Keys.THEME]),
            historyView = HistoryViewMode.fromWire(prefs[Keys.HISTORY_VIEW]),
            bufferPercent = (prefs[Keys.BUFFER_PERCENT] ?: 10).coerceIn(0, 100),
            bufferTargetDays = (prefs[Keys.BUFFER_TARGET_DAYS] ?: 14).coerceAtLeast(1),
            initialBalance = prefs[Keys.INITIAL_BALANCE] ?: 0L,
            backupReminderEnabled = prefs[Keys.BACKUP_REMINDER_ENABLED] ?: true,
            dueReminderEnabled = prefs[Keys.DUE_REMINDER_ENABLED] ?: true
        )
    }

    suspend fun setTheme(theme: ThemeMode) {
        context.kasStabilDataStore.edit { it[Keys.THEME] = theme.wireValue }
    }

    suspend fun setLanguage(language: String) {
        context.kasStabilDataStore.edit { it[Keys.LANGUAGE] = language }
    }

    suspend fun setHistoryView(mode: HistoryViewMode) {
        context.kasStabilDataStore.edit { it[Keys.HISTORY_VIEW] = mode.wireValue }
    }

    suspend fun setBufferPercent(percent: Int) {
        context.kasStabilDataStore.edit { it[Keys.BUFFER_PERCENT] = percent.coerceIn(0, 100) }
    }

    suspend fun setBufferTargetDays(days: Int) {
        context.kasStabilDataStore.edit { it[Keys.BUFFER_TARGET_DAYS] = days.coerceAtLeast(1) }
    }

    suspend fun setInitialBalance(balance: Long) {
        context.kasStabilDataStore.edit { it[Keys.INITIAL_BALANCE] = balance.coerceAtLeast(0L) }
    }

    suspend fun setBackupReminderEnabled(enabled: Boolean) {
        context.kasStabilDataStore.edit { it[Keys.BACKUP_REMINDER_ENABLED] = enabled }
    }

    suspend fun setDueReminderEnabled(enabled: Boolean) {
        context.kasStabilDataStore.edit { it[Keys.DUE_REMINDER_ENABLED] = enabled }
    }

    suspend fun applySettings(settings: AppSettings) {
        context.kasStabilDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = settings.language
            prefs[Keys.THEME] = settings.theme.wireValue
            prefs[Keys.HISTORY_VIEW] = settings.historyView.wireValue
            prefs[Keys.BUFFER_PERCENT] = settings.bufferPercent.coerceIn(0, 100)
            prefs[Keys.BUFFER_TARGET_DAYS] = settings.bufferTargetDays.coerceAtLeast(1)
            prefs[Keys.INITIAL_BALANCE] = settings.initialBalance.coerceAtLeast(0L)
            prefs[Keys.BACKUP_REMINDER_ENABLED] = settings.backupReminderEnabled
            prefs[Keys.DUE_REMINDER_ENABLED] = settings.dueReminderEnabled
        }
    }
}
