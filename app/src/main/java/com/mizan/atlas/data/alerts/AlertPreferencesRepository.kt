package com.mizan.atlas.data.alerts

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.alertsDataStore by preferencesDataStore(name = "atlas_alerts")

interface AlertPreferencesRepository {
    val preferences: Flow<AlertPreferences>
    val notifiedEventIds: Flow<Set<String>>

    suspend fun setBackgroundChecksEnabled(enabled: Boolean)
    suspend fun setLayerThreshold(layer: AlertLayer, threshold: Int)
    suspend fun setQuietHours(enabled: Boolean, startHourLocal: Int, endHourLocal: Int)
    suspend fun recordNotifiedIds(newIds: Set<String>)
}

@Singleton
class DataStoreAlertPreferencesRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : AlertPreferencesRepository {

    override val preferences: Flow<AlertPreferences> = context.alertsDataStore.data.map { prefs ->
        val thresholds = AlertLayer.entries.associateWith { layer ->
            (prefs[thresholdKey(layer)] ?: AlertPreferences.DEFAULT_THRESHOLD)
                .coerceIn(AlertPreferences.MIN_THRESHOLD, AlertPreferences.MAX_THRESHOLD)
        }
        AlertPreferences(
            backgroundChecksEnabled = prefs[KEY_BG_ENABLED] ?: true,
            severityThresholds = thresholds,
            quietHoursEnabled = prefs[KEY_QUIET_ENABLED] ?: false,
            quietStartHourLocal = (prefs[KEY_QUIET_START_LOCAL] ?: 22).coerceIn(0, 23),
            quietEndHourLocal = (prefs[KEY_QUIET_END_LOCAL] ?: 7).coerceIn(0, 23),
        )
    }

    override val notifiedEventIds: Flow<Set<String>> = context.alertsDataStore.data.map { prefs ->
        prefs[KEY_NOTIFIED_IDS].orEmpty()
    }

    override suspend fun setBackgroundChecksEnabled(enabled: Boolean) {
        context.alertsDataStore.edit { prefs ->
            prefs[KEY_BG_ENABLED] = enabled
        }
    }

    override suspend fun setLayerThreshold(layer: AlertLayer, threshold: Int) {
        val clamped = threshold.coerceIn(AlertPreferences.MIN_THRESHOLD, AlertPreferences.MAX_THRESHOLD)
        context.alertsDataStore.edit { prefs ->
            prefs[thresholdKey(layer)] = clamped
        }
    }

    override suspend fun setQuietHours(enabled: Boolean, startHourLocal: Int, endHourLocal: Int) {
        context.alertsDataStore.edit { prefs ->
            prefs[KEY_QUIET_ENABLED] = enabled
            prefs[KEY_QUIET_START_LOCAL] = ((startHourLocal % 24) + 24) % 24
            prefs[KEY_QUIET_END_LOCAL] = ((endHourLocal % 24) + 24) % 24
        }
    }

    override suspend fun recordNotifiedIds(newIds: Set<String>) {
        if (newIds.isEmpty()) return
        context.alertsDataStore.edit { prefs ->
            val current = prefs[KEY_NOTIFIED_IDS].orEmpty().toList()
            val combined = (newIds.toList() + current).distinct().take(MAX_STORED_NOTIFIED_IDS)
            prefs[KEY_NOTIFIED_IDS] = combined.toSet()
        }
    }

    private fun thresholdKey(layer: AlertLayer) = intPreferencesKey("threshold_${layer.id}")

    private companion object {
        val KEY_BG_ENABLED = booleanPreferencesKey("bg_checks_enabled")
        val KEY_QUIET_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val KEY_QUIET_START_LOCAL = intPreferencesKey("quiet_start_local")
        val KEY_QUIET_END_LOCAL = intPreferencesKey("quiet_end_local")
        val KEY_NOTIFIED_IDS = stringSetPreferencesKey("notified_event_ids")
        const val MAX_STORED_NOTIFIED_IDS = 500
    }
}
