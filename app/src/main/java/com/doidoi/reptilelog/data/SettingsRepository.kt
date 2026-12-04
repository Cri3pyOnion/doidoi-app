package com.doidoi.reptilelog.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalTime

class SettingsRepository(private val dataStore: DataStore<Preferences>) {
    private val enabledKey = booleanPreferencesKey("reminder_enabled")
    private val minuteKey = intPreferencesKey("reminder_minute_of_day")

    val reminderEnabled: Flow<Boolean> = dataStore.data.map { it[enabledKey] ?: false }
    val reminderTime: Flow<LocalTime> = dataStore.data.map { p ->
        val m = (p[minuteKey] ?: DEFAULT_MINUTE).coerceIn(0, 24 * 60 - 1)
        LocalTime.of(m / 60, m % 60)
    }

    suspend fun setReminder(enabled: Boolean, time: LocalTime) {
        dataStore.edit {
            it[enabledKey] = enabled
            it[minuteKey] = time.hour * 60 + time.minute
        }
    }

    companion object { const val DEFAULT_MINUTE = 20 * 60 }
}
