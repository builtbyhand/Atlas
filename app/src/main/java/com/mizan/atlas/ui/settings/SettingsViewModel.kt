package com.mizan.atlas.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizan.atlas.data.settings.AppSettings
import com.mizan.atlas.data.settings.SettingsRepository
import com.mizan.atlas.data.settings.ThemePreference
import com.mizan.atlas.data.settings.UnitsPreference
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
) : ViewModel() {

    val uiState: StateFlow<AppSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppSettings(),
    )

    fun setTheme(theme: ThemePreference) {
        viewModelScope.launch { repository.setTheme(theme) }
    }

    fun setUnits(units: UnitsPreference) {
        viewModelScope.launch { repository.setUnits(units) }
    }

    fun setDataSaverEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setDataSaverEnabled(enabled) }
    }

    fun setDebugOverlayEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setDebugOverlayEnabled(enabled) }
    }
}
