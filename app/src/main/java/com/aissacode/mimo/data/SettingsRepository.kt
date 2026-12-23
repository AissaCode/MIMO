package com.aissacode.mimo.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aissacode.mimo.domain.LimitAlertKind
import com.aissacode.mimo.domain.LimitAlertState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "mimo_settings")

/**
 * Local-only settings. Usage history itself is not copied into the app in this scaffold.
 * The alert state below records only when MIMO last alerted, for anti-spam dedup.
 */
class SettingsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val dailyLimitKey = intPreferencesKey("daily_limit_minutes")
    private val limitAlertsEnabledKey = booleanPreferencesKey("limit_alerts_enabled")
    private val lastAlertDayKey = stringPreferencesKey("last_alert_day")
    private val lastAlertKindKey = stringPreferencesKey("last_alert_kind")
    private val lastAlertAtKey = longPreferencesKey("last_alert_at_millis")

    val dailyLimitMinutes: Flow<Int> =
        appContext.dataStore.data.map { it[dailyLimitKey] ?: DEFAULT_DAILY_LIMIT_MINUTES }

    val limitAlertsEnabled: Flow<Boolean> =
        appContext.dataStore.data.map { it[limitAlertsEnabledKey] ?: true }

    val lastAlertState: Flow<LimitAlertState> = appContext.dataStore.data.map { prefs ->
        LimitAlertState(
            dayKey = prefs[lastAlertDayKey],
            kind = prefs[lastAlertKindKey]?.let { runCatching { LimitAlertKind.valueOf(it) }.getOrNull() },
            notifiedAtMillis = prefs[lastAlertAtKey] ?: 0L,
        )
    }

    suspend fun setDailyLimitMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(MIN_DAILY_LIMIT_MINUTES, MAX_DAILY_LIMIT_MINUTES)
        appContext.dataStore.edit { it[dailyLimitKey] = clamped }
    }

    suspend fun setLimitAlertsEnabled(enabled: Boolean) {
        appContext.dataStore.edit { it[limitAlertsEnabledKey] = enabled }
    }

    suspend fun markAlertSent(dayKey: String, kind: LimitAlertKind, notifiedAtMillis: Long) {
        appContext.dataStore.edit { prefs ->
            prefs[lastAlertDayKey] = dayKey
            prefs[lastAlertKindKey] = kind.name
            prefs[lastAlertAtKey] = notifiedAtMillis
        }
    }

    suspend fun resetSettings() {
        appContext.dataStore.edit { it.clear() }
    }

    companion object {
        const val DEFAULT_DAILY_LIMIT_MINUTES = 180
        const val MIN_DAILY_LIMIT_MINUTES = 15
        const val MAX_DAILY_LIMIT_MINUTES = 1_440
    }
}
