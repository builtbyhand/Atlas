package com.mizan.atlas.ui.map

import androidx.lifecycle.SavedStateHandle
import com.mizan.atlas.data.model.MapFeature
import com.mizan.atlas.data.repository.EarthquakeRepository
import com.mizan.atlas.data.repository.RefreshResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
    fun loadsFeaturesSelectsAndTogglesLayer() = runTest(dispatcher) {
        val sample = MapFeature(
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
        val repo = FakeEarthquakeRepository(initial = listOf(sample))
        val vm = MapViewModel(repo, SavedStateHandle())
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.onCameraIdle(35.6, 139.7, 7.2, 15.0, 10.0)
        advanceUntilIdle()
        assertEquals(35.6, vm.uiState.value.cameraState.lat, 0.001)
        assertEquals(7.2, vm.uiState.value.cameraState.zoom, 0.001)

        assertTrue(vm.uiState.value.earthquakesEnabled)
        assertEquals(1, vm.uiState.value.features.size)

        vm.selectFeature("usgs:1")
        advanceUntilIdle()
        assertEquals("usgs:1", vm.uiState.value.selectedFeature?.id)
        assertNotNull(vm.uiState.value.flyToTarget)

        vm.consumeFlyTo()
        advanceUntilIdle()
        assertNull(vm.uiState.value.flyToTarget)

        vm.toggleEarthquakesLayer()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.earthquakesEnabled)
        assertTrue(vm.uiState.value.features.isEmpty())
        assertNull(vm.uiState.value.selectedFeature)

        collectJob.cancel()
    }

    @Test
    fun refreshFailureSurfacesErrorMessage() = runTest(dispatcher) {
        val repo = FakeEarthquakeRepository(nextResult = RefreshResult.Failure("Timeout"))
        val vm = MapViewModel(repo, SavedStateHandle())
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals("Timeout", vm.uiState.value.errorMessage)
        assertFalse(vm.uiState.value.isRefreshing)

        collectJob.cancel()
    }

    private class FakeEarthquakeRepository(
        initial: List<MapFeature> = emptyList(),
        var nextResult: RefreshResult = RefreshResult.Success,
    ) : EarthquakeRepository {
        private val features = MutableStateFlow(initial)
        private val updatedAt = MutableStateFlow<Long?>(1_700_000_000_000L)

        override fun observeEarthquakes(): Flow<List<MapFeature>> = features
        override fun observeUpdatedAtEpochMs(): Flow<Long?> = updatedAt
        override suspend fun refresh(bbox: String?, force: Boolean): RefreshResult = nextResult
    }
}
