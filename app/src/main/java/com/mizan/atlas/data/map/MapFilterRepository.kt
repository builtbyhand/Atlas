package com.mizan.atlas.data.map

import android.content.Context
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.mapFilterDataStore by preferencesDataStore(name = "atlas_map_filters")

interface MapFilterRepository {
    val filters: Flow<MapFilterPreferences>

    suspend fun setEarthquakeTimeWindow(window: MapTimeWindow)
    suspend fun setEarthquakeMinMagnitude(minMagnitude: Double)
    suspend fun setWildfireTimeWindow(window: MapTimeWindow)
    suspend fun setDisasterTimeWindow(window: MapTimeWindow)
    suspend fun setEonetTimeWindow(window: MapTimeWindow)
    suspend fun setConflictTimeWindow(window: MapTimeWindow)
    suspend fun resetFilters()
}

@Singleton
class DataStoreMapFilterRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : MapFilterRepository {

    override val filters: Flow<MapFilterPreferences> = context.mapFilterDataStore.data.map { prefs ->
        MapFilterPreferences(
            earthquakeTimeWindow = MapTimeWindow.fromCode(prefs[KEY_EQ_WINDOW]),
            earthquakeMinMagnitude = prefs[KEY_EQ_MIN_MAG] ?: 0.0,
            wildfireTimeWindow = MapTimeWindow.fromCode(prefs[KEY_FIRE_WINDOW]),
            disasterTimeWindow = MapTimeWindow.fromCode(prefs[KEY_DISASTER_WINDOW]),
            eonetTimeWindow = MapTimeWindow.fromCode(prefs[KEY_EONET_WINDOW]),
            conflictTimeWindow = MapTimeWindow.fromCode(prefs[KEY_CONFLICT_WINDOW]),
        )
    }

    override suspend fun setEarthquakeTimeWindow(window: MapTimeWindow) {
        context.mapFilterDataStore.edit { it[KEY_EQ_WINDOW] = window.code }
    }

    override suspend fun setEarthquakeMinMagnitude(minMagnitude: Double) {
        context.mapFilterDataStore.edit { it[KEY_EQ_MIN_MAG] = minMagnitude }
    }

    override suspend fun setWildfireTimeWindow(window: MapTimeWindow) {
        context.mapFilterDataStore.edit { it[KEY_FIRE_WINDOW] = window.code }
    }

    override suspend fun setDisasterTimeWindow(window: MapTimeWindow) {
        context.mapFilterDataStore.edit { it[KEY_DISASTER_WINDOW] = window.code }
    }

    override suspend fun setEonetTimeWindow(window: MapTimeWindow) {
        context.mapFilterDataStore.edit { it[KEY_EONET_WINDOW] = window.code }
    }

    override suspend fun setConflictTimeWindow(window: MapTimeWindow) {
        context.mapFilterDataStore.edit { it[KEY_CONFLICT_WINDOW] = window.code }
    }

    override suspend fun resetFilters() {
        context.mapFilterDataStore.edit { it.clear() }
    }

    private companion object {
        val KEY_EQ_WINDOW = stringPreferencesKey("eq_time_window")
        val KEY_EQ_MIN_MAG = doublePreferencesKey("eq_min_magnitude")
        val KEY_FIRE_WINDOW = stringPreferencesKey("wildfire_time_window")
        val KEY_DISASTER_WINDOW = stringPreferencesKey("disaster_time_window")
        val KEY_EONET_WINDOW = stringPreferencesKey("eonet_time_window")
        val KEY_CONFLICT_WINDOW = stringPreferencesKey("conflict_time_window")
    }
}
