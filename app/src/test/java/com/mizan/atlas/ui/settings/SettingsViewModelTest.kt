package com.mizan.atlas.ui.settings

import com.mizan.atlas.data.settings.AppSettings
import com.mizan.atlas.data.settings.SettingsRepository
import com.mizan.atlas.data.settings.ThemePreference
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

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
    fun updatesThemeUnitsDataSaverAndDebugOverlay() = runTest {
        val repo = FakeSettingsRepository()
        val vm = SettingsViewModel(repo)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }

        assertEquals(ThemePreference.SYSTEM, vm.uiState.value.theme)

        vm.setTheme(ThemePreference.DARK)
        vm.setUnits(UnitsPreference.IMPERIAL)
        vm.setDataSaverEnabled(true)
        vm.setDebugOverlayEnabled(true)

        val state = vm.uiState.value
        assertEquals(ThemePreference.DARK, state.theme)
        assertEquals(UnitsPreference.IMPERIAL, state.units)
        assertTrue(state.dataSaverEnabled)
        assertTrue(state.debugOverlayEnabled)
        job.cancel()
    }

    private class FakeSettingsRepository : SettingsRepository {
        private val state = MutableStateFlow(AppSettings())
        override val settings: Flow<AppSettings> = state

        override suspend fun setTheme(theme: ThemePreference) {
            state.value = state.value.copy(theme = theme)
        }

        override suspend fun setUnits(units: UnitsPreference) {
            state.value = state.value.copy(units = units)
        }

        override suspend fun setDataSaverEnabled(enabled: Boolean) {
            state.value = state.value.copy(dataSaverEnabled = enabled)
        }

        override suspend fun setDebugOverlayEnabled(enabled: Boolean) {
            state.value = state.value.copy(debugOverlayEnabled = enabled)
        }
    }
}
