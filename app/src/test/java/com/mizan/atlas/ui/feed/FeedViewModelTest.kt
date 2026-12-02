package com.mizan.atlas.ui.feed

import com.mizan.atlas.data.model.NewsItem
import com.mizan.atlas.data.model.NewsRegion
import com.mizan.atlas.data.repository.NewsRefreshResult
import com.mizan.atlas.data.repository.NewsRepository
import com.mizan.atlas.ui.components.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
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
class FeedViewModelTest {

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
    fun initialLoad_emitsReadyItemsAndTracksCursor() = runTest {
        val repo = FakeNewsRepository(
            initialItems = listOf(
                sampleItem("1", "Storm batters coast", "europe"),
                sampleItem("2", "Central bank holds rates", "global"),
            ),
            nextCursor = "30",
        )
        val vm = FeedViewModel(repo)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }

        val state = vm.uiState.value
        assertTrue(state.contentState is UiState.Ready)
        val ready = state.contentState as UiState.Ready
        assertEquals(2, ready.data.size)
        assertTrue(state.hasMore)
        assertFalse(state.isRefreshing)
        job.cancel()
    }

    @Test
    fun selectRegion_filtersObservedItems() = runTest {
        val repo = FakeNewsRepository(
            initialItems = listOf(
                sampleItem("1", "European grid update", "europe"),
                sampleItem("2", "Pacific cyclone alert", "oceania"),
            ),
        )
        val vm = FeedViewModel(repo)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }

        vm.selectRegion(NewsRegion.EUROPE)
        val state = vm.uiState.value
        assertEquals(NewsRegion.EUROPE, state.selectedRegion)
        val ready = state.contentState as UiState.Ready
        assertEquals(1, ready.data.size)
        assertEquals("1", ready.data.first().id)
        job.cancel()
    }

    @Test
    fun updateSearchQuery_filtersMatchingHeadlinesAndShowsEmpty() = runTest {
        val repo = FakeNewsRepository(
            initialItems = listOf(
                sampleItem("1", "Volcano alert issued", "oceania"),
                sampleItem("2", "Trade corridor talks", "asia"),
            ),
        )
        val vm = FeedViewModel(repo)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }

        vm.updateSearchQuery("volcano")
        val matched = vm.uiState.value.contentState as UiState.Ready
        assertEquals(1, matched.data.size)
        assertEquals("1", matched.data.first().id)

        vm.updateSearchQuery("nonexistent-topic")
        assertTrue(vm.uiState.value.contentState is UiState.Empty)
        job.cancel()
    }

    @Test
    fun refreshFailureWithNoCache_emitsErrorState() = runTest {
        val repo = FakeNewsRepository(
            initialItems = emptyList(),
            refreshResult = NewsRefreshResult.Error("Offline"),
        )
        val vm = FeedViewModel(repo)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }

        val state = vm.uiState.value
        assertTrue(state.contentState is UiState.Error)
        assertEquals("Offline", (state.contentState as UiState.Error).message)
        job.cancel()
    }

    private fun sampleItem(id: String, title: String, region: String): NewsItem = NewsItem(
        id = id,
        title = title,
        source = "BBC News",
        region = region,
        publishedAtEpochMs = 1_764_672_000_000L,
        publishedAtIso = "2026-12-02T10:00:00.000Z",
        url = "https://example.com/$id",
    )

    private class FakeNewsRepository(
        initialItems: List<NewsItem>,
        private val nextCursor: String? = null,
        private val refreshResult: NewsRefreshResult? = null,
    ) : NewsRepository {
        private val itemsFlow = MutableStateFlow(initialItems)

        override fun observeNews(region: NewsRegion): Flow<List<NewsItem>> =
            itemsFlow.map { items ->
                if (region == NewsRegion.GLOBAL) {
                    items
                } else {
                    items.filter { it.region == region.code }
                }
            }

        override suspend fun refresh(region: NewsRegion, limit: Int): NewsRefreshResult =
            refreshResult ?: NewsRefreshResult.Success(nextCursor = nextCursor)

        override suspend fun loadMore(
            region: NewsRegion,
            cursor: String,
            limit: Int,
        ): NewsRefreshResult = NewsRefreshResult.Success(nextCursor = null)
    }
}
