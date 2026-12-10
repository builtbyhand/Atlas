package com.mizan.atlas.ui.map

import androidx.lifecycle.SavedStateHandle
import com.mizan.atlas.data.map.EventSortOrder
import com.mizan.atlas.data.map.MapFilterAction
import com.mizan.atlas.data.map.MapFilterPreferences
import com.mizan.atlas.data.map.MapFilterRepository
import com.mizan.atlas.data.map.MapTimeWindow
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.data.model.PointWeather
import com.mizan.atlas.data.model.PointWeatherCurrent
import com.mizan.atlas.data.model.SpaceWeatherStatus
import com.mizan.atlas.data.model.TsunamiStatus
import com.mizan.atlas.data.repository.LayerMetaSnapshot
import com.mizan.atlas.data.repository.LayerRepository
import com.mizan.atlas.data.repository.RefreshResult
import com.mizan.atlas.data.repository.TelemetryStatusRepository
import com.mizan.atlas.data.settings.AppSettings
import com.mizan.atlas.data.settings.SettingsRepository
import com.mizan.atlas.data.settings.ThemePreference
import com.mizan.atlas.data.settings.UnitsPreference
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MapViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun togglesMultipleLayersAndPreservesCamera() = runTest(dispatcher) {
        val eq = MapFeature(
            id = "usgs:1",
            layer = "earthquakes",
            title = "M 5.0 - Fiji",
            severity = 2,
            timeIso = "2026-12-01T00:00:00Z",
            timeEpochMs = 1_000L,
            source = "USGS",
            url = null,
            lon = 179.0,
            lat = -23.5,
            depthKm = 576.0,
            magnitude = 5.0,
            place = "Fiji",
            tsunami = false,
        )
        val fire = MapFeature(
            id = "firms:1",
            layer = "wildfires",
            title = "Active fire (42.5 MW)",
            severity = 3,
            timeIso = "2026-12-01T18:30:00Z",
            timeEpochMs = 2_000L,
            source = "NASA FIRMS",
            url = null,
            lon = -118.2,
            lat = 34.0,
            depthKm = null,
            magnitude = null,
            place = null,
            tsunami = false,
        )
        val repo = FakeLayerRepository(initial = listOf(eq, fire))
        val vm = MapViewModel(
            repo,
            FakeMapFilterRepository(),
            FakeTelemetryStatusRepository(),
            FakeSettingsRepository(),
            FakeAlertPreferencesRepository(),
            SavedStateHandle(),
            dispatcher,
            flowOf(System.currentTimeMillis()),
        )
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(setOf(MapLayer.EARTHQUAKES), vm.uiState.value.enabledLayers)
        assertEquals(1, vm.uiState.value.features.size)

        vm.toggleLayer(MapLayer.WILDFIRES)
        advanceUntilIdle()
        assertEquals(setOf(MapLayer.EARTHQUAKES, MapLayer.WILDFIRES), vm.uiState.value.enabledLayers)
        assertEquals(2, vm.uiState.value.features.size)
        assertTrue(repo.refreshedLayers.contains("wildfires"))

        vm.onCameraIdle(35.6, 139.7, 7.2, 15.0, 10.0)
        advanceUntilIdle()
        assertEquals(35.6, vm.uiState.value.cameraState.lat, 0.001)

        vm.selectFeature("usgs:1")
        advanceUntilIdle()
        assertEquals("usgs:1", vm.uiState.value.selectedFeature?.id)
        assertNotNull(vm.uiState.value.flyToTarget)

        vm.toggleLegend()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isLegendExpanded)

        vm.setOpenPanel(MapPanel.LAYERS)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.isLayerSheetOpen)
        assertNull(vm.uiState.value.selectedFeature)

        vm.toggleLayer(MapLayer.EARTHQUAKES)
        advanceUntilIdle()
        assertFalse(MapLayer.EARTHQUAKES in vm.uiState.value.enabledLayers)
        assertEquals(1, vm.uiState.value.features.size)

        collectJob.cancel()
    }

    @Test
    fun refreshFailureSurfacesErrorMessage() = runTest(dispatcher) {
        val repo = FakeLayerRepository(nextResult = RefreshResult.Failure("Timeout"))
        val vm = MapViewModel(
            repo,
            FakeMapFilterRepository(),
            FakeTelemetryStatusRepository(),
            FakeSettingsRepository(),
            FakeAlertPreferencesRepository(),
            SavedStateHandle(),
            dispatcher,
            flowOf(System.currentTimeMillis()),
        )
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals("Timeout", vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.isRefreshing)

        collectJob.cancel()
    }

    @Test
    fun disablingLayerDoesNotRefreshAndUpdatesLatestTimestamp() = runTest(dispatcher) {
        val repo = FakeLayerRepository(
            initialMeta = mapOf(
                "earthquakes" to LayerMetaSnapshot("earthquakes", 1_000L, 1),
                "disasters" to LayerMetaSnapshot("disasters", 5_000L, 2),
            ),
        )
        val vm = MapViewModel(
            repo,
            FakeMapFilterRepository(),
            FakeTelemetryStatusRepository(),
            FakeSettingsRepository(),
            FakeAlertPreferencesRepository(),
            SavedStateHandle(),
            dispatcher,
            flowOf(System.currentTimeMillis()),
        )
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(1_000L, vm.uiState.value.latestUpdatedAtEpochMs)

        vm.toggleLayer(MapLayer.DISASTERS)
        advanceUntilIdle()
        assertEquals(5_000L, vm.uiState.value.latestUpdatedAtEpochMs)
        val refreshCountBeforeDisable = repo.refreshedLayers.size

        vm.toggleLayer(MapLayer.DISASTERS)
        advanceUntilIdle()
        assertEquals(refreshCountBeforeDisable, repo.refreshedLayers.size)
        assertEquals(1_000L, vm.uiState.value.latestUpdatedAtEpochMs)

        collectJob.cancel()
    }

    @Test
    fun appliesFiltersAndEventListSearchAndSelection() = runTest(dispatcher) {
        val smallEq = MapFeature(
            id = "usgs:small",
            layer = "earthquakes",
            title = "M 2.8 - Alaska",
            severity = 1,
            timeIso = "2026-12-08T00:00:00Z",
            timeEpochMs = System.currentTimeMillis() - 300_000L,
            source = "USGS",
            url = null,
            lon = -150.0,
            lat = 61.0,
            depthKm = 10.0,
            magnitude = 2.8,
            place = "Alaska",
            tsunami = false,
        )
        val bigEq = MapFeature(
            id = "usgs:big",
            layer = "earthquakes",
            title = "M 6.2 - Japan",
            severity = 3,
            timeIso = "2026-12-08T01:00:00Z",
            timeEpochMs = System.currentTimeMillis() - 60_000L,
            source = "USGS",
            url = "https://earthquake.usgs.gov/earthquakes/eventpage/big",
            lon = 140.0,
            lat = 36.0,
            depthKm = 25.0,
            magnitude = 6.2,
            place = "Japan",
            tsunami = false,
        )
        val repo = FakeLayerRepository(initial = listOf(smallEq, bigEq))
        val vm = MapViewModel(
            repo,
            FakeMapFilterRepository(),
            FakeTelemetryStatusRepository(),
            FakeSettingsRepository(),
            FakeAlertPreferencesRepository(),
            SavedStateHandle(),
            dispatcher,
            flowOf(System.currentTimeMillis()),
        )
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.eventListItems.size)

        vm.applyFilterAction(MapFilterAction.SetEarthquakeMinMag(4.5))
        advanceUntilIdle()
        assertEquals(listOf("usgs:big"), vm.uiState.value.features.map { it.id })
        assertTrue(vm.uiState.value.hasActiveFilters)

        vm.applyFilterAction(MapFilterAction.Reset)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.features.size)
        assertFalse(vm.uiState.value.hasActiveFilters)

        vm.setOpenPanel(MapPanel.EVENTS)
        vm.setEventSearchQuery("alaska")
        vm.setEventSortOrder(EventSortOrder.TIME)
        advanceUntilIdle()
        assertEquals(listOf("usgs:small"), vm.uiState.value.eventListItems.map { it.id })

        vm.selectFeature("usgs:small")
        advanceUntilIdle()
        assertFalse(vm.uiState.value.isEventListOpen)
        assertEquals("usgs:small", vm.uiState.value.selectedFeature?.id)
        assertNotNull(vm.uiState.value.flyToTarget)

        collectJob.cancel()
    }

    @Test
    fun periodicClockTickReEvaluatesTimeWindowFilters() = runTest(dispatcher) {
        val t0 = 1_700_000_000_000L
        val expiringEq = MapFeature(
            id = "usgs:expiring",
            layer = "earthquakes",
            title = "M 4.9 - Peru",
            severity = 2,
            timeIso = "2026-12-08T00:00:00Z",
            timeEpochMs = t0 - 3_570_000L, // 59m 30s before t0
            source = "USGS",
            url = null,
            lon = -77.0,
            lat = -12.0,
            depthKm = 20.0,
            magnitude = 4.9,
            place = "Peru",
            tsunami = false,
        )
        val clockFlow = MutableStateFlow(t0)
        val repo = FakeLayerRepository(initial = listOf(expiringEq))
        val vm = MapViewModel(
            repo,
            FakeMapFilterRepository(),
            FakeTelemetryStatusRepository(),
            FakeSettingsRepository(),
            FakeAlertPreferencesRepository(),
            SavedStateHandle(),
            dispatcher,
            clockFlow,
        )
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.applyFilterAction(MapFilterAction.SetEarthquakeWindow(MapTimeWindow.LAST_HOUR))
        advanceUntilIdle()
        assertEquals(listOf("usgs:expiring"), vm.uiState.value.features.map { it.id })

        // Advance clock by 60 seconds so the event is now 60m 30s old (outside 1h window).
        clockFlow.value = t0 + 60_000L
        advanceUntilIdle()
        assertTrue(vm.uiState.value.features.isEmpty())

        collectJob.cancel()
    }

    @Test
    fun longPressPointWeatherRespectsUnitsAndSurfacesOfflineError() = runTest(dispatcher) {
        val telemetry = FakeTelemetryStatusRepository()
        val settings = FakeSettingsRepository(units = UnitsPreference.IMPERIAL)
        val vm = MapViewModel(
            FakeLayerRepository(),
            FakeMapFilterRepository(),
            telemetry,
            settings,
            FakeAlertPreferencesRepository(),
            SavedStateHandle(),
            dispatcher,
            flowOf(System.currentTimeMillis()),
        )
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.handlePointWeather(PointWeatherAction.Load(35.68, 139.74))
        advanceUntilIdle()
        val success = vm.uiState.value.pointWeatherState as PointWeatherUiState.Success
        assertEquals(UnitsPreference.IMPERIAL, success.units)
        assertEquals(UnitsPreference.IMPERIAL, telemetry.lastRequestedUnits)

        telemetry.nextError = IOException("No network")
        vm.handlePointWeather(PointWeatherAction.Retry)
        advanceUntilIdle()
        val err = vm.uiState.value.pointWeatherState as PointWeatherUiState.Error
        assertTrue(err.isOffline)

        vm.handlePointWeather(PointWeatherAction.Dismiss)
        advanceUntilIdle()
        assertEquals(PointWeatherUiState.Hidden, vm.uiState.value.pointWeatherState)

        collectJob.cancel()
    }

    @Test
    fun onVisibleBoundsIdleDoesNotOverwriteSavedCamera() = runTest(dispatcher) {
        val savedState = SavedStateHandle()
        val alertPrefs = FakeAlertPreferencesRepository()
        val vm = MapViewModel(
            FakeLayerRepository(),
            FakeMapFilterRepository(),
            FakeTelemetryStatusRepository(),
            FakeSettingsRepository(),
            alertPrefs,
            savedState,
            dispatcher,
            flowOf(System.currentTimeMillis()),
        )
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onCameraIdle(lat = 41.9, lon = 12.5, zoom = 6.2, bearing = 15.0, tilt = 5.0)
        val bounds = com.mizan.atlas.data.alerts.AlertBoundingBox(8.0, 38.0, 16.0, 45.0)
        vm.onVisibleBoundsIdle(bounds)
        advanceUntilIdle()

        assertEquals(41.9, vm.uiState.value.cameraState.lat, 0.001)
        assertEquals(12.5, vm.uiState.value.cameraState.lon, 0.001)
        assertEquals(6.2, vm.uiState.value.cameraState.zoom, 0.001)
        assertEquals(41.9, savedState.get<Double>("camera_lat") ?: 0.0, 0.001)
        assertEquals(12.5, savedState.get<Double>("camera_lon") ?: 0.0, 0.001)
        assertEquals(bounds, alertPrefs.lastMapViewport.value)

        collectJob.cancel()
    }

    private class FakeTelemetryStatusRepository : TelemetryStatusRepository {
        var lastRequestedUnits: UnitsPreference? = null
        var nextError: Throwable? = null

        override suspend fun fetchSpaceWeather(): Result<SpaceWeatherStatus> =
            Result.success(SpaceWeatherStatus())

        override suspend fun fetchTsunami(): Result<TsunamiStatus> =
            Result.success(TsunamiStatus())

        override suspend fun fetchFlights(
            lat: Double,
            lon: Double,
            radiusNm: Int,
        ): com.mizan.atlas.data.model.FlightsFetchResult =
            com.mizan.atlas.data.model.FlightsFetchResult.Unavailable("Flights unavailable")

        override suspend fun fetchPointWeather(
            lat: Double,
            lon: Double,
            units: UnitsPreference,
        ): Result<PointWeather> {
            lastRequestedUnits = units
            val err = nextError
            return if (err != null) {
                Result.failure(err)
            } else {
                Result.success(
                    PointWeather(
                        latitude = lat,
                        longitude = lon,
                        current = PointWeatherCurrent(temperature = 68.0, windSpeed = 8.5),
                    ),
                )
            }
        }
    }

    private class FakeSettingsRepository(
        units: UnitsPreference = UnitsPreference.METRIC,
    ) : SettingsRepository {
        private val flow = MutableStateFlow(AppSettings(units = units))
        override val settings: Flow<AppSettings> = flow

        override suspend fun setTheme(theme: ThemePreference) = Unit
        override suspend fun setUnits(units: UnitsPreference) = Unit
        override suspend fun setDataSaverEnabled(enabled: Boolean) = Unit
        override suspend fun setDebugOverlayEnabled(enabled: Boolean) = Unit
    }

    private class FakeMapFilterRepository : MapFilterRepository {
        private val state = MutableStateFlow(MapFilterPreferences())
        override val filters: Flow<MapFilterPreferences> = state

        override suspend fun setEarthquakeTimeWindow(window: MapTimeWindow) {
            state.value = state.value.copy(earthquakeTimeWindow = window)
        }

        override suspend fun setEarthquakeMinMagnitude(minMagnitude: Double) {
            state.value = state.value.copy(earthquakeMinMagnitude = minMagnitude)
        }

        override suspend fun setWildfireTimeWindow(window: MapTimeWindow) {
            state.value = state.value.copy(wildfireTimeWindow = window)
        }

        override suspend fun setDisasterTimeWindow(window: MapTimeWindow) {
            state.value = state.value.copy(disasterTimeWindow = window)
        }

        override suspend fun setEonetTimeWindow(window: MapTimeWindow) {
            state.value = state.value.copy(eonetTimeWindow = window)
        }

        override suspend fun setConflictTimeWindow(window: MapTimeWindow) {
            state.value = state.value.copy(conflictTimeWindow = window)
        }

        override suspend fun resetFilters() {
            state.value = MapFilterPreferences()
        }
    }

    private class FakeLayerRepository(
        initial: List<MapFeature> = emptyList(),
        initialMeta: Map<String, LayerMetaSnapshot> = emptyMap(),
        var nextResult: RefreshResult = RefreshResult.Success,
    ) : LayerRepository {
        private val allFeatures = MutableStateFlow(initial)
        private val meta = MutableStateFlow(initialMeta)
        val refreshedLayers = mutableListOf<String>()

        override fun observeFeatures(layers: Set<String>): Flow<List<MapFeature>> =
            allFeatures.map { list -> list.filter { it.layer in layers } }

        override fun observeAllLayerMeta(): Flow<Map<String, LayerMetaSnapshot>> = meta

        override suspend fun refreshLayer(layer: String, bbox: String?, force: Boolean): RefreshResult {
            refreshedLayers.add(layer)
            return nextResult
        }
    }

    private class FakeAlertPreferencesRepository : com.mizan.atlas.data.alerts.AlertPreferencesRepository {
        private val prefs = MutableStateFlow(com.mizan.atlas.data.alerts.AlertPreferences())
        private val ids = MutableStateFlow<Set<String>>(emptySet())
        private val viewport = MutableStateFlow<com.mizan.atlas.data.alerts.AlertBoundingBox?>(null)
        override val preferences = prefs
        override val notifiedEventIds = ids
        override val lastMapViewport = viewport
        override suspend fun setBackgroundChecksEnabled(enabled: Boolean) = Unit
        override suspend fun setLayerThreshold(layer: com.mizan.atlas.data.alerts.AlertLayer, threshold: Int) = Unit
        override suspend fun setQuietHours(enabled: Boolean, startHourLocal: Int, endHourLocal: Int) = Unit
        override suspend fun togglePresetRegion(regionId: String) = Unit
        override suspend fun setCustomRegion(bounds: com.mizan.atlas.data.alerts.AlertBoundingBox?) = Unit
        override suspend fun clearAllRegions() = Unit
        override suspend fun setLastMapViewport(bounds: com.mizan.atlas.data.alerts.AlertBoundingBox?) {
            viewport.value = bounds
        }
        override suspend fun setDailyDigest(enabled: Boolean, hourLocal: Int, minuteLocal: Int) = Unit
        override suspend fun recordNotifiedIds(newIds: Set<String>) = Unit
    }
}
