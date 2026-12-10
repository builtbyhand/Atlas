package com.mizan.atlas.ui.alerts

import com.mizan.atlas.data.alerts.AlertLayer
import com.mizan.atlas.data.alerts.AlertPreferences
import com.mizan.atlas.data.alerts.AlertPreferencesRepository
import com.mizan.atlas.data.local.AlertHistoryDao
import com.mizan.atlas.data.local.AlertHistoryEntity
import com.mizan.atlas.data.model.PointWeather
import com.mizan.atlas.data.model.SpaceWeatherKp
import com.mizan.atlas.data.model.SpaceWeatherStatus
import com.mizan.atlas.data.model.TsunamiStatus
import com.mizan.atlas.data.repository.TelemetryStatusRepository
import com.mizan.atlas.data.settings.UnitsPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AlertsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun updatesThresholdsQuietHoursAndClearsHistory() = runTest {
        val prefsRepo = FakeAlertPreferencesRepository()
        val dao = FakeAlertsDao()
        val vm = AlertsViewModel(prefsRepo, dao, FakeTelemetryRepo())
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }

        assertTrue(vm.uiState.value.preferences.backgroundChecksEnabled)
        assertEquals(1, vm.uiState.value.history.size)
        assertEquals(2.67, vm.uiState.value.spaceWeather?.currentKp?.value ?: 0.0, 0.01)
        assertTrue(vm.uiState.value.tsunami?.messages?.isEmpty() == true)

        vm.setBackgroundChecksEnabled(false)
        vm.setLayerThreshold(AlertLayer.EARTHQUAKES, 4)
        vm.setQuietHours(enabled = true, startHourLocal = 21, endHourLocal = 6)
        vm.clearHistory()

        val state = vm.uiState.value
        assertFalse(state.preferences.backgroundChecksEnabled)
        assertEquals(4, state.preferences.thresholdFor(AlertLayer.EARTHQUAKES))
        assertTrue(state.preferences.quietHoursEnabled)
        assertEquals(21, state.preferences.quietStartHourLocal)
        assertEquals(6, state.preferences.quietEndHourLocal)
        assertTrue(state.history.isEmpty())
        job.cancel()
    }

    private class FakeAlertPreferencesRepository : AlertPreferencesRepository {
        private val prefsFlow = MutableStateFlow(AlertPreferences())
        private val idsFlow = MutableStateFlow<Set<String>>(emptySet())
        private val viewportFlow = MutableStateFlow<com.mizan.atlas.data.alerts.AlertBoundingBox?>(null)

        override val preferences: Flow<AlertPreferences> = prefsFlow
        override val notifiedEventIds: Flow<Set<String>> = idsFlow
        override val lastMapViewport: Flow<com.mizan.atlas.data.alerts.AlertBoundingBox?> = viewportFlow

        override suspend fun setBackgroundChecksEnabled(enabled: Boolean) {
            prefsFlow.value = prefsFlow.value.copy(backgroundChecksEnabled = enabled)
        }

        override suspend fun setLayerThreshold(layer: AlertLayer, threshold: Int) {
            prefsFlow.value = prefsFlow.value.copy(
                severityThresholds = prefsFlow.value.severityThresholds + (layer to threshold),
            )
        }

        override suspend fun setQuietHours(enabled: Boolean, startHourLocal: Int, endHourLocal: Int) {
            prefsFlow.value = prefsFlow.value.copy(
                quietHoursEnabled = enabled,
                quietStartHourLocal = startHourLocal,
                quietEndHourLocal = endHourLocal,
            )
        }

        override suspend fun togglePresetRegion(regionId: String) {
            val current = prefsFlow.value.selectedRegionIds
            prefsFlow.value = prefsFlow.value.copy(
                selectedRegionIds = if (regionId in current) current - regionId else current + regionId,
            )
        }

        override suspend fun setCustomRegion(bounds: com.mizan.atlas.data.alerts.AlertBoundingBox?) {
            prefsFlow.value = prefsFlow.value.copy(customRegion = bounds)
        }

        override suspend fun clearAllRegions() {
            prefsFlow.value = prefsFlow.value.copy(selectedRegionIds = emptySet(), customRegion = null)
        }

        override suspend fun setLastMapViewport(bounds: com.mizan.atlas.data.alerts.AlertBoundingBox?) {
            viewportFlow.value = bounds
        }

        override suspend fun setDailyDigest(enabled: Boolean, hourLocal: Int, minuteLocal: Int) {
            prefsFlow.value = prefsFlow.value.copy(
                dailyDigestEnabled = enabled,
                dailyDigestHourLocal = hourLocal,
                dailyDigestMinuteLocal = minuteLocal,
            )
        }

        override suspend fun recordNotifiedIds(newIds: Set<String>) {
            idsFlow.value = idsFlow.value + newIds
        }
    }

    private class FakeTelemetryRepo : TelemetryStatusRepository {
        override suspend fun fetchSpaceWeather(): Result<SpaceWeatherStatus> = Result.success(
            SpaceWeatherStatus(
                currentKp = SpaceWeatherKp(
                    value = 2.67,
                    timeTag = "2026-12-08T03:00:00",
                    status = "estimated",
                ),
            ),
        )

        override suspend fun fetchTsunami(): Result<TsunamiStatus> =
            Result.success(TsunamiStatus(messages = emptyList()))

        override suspend fun fetchPointWeather(
            lat: Double,
            lon: Double,
            units: UnitsPreference,
        ): Result<PointWeather> = Result.success(PointWeather())

        override suspend fun fetchFlights(
            lat: Double,
            lon: Double,
            radiusNm: Int,
        ): com.mizan.atlas.data.model.FlightsFetchResult =
            com.mizan.atlas.data.model.FlightsFetchResult.Unavailable("Flights unavailable")
    }

    private class FakeAlertsDao : AlertHistoryDao {
        private val history = MutableStateFlow(
            listOf(
                AlertHistoryEntity(
                    id = "eq:1",
                    layer = "earthquakes",
                    title = "M 6.0",
                    severity = 3,
                    source = "USGS",
                    triggeredAtEpochMs = 1_764_672_000_000L,
                ),
            ),
        )

        override fun observeAlertHistory(): Flow<List<AlertHistoryEntity>> = history
        override suspend fun insertAlertHistory(items: List<AlertHistoryEntity>) {
            history.value = items + history.value
        }
        override suspend fun clearAlertHistory() {
            history.value = emptyList()
        }
    }
}
