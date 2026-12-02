package com.mizan.atlas.ui.markets

import androidx.lifecycle.SavedStateHandle
import com.mizan.atlas.data.model.MarketCategory
import com.mizan.atlas.data.model.MarketSeries
import com.mizan.atlas.data.model.MarketsSnapshot
import com.mizan.atlas.data.repository.MarketsRepository
import com.mizan.atlas.data.repository.RefreshResult
import com.mizan.atlas.ui.components.UiState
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
class MarketsViewModelTest {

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
    fun filtersByCategoryAndPersistsInSavedStateHandle() = runTest {
        val repo = FakeMarketsRepository(
            MarketsSnapshot(
                updatedAt = "2026-12-02T15:05:00.000Z",
                series = listOf(
                    MarketSeries(
                        symbol = "USD/EUR",
                        name = "USD / Euro",
                        category = MarketCategory.FX,
                        price = 0.92,
                        changePercent = 0.5,
                        updatedAt = "2026-12-02",
                        points = listOf(0.91, 0.92),
                    ),
                    MarketSeries(
                        symbol = "US10Y",
                        name = "US 10Y",
                        category = MarketCategory.MACRO,
                        price = 4.93,
                        changePercent = -0.2,
                        updatedAt = "2026-12-02",
                        points = listOf(4.94, 4.93),
                    ),
                ),
            ),
        )
        val savedState = SavedStateHandle()
        val vm = MarketsViewModel(repo, savedState)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }

        val allReady = vm.uiState.value.contentState as UiState.Ready
        assertEquals(2, allReady.data.size)

        vm.selectCategory(MarketCategory.FX)
        val fxReady = vm.uiState.value.contentState as UiState.Ready
        assertEquals(1, fxReady.data.size)
        assertEquals("USD/EUR", fxReady.data.first().symbol)
        assertEquals(MarketCategory.FX.code, savedState.get<String>(MarketsViewModel.KEY_CATEGORY))
        job.cancel()
    }

    @Test
    fun refreshFailureWithCachedData_surfacesBannerError() = runTest {
        val repo = FakeMarketsRepository(
            initialSnapshot = MarketsSnapshot(
                updatedAt = "2026-12-02T15:05:00.000Z",
                series = listOf(
                    MarketSeries(
                        symbol = "USD/EUR",
                        name = "USD / Euro",
                        category = MarketCategory.FX,
                        price = 0.92,
                        changePercent = 0.5,
                        updatedAt = "2026-12-02",
                        points = listOf(0.91, 0.92),
                    ),
                ),
            ),
            refreshResult = RefreshResult.Failure("Timeout"),
        )
        val vm = MarketsViewModel(repo, SavedStateHandle())
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }

        assertTrue(vm.uiState.value.contentState is UiState.Ready)
        assertEquals("Timeout", vm.uiState.value.bannerError)
        vm.dismissError()
        assertEquals(null, vm.uiState.value.bannerError)
        job.cancel()
    }

    private class FakeMarketsRepository(
        initialSnapshot: MarketsSnapshot?,
        private val refreshResult: RefreshResult = RefreshResult.Success,
    ) : MarketsRepository {
        private val state = MutableStateFlow(initialSnapshot)
        override val snapshot: Flow<MarketsSnapshot?> = state
        override suspend fun refresh(): RefreshResult = refreshResult
    }
}
