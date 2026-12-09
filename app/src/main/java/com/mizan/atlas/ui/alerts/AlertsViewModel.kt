package com.mizan.atlas.ui.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizan.atlas.data.alerts.AlertBoundingBox
import com.mizan.atlas.data.alerts.AlertLayer
import com.mizan.atlas.data.alerts.AlertPreferences
import com.mizan.atlas.data.alerts.AlertPreferencesRepository
import com.mizan.atlas.data.local.AlertHistoryDao
import com.mizan.atlas.data.local.AlertHistoryEntity
import com.mizan.atlas.data.model.SpaceWeatherStatus
import com.mizan.atlas.data.model.TsunamiStatus
import com.mizan.atlas.data.repository.TelemetryStatusRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AlertsUiState(
    val preferences: AlertPreferences = AlertPreferences(),
    val lastMapViewport: AlertBoundingBox? = null,
    val history: List<AlertHistoryEntity> = emptyList(),
    val spaceWeather: SpaceWeatherStatus? = null,
    val tsunami: TsunamiStatus? = null,
)

@HiltViewModel
class AlertsViewModel @Inject constructor(
    private val preferencesRepository: AlertPreferencesRepository,
    private val alertHistoryDao: AlertHistoryDao,
    private val telemetryRepository: TelemetryStatusRepository,
) : ViewModel() {

    private val spaceWeatherFlow = MutableStateFlow<SpaceWeatherStatus?>(null)
    private val tsunamiFlow = MutableStateFlow<TsunamiStatus?>(null)

    val uiState: StateFlow<AlertsUiState> = combine(
        preferencesRepository.preferences,
        preferencesRepository.lastMapViewport,
        alertHistoryDao.observeAlertHistory(),
        spaceWeatherFlow,
        tsunamiFlow,
    ) { prefs, viewport, history, spaceWeather, tsunami ->
        AlertsUiState(
            preferences = prefs,
            lastMapViewport = viewport,
            history = history,
            spaceWeather = spaceWeather,
            tsunami = tsunami,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AlertsUiState(),
    )

    init {
        refreshTelemetry()
    }

    fun refreshTelemetry() {
        viewModelScope.launch {
            telemetryRepository.fetchSpaceWeather().onSuccess { spaceWeatherFlow.value = it }
            telemetryRepository.fetchTsunami().onSuccess { tsunamiFlow.value = it }
        }
    }

    fun setBackgroundChecksEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setBackgroundChecksEnabled(enabled)
        }
    }

    fun setLayerThreshold(layer: AlertLayer, threshold: Int) {
        viewModelScope.launch {
            preferencesRepository.setLayerThreshold(layer, threshold)
        }
    }

    fun setQuietHours(enabled: Boolean, startHourLocal: Int, endHourLocal: Int) {
        viewModelScope.launch {
            preferencesRepository.setQuietHours(enabled, startHourLocal, endHourLocal)
        }
    }

    fun togglePresetRegion(regionId: String) {
        viewModelScope.launch {
            preferencesRepository.togglePresetRegion(regionId)
        }
    }

    fun useCurrentMapViewport() {
        val viewport = uiState.value.lastMapViewport ?: return
        viewModelScope.launch {
            preferencesRepository.setCustomRegion(viewport)
        }
    }

    fun clearCustomRegion() {
        viewModelScope.launch {
            preferencesRepository.setCustomRegion(null)
        }
    }

    fun clearAllRegions() {
        viewModelScope.launch {
            preferencesRepository.clearAllRegions()
        }
    }

    fun setDailyDigest(enabled: Boolean, hourLocal: Int, minuteLocal: Int) {
        viewModelScope.launch {
            preferencesRepository.setDailyDigest(enabled, hourLocal, minuteLocal)
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            alertHistoryDao.clearAlertHistory()
        }
    }
}
