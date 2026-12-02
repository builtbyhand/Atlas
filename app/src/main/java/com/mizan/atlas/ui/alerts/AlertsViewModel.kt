package com.mizan.atlas.ui.alerts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizan.atlas.data.alerts.AlertLayer
import com.mizan.atlas.data.alerts.AlertPreferences
import com.mizan.atlas.data.alerts.AlertPreferencesRepository
import com.mizan.atlas.data.local.AlertHistoryDao
import com.mizan.atlas.data.local.AlertHistoryEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AlertsUiState(
    val preferences: AlertPreferences = AlertPreferences(),
    val history: List<AlertHistoryEntity> = emptyList(),
)

@HiltViewModel
class AlertsViewModel @Inject constructor(
    private val preferencesRepository: AlertPreferencesRepository,
    private val alertHistoryDao: AlertHistoryDao,
) : ViewModel() {

    val uiState: StateFlow<AlertsUiState> = combine(
        preferencesRepository.preferences,
        alertHistoryDao.observeAlertHistory(),
    ) { prefs, history ->
        AlertsUiState(preferences = prefs, history = history)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AlertsUiState(),
    )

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

    fun clearHistory() {
        viewModelScope.launch {
            alertHistoryDao.clearAlertHistory()
        }
    }
}
