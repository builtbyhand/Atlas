package com.mizan.atlas.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore by preferencesDataStore(name = "atlas_settings")

enum class ThemePreference(val code: String) {
    SYSTEM("system"),
    DARK("dark"),
    LIGHT("light"),
    ;

    companion object {
        fun fromCode(code: String?): ThemePreference =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: SYSTEM
    }
}

enum class UnitsPreference(val code: String) {
    METRIC("metric"),
    IMPERIAL("imperial"),
    ;

    companion object {
        fun fromCode(code: String?): UnitsPreference =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: METRIC
    }
}

data class AppSettings(
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val units: UnitsPreference = UnitsPreference.METRIC,
    val dataSaverEnabled: Boolean = false,
    val debugOverlayEnabled: Boolean = false,
)

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun setTheme(theme: ThemePreference)
    suspend fun setUnits(units: UnitsPreference)
    suspend fun setDataSaverEnabled(enabled: Boolean)
    suspend fun setDebugOverlayEnabled(enabled: Boolean)
}

@Singleton
class DataStoreSettingsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : SettingsRepository {

    override val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            theme = ThemePreference.fromCode(prefs[KEY_THEME]),
            units = UnitsPreference.fromCode(prefs[KEY_UNITS]),
            dataSaverEnabled = prefs[KEY_DATA_SAVER] ?: false,
            debugOverlayEnabled = prefs[KEY_DEBUG_OVERLAY] ?: false,
        )
    }

    override suspend fun setTheme(theme: ThemePreference) {
        context.settingsDataStore.edit { prefs -> prefs[KEY_THEME] = theme.code }
    }

    override suspend fun setUnits(units: UnitsPreference) {
        context.settingsDataStore.edit { prefs -> prefs[KEY_UNITS] = units.code }
    }

    override suspend fun setDataSaverEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[KEY_DATA_SAVER] = enabled }
    }

    override suspend fun setDebugOverlayEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs -> prefs[KEY_DEBUG_OVERLAY] = enabled }
    }

    private companion object {
        val KEY_THEME = stringPreferencesKey("theme")
        val KEY_UNITS = stringPreferencesKey("units")
        val KEY_DATA_SAVER = booleanPreferencesKey("data_saver")
        val KEY_DEBUG_OVERLAY = booleanPreferencesKey("debug_overlay")
    }
}
