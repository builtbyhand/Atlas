package com.mizan.atlas.ui.map

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.data.repository.EarthquakeRepository
import com.mizan.atlas.data.repository.RefreshResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CameraFlyTarget(
    val lon: Double,
    val lat: Double,
    val zoom: Double = 6.5,
    val token: Long = System.nanoTime(),
)

data class MapUiState(
    val earthquakesEnabled: Boolean = true,
    val features: List<MapFeature> = emptyList(),
    val selectedFeature: MapFeature? = null,
    val updatedAtEpochMs: Long? = null,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val flyToTarget: CameraFlyTarget? = null,
)

private data class MapControlState(
    val earthquakesEnabled: Boolean = true,
    val selectedFeature: MapFeature? = null,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val flyToTarget: CameraFlyTarget? = null,
)

@HiltViewModel
class MapViewModel @Inject constructor(
    private val repository: EarthquakeRepository,
) : ViewModel() {

    private val controls = MutableStateFlow(MapControlState())

    val uiState: StateFlow<MapUiState> = combine(
        repository.observeEarthquakes(),
        repository.observeUpdatedAtEpochMs(),
        controls,
    ) { features, updatedAt, control ->
        val visibleFeatures = if (control.earthquakesEnabled) features else emptyList()
        val selected = control.selectedFeature?.let { current ->
            visibleFeatures.firstOrNull { it.id == current.id } ?: current
        }
        MapUiState(
            earthquakesEnabled = control.earthquakesEnabled,
            features = visibleFeatures,
            selectedFeature = if (control.earthquakesEnabled) selected else null,
            updatedAtEpochMs = updatedAt,
            isRefreshing = control.isRefreshing,
            errorMessage = control.errorMessage,
            flyToTarget = control.flyToTarget,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MapUiState(),
    )

    init {
        refresh()
    }

    fun toggleEarthquakesLayer() {
        val nextEnabled = !controls.value.earthquakesEnabled
        controls.update {
            it.copy(
                earthquakesEnabled = nextEnabled,
                selectedFeature = if (nextEnabled) it.selectedFeature else null,
                errorMessage = null,
            )
        }
        if (nextEnabled) {
            refresh()
        }
    }

    fun selectFeature(featureId: String) {
        val feature = uiState.value.features.firstOrNull { it.id == featureId } ?: return
        controls.update {
            it.copy(
                selectedFeature = feature,
                flyToTarget = CameraFlyTarget(lon = feature.lon, lat = feature.lat),
            )
        }
    }

    fun clearSelection() {
        controls.update { it.copy(selectedFeature = null) }
    }

    fun refresh(force: Boolean = false) {
        if (!controls.value.earthquakesEnabled || controls.value.isRefreshing) return
        controls.update { it.copy(isRefreshing = true, errorMessage = null) }
        viewModelScope.launch {
            when (val result = repository.refresh(force = force)) {
                is RefreshResult.Success -> {
                    controls.update { it.copy(isRefreshing = false, errorMessage = null) }
                }
                is RefreshResult.Failure -> {
                    controls.update {
                        it.copy(isRefreshing = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun consumeFlyTo() {
        controls.update { it.copy(flyToTarget = null) }
    }
}
