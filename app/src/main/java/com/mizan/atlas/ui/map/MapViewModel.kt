package com.mizan.atlas.ui.map

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizan.atlas.R
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.data.repository.LayerMetaSnapshot
import com.mizan.atlas.data.repository.LayerRepository
import com.mizan.atlas.data.repository.RefreshResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class MapLayer(val id: String, @StringRes val labelRes: Int) {
    EARTHQUAKES("earthquakes", R.string.layer_earthquakes),
    WILDFIRES("wildfires", R.string.layer_wildfires),
    DISASTERS("disasters", R.string.layer_disasters),
    WEATHER_ALERTS("weather_alerts", R.string.layer_weather_alerts),
    CONFLICT("conflict", R.string.layer_conflict),
    OUTAGES("outages", R.string.layer_outages),
}

data class CameraState(
    val lat: Double = 20.0,
    val lon: Double = 0.0,
    val zoom: Double = 1.8,
    val bearing: Double = 0.0,
    val tilt: Double = 0.0,
)

data class CameraFlyTarget(
    val lon: Double,
    val lat: Double,
    val zoom: Double = 6.5,
    val token: Long = System.nanoTime(),
)

data class MapUiState(
    val enabledLayers: Set<MapLayer> = setOf(MapLayer.EARTHQUAKES),
    val features: List<MapFeature> = emptyList(),
    val layerMeta: Map<String, LayerMetaSnapshot> = emptyMap(),
    val selectedFeature: MapFeature? = null,
    val clusterFeatures: List<MapFeature> = emptyList(),
    val isLayerSheetOpen: Boolean = false,
    val isLegendExpanded: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val flyToTarget: CameraFlyTarget? = null,
    val cameraState: CameraState = CameraState(),
) {
    val latestUpdatedAtEpochMs: Long?
        get() = enabledLayers
            .mapNotNull { layerMeta[it.id]?.updatedAtEpochMs }
            .maxOrNull()

    val hasOpenPanel: Boolean
        get() = isLayerSheetOpen || selectedFeature != null || clusterFeatures.isNotEmpty()
}

