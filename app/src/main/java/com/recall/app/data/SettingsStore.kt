package com.recall.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

object ThemeMode {
    const val SYSTEM = 0
    const val LIGHT = 1
    const val DARK = 2
}

data class Settings(
    val reminderHour: Int = 7,
    val reminderMinute: Int = 0,
    /** true = one summary plus an individual notification per due topic (max 5). */
    val individualReminders: Boolean = false,
    val themeMode: Int = ThemeMode.SYSTEM,
    val autoBackup: Boolean = true,
    val lastSummaryDay: Long = -1,
    val lastAutoBackupDay: Long = -1,
)

class SettingsStore(context: Context) {
    private val store = context.applicationContext.dataStore

    private object Keys {
        val hour = intPreferencesKey("reminder_hour")
        val minute = intPreferencesKey("reminder_minute")
        val individual = booleanPreferencesKey("individual_reminders")
        val theme = intPreferencesKey("theme_mode")
        val autoBackup = booleanPreferencesKey("auto_backup")
        val lastSummary = longPreferencesKey("last_summary_day")
        val lastBackup = longPreferencesKey("last_auto_backup_day")
    }

    val flow: Flow<Settings> = store.data.map { p ->
        Settings(
            reminderHour = p[Keys.hour] ?: 7,
            reminderMinute = p[Keys.minute] ?: 0,
            individualReminders = p[Keys.individual] ?: false,
            themeMode = p[Keys.theme] ?: ThemeMode.SYSTEM,
            autoBackup = p[Keys.autoBackup] ?: true,
            lastSummaryDay = p[Keys.lastSummary] ?: -1L,
            lastAutoBackupDay = p[Keys.lastBackup] ?: -1L,
        )
    }

    suspend fun current(): Settings = flow.first()

    suspend fun setReminderTime(hour: Int, minute: Int) = store.edit {
        it[Keys.hour] = hour.coerceIn(0, 23)
        it[Keys.minute] = minute.coerceIn(0, 59)
    }

    suspend fun setIndividualReminders(value: Boolean) = store.edit { it[Keys.individual] = value }
    suspend fun setThemeMode(value: Int) = store.edit { it[Keys.theme] = value }
    suspend fun setAutoBackup(value: Boolean) = store.edit { it[Keys.autoBackup] = value }
    suspend fun setLastSummaryDay(day: Long) = store.edit { it[Keys.lastSummary] = day }
    suspend fun setLastAutoBackupDay(day: Long) = store.edit { it[Keys.lastBackup] = day }
}
