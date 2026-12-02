package com.mizan.atlas.ui.map

import androidx.lifecycle.SavedStateHandle
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.data.repository.LayerMetaSnapshot
import com.mizan.atlas.data.repository.LayerRepository
import com.mizan.atlas.data.repository.RefreshResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
        val vm = MapViewModel(repo, SavedStateHandle())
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

        vm.setLayerSheetOpen(true)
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
        val vm = MapViewModel(repo, SavedStateHandle())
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
        val vm = MapViewModel(repo, SavedStateHandle())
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
}