private data class MapControlState(
    val enabledLayers: Set<MapLayer> = setOf(MapLayer.EARTHQUAKES),
    val selectedFeature: MapFeature? = null,
    val clusterFeatureIds: List<String> = emptyList(),
    val isLayerSheetOpen: Boolean = false,
    val isLegendExpanded: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val flyToTarget: CameraFlyTarget? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MapViewModel @Inject constructor(
    private val repository: LayerRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val controls = MutableStateFlow(MapControlState())
    private val cameraFlow = MutableStateFlow(readSavedCamera())

    private val featuresFlow = controls
        .map { state -> state.enabledLayers.map { it.id }.toSet() }
        .distinctUntilChanged()
        .flatMapLatest { activeIds -> repository.observeFeatures(activeIds) }

    val uiState: StateFlow<MapUiState> = combine(
        featuresFlow,
        repository.observeAllLayerMeta(),
        controls,
        cameraFlow,
    ) { features, meta, control, camera ->
        val activeIds = control.enabledLayers.map { it.id }.toSet()
        val visibleFeatures = features.filter { it.layer in activeIds }
        val selected = control.selectedFeature?.let { current ->
            if (current.layer in activeIds) {
                visibleFeatures.firstOrNull { it.id == current.id } ?: current
            } else {
                null
            }
        }
        val clusterIdSet = control.clusterFeatureIds.toSet()
        val clusterFeatures = if (clusterIdSet.isEmpty()) {
            emptyList()
        } else {
            visibleFeatures.filter { it.id in clusterIdSet }
        }
        MapUiState(
            enabledLayers = control.enabledLayers,
            features = visibleFeatures,
            layerMeta = meta,
            selectedFeature = selected,
            clusterFeatures = clusterFeatures,
            isLayerSheetOpen = control.isLayerSheetOpen,
            isLegendExpanded = control.isLegendExpanded,
            isRefreshing = control.isRefreshing,
            errorMessage = control.errorMessage,
            flyToTarget = control.flyToTarget,
            cameraState = camera,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MapUiState(cameraState = cameraFlow.value),
    )

    init {
        refresh()
    }

    fun toggleLayer(layer: MapLayer) {
        val wasEnabled = layer in controls.value.enabledLayers
        val nextLayers = if (wasEnabled) {
            controls.value.enabledLayers - layer
        } else {
            controls.value.enabledLayers + layer
        }
        controls.update {
            it.copy(
                enabledLayers = nextLayers,
                selectedFeature = it.selectedFeature?.takeIf { sel -> sel.layer != layer.id },
                errorMessage = null,
            )
        }
        if (!wasEnabled) {
            refreshLayer(layer)
        }
    }

    fun setLayerSheetOpen(open: Boolean) {
        controls.update {
            it.copy(
                isLayerSheetOpen = open,
                selectedFeature = if (open) null else it.selectedFeature,
                clusterFeatureIds = if (open) emptyList() else it.clusterFeatureIds,
            )
        }
    }

    fun toggleLegend() {
        controls.update { it.copy(isLegendExpanded = !it.isLegendExpanded) }
    }

    fun selectFeature(featureId: String) {
        val feature = uiState.value.features.firstOrNull { it.id == featureId } ?: return
        controls.update {
            it.copy(
                selectedFeature = feature,
                clusterFeatureIds = emptyList(),
                isLayerSheetOpen = false,
                flyToTarget = CameraFlyTarget(lon = feature.lon, lat = feature.lat),
            )
        }
    }

    fun selectClusterFeatures(featureIds: List<String>) {
        if (featureIds.isEmpty()) return
        controls.update {
            it.copy(
                selectedFeature = null,
                clusterFeatureIds = featureIds,
                isLayerSheetOpen = false,
            )
        }
    }

    fun clearSelection() {
        controls.update { it.copy(selectedFeature = null, clusterFeatureIds = emptyList()) }
    }

    fun onCameraIdle(lat: Double, lon: Double, zoom: Double, bearing: Double, tilt: Double) {
        val next = CameraState(lat = lat, lon = lon, zoom = zoom, bearing = bearing, tilt = tilt)
        cameraFlow.value = next
        savedStateHandle[KEY_LAT] = lat
        savedStateHandle[KEY_LON] = lon
        savedStateHandle[KEY_ZOOM] = zoom
        savedStateHandle[KEY_BEARING] = bearing
        savedStateHandle[KEY_TILT] = tilt
    }

    fun refresh(force: Boolean = false) {
        val active = controls.value.enabledLayers
        if (active.isEmpty() || controls.value.isRefreshing) return
        controls.update { it.copy(isRefreshing = true, errorMessage = null) }
        viewModelScope.launch {
            val results = active.map { layer ->
                async { repository.refreshLayer(layer = layer.id, force = force) }
            }.awaitAll()
            val firstFailure = results.filterIsInstance<RefreshResult.Failure>().firstOrNull()
            controls.update {
                it.copy(
                    isRefreshing = false,
                    errorMessage = firstFailure?.message,
                )
            }
        }
    }

    private fun refreshLayer(layer: MapLayer) {
        viewModelScope.launch {
            when (val result = repository.refreshLayer(layer = layer.id, force = false)) {
                is RefreshResult.Success -> Unit
                is RefreshResult.Failure -> controls.update { it.copy(errorMessage = result.message) }
            }
        }
    }

    fun consumeFlyTo() {
        controls.update { it.copy(flyToTarget = null) }
    }

    private fun readSavedCamera(): CameraState = CameraState(
        lat = savedStateHandle[KEY_LAT] ?: 20.0,
        lon = savedStateHandle[KEY_LON] ?: 0.0,
        zoom = savedStateHandle[KEY_ZOOM] ?: 1.8,
        bearing = savedStateHandle[KEY_BEARING] ?: 0.0,
        tilt = savedStateHandle[KEY_TILT] ?: 0.0,
    )

    private companion object {
        const val KEY_LAT = "camera_lat"
        const val KEY_LON = "camera_lon"
        const val KEY_ZOOM = "camera_zoom"
        const val KEY_BEARING = "camera_bearing"
        const val KEY_TILT = "camera_tilt"
    }
}
