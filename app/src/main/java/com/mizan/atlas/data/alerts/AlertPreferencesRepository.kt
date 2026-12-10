package com.mizan.atlas.data.alerts

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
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
    val lastMapViewport: Flow<AlertBoundingBox?>

    suspend fun setBackgroundChecksEnabled(enabled: Boolean)
    suspend fun setLayerThreshold(layer: AlertLayer, threshold: Int)
    suspend fun setQuietHours(enabled: Boolean, startHourLocal: Int, endHourLocal: Int)
    suspend fun togglePresetRegion(regionId: String)
    suspend fun setCustomRegion(bounds: AlertBoundingBox?)
    suspend fun clearAllRegions()
    suspend fun setLastMapViewport(bounds: AlertBoundingBox?)
    suspend fun setDailyDigest(enabled: Boolean, hourLocal: Int, minuteLocal: Int)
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
            selectedRegionIds = prefs[KEY_SELECTED_REGIONS].orEmpty(),
            customRegion = AlertBoundingBox.deserialize(prefs[KEY_CUSTOM_REGION]),
            dailyDigestEnabled = prefs[KEY_DIGEST_ENABLED] ?: false,
            dailyDigestHourLocal = (prefs[KEY_DIGEST_HOUR_LOCAL] ?: 8).coerceIn(0, 23),
            dailyDigestMinuteLocal = (prefs[KEY_DIGEST_MINUTE_LOCAL] ?: 0).coerceIn(0, 59),
        )
    }

    override val notifiedEventIds: Flow<Set<String>> = context.alertsDataStore.data.map { prefs ->
        prefs[KEY_NOTIFIED_IDS].orEmpty()
    }

    override val lastMapViewport: Flow<AlertBoundingBox?> = context.alertsDataStore.data.map { prefs ->
        AlertBoundingBox.deserialize(prefs[KEY_LAST_MAP_VIEWPORT])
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

    override suspend fun togglePresetRegion(regionId: String) {
        context.alertsDataStore.edit { prefs ->
            val current = prefs[KEY_SELECTED_REGIONS].orEmpty()
            prefs[KEY_SELECTED_REGIONS] = if (regionId in current) current - regionId else current + regionId
        }
    }

    override suspend fun setCustomRegion(bounds: AlertBoundingBox?) {
        context.alertsDataStore.edit { prefs ->
            if (bounds == null) {
                prefs.remove(KEY_CUSTOM_REGION)
            } else {
                prefs[KEY_CUSTOM_REGION] = bounds.serialize()
            }
        }
    }

    override suspend fun clearAllRegions() {
        context.alertsDataStore.edit { prefs ->
            prefs.remove(KEY_SELECTED_REGIONS)
            prefs.remove(KEY_CUSTOM_REGION)
        }
    }

    override suspend fun setLastMapViewport(bounds: AlertBoundingBox?) {
        context.alertsDataStore.edit { prefs ->
            if (bounds == null) {
                prefs.remove(KEY_LAST_MAP_VIEWPORT)
            } else {
                prefs[KEY_LAST_MAP_VIEWPORT] = bounds.serialize()
            }
        }
    }

    override suspend fun setDailyDigest(enabled: Boolean, hourLocal: Int, minuteLocal: Int) {
        context.alertsDataStore.edit { prefs ->
            prefs[KEY_DIGEST_ENABLED] = enabled
            prefs[KEY_DIGEST_HOUR_LOCAL] = hourLocal.coerceIn(0, 23)
            prefs[KEY_DIGEST_MINUTE_LOCAL] = minuteLocal.coerceIn(0, 59)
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
        val KEY_SELECTED_REGIONS = stringSetPreferencesKey("selected_alert_regions")
        val KEY_CUSTOM_REGION = stringPreferencesKey("custom_alert_region")
        val KEY_LAST_MAP_VIEWPORT = stringPreferencesKey("last_map_viewport")
        val KEY_DIGEST_ENABLED = booleanPreferencesKey("daily_digest_enabled")
        val KEY_DIGEST_HOUR_LOCAL = intPreferencesKey("daily_digest_hour_local")
        val KEY_DIGEST_MINUTE_LOCAL = intPreferencesKey("daily_digest_minute_local")
        val KEY_NOTIFIED_IDS = stringSetPreferencesKey("notified_event_ids")
        const val MAX_STORED_NOTIFIED_IDS = 500
    }
}
