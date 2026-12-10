package com.mizan.atlas.ui.map

import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizan.atlas.R
import com.mizan.atlas.data.alerts.AlertBoundingBox
import com.mizan.atlas.data.alerts.AlertPreferencesRepository
import com.mizan.atlas.data.map.EventSortOrder
import com.mizan.atlas.data.map.MapFilterAction
import com.mizan.atlas.data.map.MapFilterPreferences
import com.mizan.atlas.data.map.MapFilterRepository
import com.mizan.atlas.data.map.filterMapFeatures
import com.mizan.atlas.data.map.queryVisibleEvents
import com.mizan.atlas.data.model.CompactFlight
import com.mizan.atlas.data.model.FlightSessionBudget
import com.mizan.atlas.data.model.FlightsFetchResult
import com.mizan.atlas.data.model.FlightsLayerStatus
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.data.model.TsunamiMessageItem
import com.mizan.atlas.data.model.classifyMapLongPress
import com.mizan.atlas.data.model.toDetailFeature
import com.mizan.atlas.data.repository.LayerMetaSnapshot
import com.mizan.atlas.data.repository.LayerRepository
import com.mizan.atlas.data.repository.RefreshResult
import com.mizan.atlas.data.repository.TelemetryStatusRepository
import com.mizan.atlas.data.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import javax.inject.Inject
import javax.inject.Named

enum class MapLayer(val id: String, @StringRes val labelRes: Int) {
    EARTHQUAKES("earthquakes", R.string.layer_earthquakes),
    WILDFIRES("wildfires", R.string.layer_wildfires),
    DISASTERS("disasters", R.string.layer_disasters),
    WEATHER_ALERTS("weather_alerts", R.string.layer_weather_alerts),
    CONFLICT("conflict", R.string.layer_conflict),
    OUTAGES("outages", R.string.layer_outages),
    EONET("eonet", R.string.layer_eonet),
    FLIGHTS("flights", R.string.layer_flights),
}

enum class MapPanel {
    NONE,
    LAYERS,
    FILTERS,
    EVENTS,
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
    val eventListItems: List<MapFeature> = emptyList(),
    val filterPrefs: MapFilterPreferences = MapFilterPreferences(),
    val eventSearchQuery: String = "",
    val eventSortOrder: EventSortOrder = EventSortOrder.SEVERITY,
    val layerMeta: Map<String, LayerMetaSnapshot> = emptyMap(),
    val selectedFeature: MapFeature? = null,
    val clusterFeatures: List<MapFeature> = emptyList(),
    val isLayerSheetOpen: Boolean = false,
    val isFilterSheetOpen: Boolean = false,
    val isEventListOpen: Boolean = false,
    val isLegendExpanded: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val flyToTarget: CameraFlyTarget? = null,
    val cameraState: CameraState = CameraState(),
    val pointWeatherState: PointWeatherUiState = PointWeatherUiState.Hidden,
    val tsunamiMessages: List<TsunamiMessageItem> = emptyList(),
    val flights: List<CompactFlight> = emptyList(),
    val flightsStatus: FlightsLayerStatus = FlightsLayerStatus.Hidden,
) {
    val latestUpdatedAtEpochMs: Long?
        get() = enabledLayers
            .mapNotNull { layerMeta[it.id]?.updatedAtEpochMs }
            .maxOrNull()

    val hasActiveFilters: Boolean
        get() = filterPrefs != MapFilterPreferences()

    val hasOpenPanel: Boolean
        get() = isLayerSheetOpen ||
            isFilterSheetOpen ||
            isEventListOpen ||
            selectedFeature != null ||
            clusterFeatures.isNotEmpty() ||
            pointWeatherState !is PointWeatherUiState.Hidden
}

