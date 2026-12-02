package com.mizan.atlas.ui.feed

import androidx.lifecycle.SavedStateHandle
import com.mizan.atlas.data.model.NewsItem
import com.mizan.atlas.data.model.NewsRegion
import com.mizan.atlas.data.repository.NewsRefreshResult
import com.mizan.atlas.data.repository.NewsRepository
import com.mizan.atlas.ui.components.UiState
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.Assert.assertNull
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
        val vm = FeedViewModel(repo, SavedStateHandle())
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
        val vm = FeedViewModel(repo, SavedStateHandle())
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
    fun selectRegion_whilePreviousRefreshInFlight_alwaysRefreshesNewRegionAndIgnoresStaleCursor() = runTest {
        val globalDeferred = CompletableDeferred<NewsRefreshResult>()
        val europeDeferred = CompletableDeferred<NewsRefreshResult>()
        val repo = FakeNewsRepository(
            initialItems = listOf(sampleItem("1", "European update", "europe")),
            refreshOverrides = mapOf(
                NewsRegion.GLOBAL to globalDeferred,
                NewsRegion.EUROPE to europeDeferred,
            ),
        )
        val vm = FeedViewModel(repo, SavedStateHandle())
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }

        assertTrue(vm.uiState.value.isRefreshing)

        // Switch region while GLOBAL refresh is still in-flight
        vm.selectRegion(NewsRegion.EUROPE)
        assertEquals(NewsRegion.EUROPE, vm.uiState.value.selectedRegion)
        assertTrue(vm.uiState.value.isRefreshing)

        // Complete EUROPE without cursor, then complete stale GLOBAL with a cursor
        europeDeferred.complete(NewsRefreshResult.Success(nextCursor = null))
        globalDeferred.complete(NewsRefreshResult.Success(nextCursor = "stale-cursor"))

        val state = vm.uiState.value
        assertFalse(state.isRefreshing)
        assertFalse(state.hasMore)
        assertEquals(listOf(NewsRegion.GLOBAL, NewsRegion.EUROPE), repo.refreshedRegions)
        job.cancel()
    }

    @Test
    fun refreshFailureWithCachedItems_surfacesBannerErrorAndDismissClearsIt() = runTest {
        val repo = FakeNewsRepository(
            initialItems = listOf(sampleItem("1", "Cached story", "global")),
            refreshResult = NewsRefreshResult.Error("Network timeout"),
        )
        val vm = FeedViewModel(repo, SavedStateHandle())
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }

        val state = vm.uiState.value
        assertTrue(state.contentState is UiState.Ready)
        assertEquals("Network timeout", state.bannerError)

        vm.dismissError()
        assertNull(vm.uiState.value.bannerError)
        job.cancel()
    }

    @Test
    fun savedStateHandle_persistsAndRestoresRegionSearchAndSelectedArticle() = runTest {
        val savedState = SavedStateHandle(
            mapOf(
                FeedViewModel.KEY_REGION to NewsRegion.EUROPE.code,
                FeedViewModel.KEY_SEARCH_QUERY to "grid",
                FeedViewModel.KEY_SELECTED_ARTICLE_ID to "1",
            ),
        )
        val repo = FakeNewsRepository(
            initialItems = listOf(
                sampleItem("1", "European grid update", "europe"),
                sampleItem("2", "Another story", "europe"),
            ),
        )
        val vm = FeedViewModel(repo, savedState)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            vm.uiState.collect()
        }

        val restored = vm.uiState.value
        assertEquals(NewsRegion.EUROPE, restored.selectedRegion)
        assertEquals("grid", restored.searchQuery)
        assertEquals("1", restored.selectedArticleId)

        vm.selectRegion(NewsRegion.ASIA)
        vm.updateSearchQuery("port")
        vm.selectArticle("99")

        assertEquals(NewsRegion.ASIA.code, savedState.get<String>(FeedViewModel.KEY_REGION))
        assertEquals("port", savedState.get<String>(FeedViewModel.KEY_SEARCH_QUERY))
        assertEquals("99", savedState.get<String>(FeedViewModel.KEY_SELECTED_ARTICLE_ID))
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
        val vm = FeedViewModel(repo, SavedStateHandle())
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
        val vm = FeedViewModel(repo, SavedStateHandle())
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
        private val refreshOverrides: Map<NewsRegion, CompletableDeferred<NewsRefreshResult>> = emptyMap(),
    ) : NewsRepository {
        private val itemsFlow = MutableStateFlow(initialItems)
        val refreshedRegions = mutableListOf<NewsRegion>()

        override fun observeNews(region: NewsRegion): Flow<List<NewsItem>> =
            itemsFlow.map { items ->
                if (region == NewsRegion.GLOBAL) {
                    items
                } else {
                    items.filter { it.region == region.code }
                }
            }

        override suspend fun refresh(region: NewsRegion, limit: Int): NewsRefreshResult {
            refreshedRegions += region
            val deferred = refreshOverrides[region]
            if (deferred != null) {
                return deferred.await()
            }
            return refreshResult ?: NewsRefreshResult.Success(nextCursor = nextCursor)
        }

        override suspend fun loadMore(
            region: NewsRegion,
            cursor: String,
            limit: Int,
        ): NewsRefreshResult = NewsRefreshResult.Success(nextCursor = null)
    }
}