private data class MapControlState(
    val enabledLayers: Set<MapLayer> = setOf(MapLayer.EARTHQUAKES),
    val selectedFeature: MapFeature? = null,
    val clusterFeatureIds: List<String> = emptyList(),
    val isLayerSheetOpen: Boolean = false,
    val isFilterSheetOpen: Boolean = false,
    val isEventListOpen: Boolean = false,
    val eventSearchQuery: String = "",
    val eventSortOrder: EventSortOrder = EventSortOrder.SEVERITY,
    val isLegendExpanded: Boolean = false,
    val isRefreshing: Boolean = false,
    val errorMessage: String? = null,
    val flyToTarget: CameraFlyTarget? = null,
    val pointWeatherState: PointWeatherUiState = PointWeatherUiState.Hidden,
    val lastPointWeatherTarget: Pair<Double, Double>? = null,
    val tsunamiMessages: List<TsunamiMessageItem> = emptyList(),
    val flights: List<CompactFlight> = emptyList(),
    val flightsUpdatedAtIso: String = "",
    val flightsStatus: FlightsLayerStatus = FlightsLayerStatus.Hidden,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MapViewModel @Inject constructor(
    private val repository: LayerRepository,
    private val filterRepository: MapFilterRepository,
    private val telemetryRepository: TelemetryStatusRepository,
    private val settingsRepository: SettingsRepository,
    private val alertPreferencesRepository: AlertPreferencesRepository,
    private val savedStateHandle: SavedStateHandle,
    @Named("defaultDispatcher") private val computeDispatcher: CoroutineDispatcher,
    @Named("mapClockTicker") private val clockTicker: Flow<Long>,
) : ViewModel() {

    private val controls = MutableStateFlow(MapControlState())
    private val cameraFlow = MutableStateFlow(savedStateHandle.readSavedCamera())
    private val flightBudget = FlightSessionBudget()
    private var flightsJob: Job? = null
    private var viewportSaveJob: Job? = null

    private val featuresFlow = controls
        .map { state -> state.enabledLayers.filter { it != MapLayer.FLIGHTS }.map { it.id }.toSet() }
        .distinctUntilChanged()
        .flatMapLatest { activeIds -> repository.observeFeatures(activeIds) }

    private val filteredFeaturesFlow = combine(
        featuresFlow,
        filterRepository.filters,
        clockTicker,
    ) { features, filterPrefs, nowEpochMs ->
        Triple(features, filterPrefs, nowEpochMs)
    }

    val uiState: StateFlow<MapUiState> = combine(
        filteredFeaturesFlow,
        repository.observeAllLayerMeta(),
        controls,
        cameraFlow,
    ) { (features, filterPrefs, nowEpochMs), meta, control, camera ->
        val activeIds = control.enabledLayers.map { it.id }.toSet()
        val enabledFeatures = features.filter { it.layer in activeIds }
        val visibleFeatures = filterMapFeatures(
            features = enabledFeatures,
            prefs = filterPrefs,
            nowEpochMs = nowEpochMs,
        )
        val eventListItems = queryVisibleEvents(
            features = visibleFeatures,
            searchQuery = control.eventSearchQuery,
            sortOrder = control.eventSortOrder,
        )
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
            eventListItems = eventListItems,
            filterPrefs = filterPrefs,
            eventSearchQuery = control.eventSearchQuery,
            eventSortOrder = control.eventSortOrder,
            layerMeta = meta,
            selectedFeature = selected,
            clusterFeatures = clusterFeatures,
            isLayerSheetOpen = control.isLayerSheetOpen,
            isFilterSheetOpen = control.isFilterSheetOpen,
            isEventListOpen = control.isEventListOpen,
            isLegendExpanded = control.isLegendExpanded,
            isRefreshing = control.isRefreshing,
            errorMessage = control.errorMessage,
            flyToTarget = control.flyToTarget,
            cameraState = camera,
            pointWeatherState = control.pointWeatherState,
            tsunamiMessages = control.tsunamiMessages,
            flights = control.flights,
            flightsStatus = control.flightsStatus,
        )
    }
        .flowOn(computeDispatcher)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MapUiState(cameraState = cameraFlow.value),
        )

    init {
        refresh()
        viewModelScope.launch {
            telemetryRepository.fetchTsunami().onSuccess { status ->
                controls.update { it.copy(tsunamiMessages = status.messages) }
            }
        }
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
            if (layer == MapLayer.FLIGHTS) {
                refreshFlights(immediate = true)
            } else {
                viewModelScope.launchLayerRefresh(layer, repository, controls)
            }
        } else if (layer == MapLayer.FLIGHTS) {
            flightsJob?.cancel()
            controls.update { it.copy(flights = emptyList(), flightsStatus = FlightsLayerStatus.Hidden) }
        }
    }

    fun setOpenPanel(panel: MapPanel) {
        val hasPanel = panel != MapPanel.NONE
        controls.update {
            it.copy(
                isLayerSheetOpen = panel == MapPanel.LAYERS,
                isFilterSheetOpen = panel == MapPanel.FILTERS,
                isEventListOpen = panel == MapPanel.EVENTS,
                selectedFeature = if (hasPanel) null else it.selectedFeature,
                clusterFeatureIds = if (hasPanel) emptyList() else it.clusterFeatureIds,
                pointWeatherState = if (hasPanel) PointWeatherUiState.Hidden else it.pointWeatherState,
            )
        }
    }

    fun setEventSearchQuery(query: String) {
        controls.update { it.copy(eventSearchQuery = query) }
    }

    fun setEventSortOrder(sortOrder: EventSortOrder) {
        controls.update { it.copy(eventSortOrder = sortOrder) }
    }

    fun applyFilterAction(action: MapFilterAction) {
        viewModelScope.launch {
            when (action) {
                is MapFilterAction.SetEarthquakeWindow ->
                    filterRepository.setEarthquakeTimeWindow(action.window)
                is MapFilterAction.SetEarthquakeMinMag ->
                    filterRepository.setEarthquakeMinMagnitude(action.minMagnitude)
                is MapFilterAction.SetWildfireWindow ->
                    filterRepository.setWildfireTimeWindow(action.window)
                is MapFilterAction.SetDisasterWindow ->
                    filterRepository.setDisasterTimeWindow(action.window)
                is MapFilterAction.SetEonetWindow ->
                    filterRepository.setEonetTimeWindow(action.window)
                is MapFilterAction.SetConflictWindow ->
                    filterRepository.setConflictTimeWindow(action.window)
                MapFilterAction.Reset -> filterRepository.resetFilters()
            }
        }
    }

    fun handlePointWeather(action: PointWeatherAction) {
        if (action is PointWeatherAction.Dismiss) {
            controls.update { it.copy(pointWeatherState = PointWeatherUiState.Hidden) }
            return
        }
        val target = when (action) {
            is PointWeatherAction.Load -> classifyMapLongPress(action.lat, action.lon)
            PointWeatherAction.Retry -> controls.value.lastPointWeatherTarget?.let {
                classifyMapLongPress(it.first, it.second)
            }
            PointWeatherAction.Dismiss -> null
        } ?: return

        controls.update {
            it.copy(
                selectedFeature = null,
                clusterFeatureIds = emptyList(),
                isLayerSheetOpen = false,
                isFilterSheetOpen = false,
                isEventListOpen = false,
                lastPointWeatherTarget = target.lat to target.lon,
                pointWeatherState = PointWeatherUiState.Loading(target.lat, target.lon),
            )
        }
        viewModelScope.launch {
            val units = settingsRepository.settings.first().units
            val result = telemetryRepository.fetchPointWeather(target.lat, target.lon, units)
            controls.update { state ->
                val nextWeather = result.fold(
                    onSuccess = { PointWeatherUiState.Success(it, units) },
                    onFailure = { err ->
                        PointWeatherUiState.Error(
                            lat = target.lat,
                            lon = target.lon,
                            message = err.message ?: "Request failed",
                            isOffline = err is IOException,
                        )
                    },
                )
                state.copy(pointWeatherState = nextWeather)
            }
        }
    }

    fun toggleLegend() {
        controls.update { it.copy(isLegendExpanded = !it.isLegendExpanded) }
    }

    fun selectFeature(featureId: String) {
        val state = controls.value
        val isFlight = featureId.startsWith("flight:")
        val feature = if (isFlight) {
            state.flights.firstOrNull { it.id == featureId.removePrefix("flight:") }
                ?.toDetailFeature(state.flightsUpdatedAtIso)
        } else {
            uiState.value.features.firstOrNull { it.id == featureId }
        }
        if (feature == null) {
            viewModelScope.launch {
                val cached = repository.observeFeatures(MapLayer.entries.map { it.id }.toSet())
                    .first()
                    .firstOrNull { it.id == featureId } ?: return@launch
                val layer = MapLayer.entries.firstOrNull { it.id == cached.layer }
                controls.update {
                    it.copy(
                        enabledLayers = if (layer != null) it.enabledLayers + layer else it.enabledLayers,
                        selectedFeature = cached,
                        clusterFeatureIds = emptyList(),
                        isLayerSheetOpen = false,
                        isFilterSheetOpen = false,
                        isEventListOpen = false,
                        pointWeatherState = PointWeatherUiState.Hidden,
                        flyToTarget = CameraFlyTarget(lon = cached.lon, lat = cached.lat),
                    )
                }
            }
            return
        }
        controls.update {
            it.copy(
                selectedFeature = feature,
                clusterFeatureIds = emptyList(),
                isLayerSheetOpen = false,
                isFilterSheetOpen = false,
                isEventListOpen = false,
                pointWeatherState = PointWeatherUiState.Hidden,
                flyToTarget = if (isFlight) it.flyToTarget else CameraFlyTarget(lon = feature.lon, lat = feature.lat),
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
                isFilterSheetOpen = false,
                isEventListOpen = false,
                pointWeatherState = PointWeatherUiState.Hidden,
            )
        }
    }

    fun clearSelection() {
        controls.update { it.copy(selectedFeature = null, clusterFeatureIds = emptyList()) }
    }

    fun onCameraIdle(
        lat: Double,
        lon: Double,
        zoom: Double,
        bearing: Double,
        tilt: Double,
    ) {
        val next = CameraState(lat = lat, lon = lon, zoom = zoom, bearing = bearing, tilt = tilt)
        cameraFlow.value = next
        savedStateHandle[KEY_LAT] = lat
        savedStateHandle[KEY_LON] = lon
        savedStateHandle[KEY_ZOOM] = zoom
        savedStateHandle[KEY_BEARING] = bearing
        savedStateHandle[KEY_TILT] = tilt
        if (MapLayer.FLIGHTS in controls.value.enabledLayers) {
            refreshFlights(immediate = false)
        }
    }

    fun onVisibleBoundsIdle(bounds: AlertBoundingBox?) {
        viewportSaveJob?.cancel()
        viewportSaveJob = viewModelScope.launch {
            delay(VIEWPORT_SAVE_DEBOUNCE_MS)
            alertPreferencesRepository.setLastMapViewport(bounds)
        }
    }

    fun refreshFlights(immediate: Boolean = false, clearCooldown: Boolean = false) {
        if (clearCooldown) {
            flightBudget.clearCooldown()
        }
        flightsJob?.cancel()
        flightsJob = viewModelScope.launchFlightsPoll(
            immediate = immediate,
            controls = controls,
            cameraFlow = cameraFlow,
            flightBudget = flightBudget,
            telemetryRepository = telemetryRepository,
            settingsRepository = settingsRepository,
        )
    }

    fun refresh(force: Boolean = false) {
        val active = controls.value.enabledLayers
        if (active.isEmpty() || controls.value.isRefreshing) return
        val kvLayers = active.filter { it != MapLayer.FLIGHTS }
        if (MapLayer.FLIGHTS in active) {
            refreshFlights(immediate = true)
        }
        if (kvLayers.isEmpty()) return
        controls.update { it.copy(isRefreshing = true, errorMessage = null) }
        viewModelScope.launch {
            val results = kvLayers.map { layer ->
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

    fun consumeFlyTo() {
        controls.update { it.copy(flyToTarget = null) }
    }

    private companion object {
        const val KEY_LAT = "camera_lat"
        const val KEY_LON = "camera_lon"
        const val KEY_ZOOM = "camera_zoom"
        const val KEY_BEARING = "camera_bearing"
        const val KEY_TILT = "camera_tilt"
        const val VIEWPORT_SAVE_DEBOUNCE_MS = 1_000L
    }
}

private fun SavedStateHandle.readSavedCamera(): CameraState = CameraState(
    lat = this["camera_lat"] ?: 20.0,
    lon = this["camera_lon"] ?: 0.0,
    zoom = this["camera_zoom"] ?: 1.8,
    bearing = this["camera_bearing"] ?: 0.0,
    tilt = this["camera_tilt"] ?: 0.0,
)

private fun kotlinx.coroutines.CoroutineScope.launchLayerRefresh(
    layer: MapLayer,
    repository: LayerRepository,
    controls: MutableStateFlow<MapControlState>,
) {
    launch {
        when (val result = repository.refreshLayer(layer = layer.id, force = false)) {
            is RefreshResult.Success -> Unit
            is RefreshResult.Failure -> controls.update { it.copy(errorMessage = result.message) }
        }
    }
}

private fun kotlinx.coroutines.CoroutineScope.launchFlightsPoll(
    immediate: Boolean,
    controls: MutableStateFlow<MapControlState>,
    cameraFlow: MutableStateFlow<CameraState>,
    flightBudget: FlightSessionBudget,
    telemetryRepository: TelemetryStatusRepository,
    settingsRepository: SettingsRepository,
): Job? {
    var job: Job? = null
    if (MapLayer.FLIGHTS !in controls.value.enabledLayers) {
        controls.update { it.copy(flights = emptyList(), flightsStatus = FlightsLayerStatus.Hidden) }
    } else if (cameraFlow.value.zoom < FlightSessionBudget.MIN_ZOOM_LEVEL) {
        controls.update { it.copy(flights = emptyList(), flightsStatus = FlightsLayerStatus.ZoomInRequired) }
    } else {
        job = launch {
            if (!immediate) delay(FlightSessionBudget.VIEWPORT_DEBOUNCE_MS)
            while (pollFlightsStep(controls, cameraFlow, flightBudget, telemetryRepository, settingsRepository)) {
                delay(FlightSessionBudget.DEFAULT_POLL_INTERVAL_MS)
            }
        }
    }
    return job
}

private suspend fun pollFlightsStep(
    controls: MutableStateFlow<MapControlState>,
    cameraFlow: MutableStateFlow<CameraState>,
    flightBudget: FlightSessionBudget,
    telemetryRepository: TelemetryStatusRepository,
    settingsRepository: SettingsRepository,
): Boolean {
    val activeCam = cameraFlow.value
    val nowMs = System.currentTimeMillis()
    return when {
        MapLayer.FLIGHTS !in controls.value.enabledLayers -> false
        activeCam.zoom < FlightSessionBudget.MIN_ZOOM_LEVEL -> {
            controls.update { it.copy(flights = emptyList(), flightsStatus = FlightsLayerStatus.ZoomInRequired) }
            false
        }
        !flightBudget.canRequest(nowMs) -> {
            val remaining = flightBudget.remainingCooldownSeconds(nowMs)
            controls.update { it.copy(flightsStatus = FlightsLayerStatus.PausedLimitReached(remaining)) }
            false
        }
        else -> {
            if (controls.value.flights.isEmpty()) {
                controls.update { it.copy(flightsStatus = FlightsLayerStatus.Loading) }
            }
            flightBudget.recordRequest(nowMs)
            when (val result = telemetryRepository.fetchFlights(activeCam.lat, activeCam.lon)) {
                is FlightsFetchResult.Success -> {
                    controls.update {
                        it.copy(
                            flights = result.flights,
                            flightsUpdatedAtIso = result.updatedAt,
                            flightsStatus = FlightsLayerStatus.Active(result.flights.size),
                        )
                    }
                    !settingsRepository.settings.first().dataSaverEnabled
                }
                is FlightsFetchResult.RateLimited -> {
                    flightBudget.recordRateLimit(result.retryAfterSeconds, System.currentTimeMillis())
                    controls.update {
                        it.copy(flightsStatus = FlightsLayerStatus.PausedLimitReached(result.retryAfterSeconds))
                    }
                    false
                }
                is FlightsFetchResult.Unavailable, is FlightsFetchResult.Error -> {
                    controls.update { it.copy(flights = emptyList(), flightsStatus = FlightsLayerStatus.Unavailable) }
                    false
                }
            }
        }
    }
}
