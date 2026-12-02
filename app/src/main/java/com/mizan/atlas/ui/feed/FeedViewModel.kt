package com.mizan.atlas.ui.feed

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizan.atlas.data.model.NewsItem
import com.mizan.atlas.data.model.NewsRegion
import com.mizan.atlas.data.repository.NewsRefreshResult
import com.mizan.atlas.data.repository.NewsRepository
import com.mizan.atlas.ui.components.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FeedUiState(
    val selectedRegion: NewsRegion = NewsRegion.GLOBAL,
    val searchQuery: String = "",
    val isRefreshing: Boolean = false,
    val hasMore: Boolean = false,
    val selectedArticleId: String? = null,
    val bannerError: String? = null,
    val contentState: UiState<List<NewsItem>> = UiState.Loading,
)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModel @Inject constructor(
    private val repository: NewsRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val selectedRegion = MutableStateFlow(
        NewsRegion.fromCode(savedStateHandle.get<String>(KEY_REGION)),
    )
    private val searchQuery = MutableStateFlow(
        savedStateHandle.get<String>(KEY_SEARCH_QUERY).orEmpty(),
    )
    private val selectedArticleId = MutableStateFlow(
        savedStateHandle.get<String>(KEY_SELECTED_ARTICLE_ID),
    )
    private val isRefreshing = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val nextCursor = MutableStateFlow<String?>(null)

    private var refreshJob: Job? = null
    private var loadMoreJob: Job? = null
    private var requestGeneration: Long = 0L

    private val itemsFlow = selectedRegion.flatMapLatest { region ->
        repository.observeNews(region)
    }

    val uiState: StateFlow<FeedUiState> = combine(
        itemsFlow,
        selectedRegion,
        searchQuery,
        combine(isRefreshing, errorMessage, nextCursor, selectedArticleId) { refreshing, error, cursor, selectedId ->
            FeedMeta(refreshing, error, cursor, selectedId)
        },
    ) { items, region, query, meta ->
        val trimmed = query.trim()
        val filtered = if (trimmed.isEmpty()) {
            items
        } else {
            items.filter { item ->
                item.title.contains(trimmed, ignoreCase = true) ||
                    item.source.contains(trimmed, ignoreCase = true) ||
                    (item.summary?.contains(trimmed, ignoreCase = true) == true)
            }
        }
        val contentState = when {
            filtered.isEmpty() && meta.refreshing -> UiState.Loading
            filtered.isEmpty() && meta.error != null -> UiState.Error(meta.error)
            filtered.isEmpty() -> UiState.Empty(reason = trimmed)
            else -> UiState.Ready(filtered)
        }
        FeedUiState(
            selectedRegion = region,
            searchQuery = query,
            isRefreshing = meta.refreshing,
            hasMore = meta.cursor != null,
            selectedArticleId = meta.selectedId,
            bannerError = if (filtered.isNotEmpty()) meta.error else null,
            contentState = contentState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FeedUiState(
            selectedRegion = selectedRegion.value,
            searchQuery = searchQuery.value,
            selectedArticleId = selectedArticleId.value,
        ),
    )

    init {
        refresh()
    }

    fun selectRegion(region: NewsRegion) {
        if (selectedRegion.value == region) return
        selectedRegion.value = region
        savedStateHandle[KEY_REGION] = region.code
        nextCursor.value = null
        errorMessage.value = null
        selectArticle(null)
        refresh(region)
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
        savedStateHandle[KEY_SEARCH_QUERY] = query
    }

    fun selectArticle(articleId: String?) {
        selectedArticleId.value = articleId
        savedStateHandle[KEY_SELECTED_ARTICLE_ID] = articleId
    }

    fun dismissError() {
        errorMessage.value = null
    }

    fun refresh(region: NewsRegion = selectedRegion.value) {
        refreshJob?.cancel()
        loadMoreJob?.cancel()
        val gen = ++requestGeneration
        refreshJob = viewModelScope.launch {
            isRefreshing.value = true
            errorMessage.value = null
            val result = repository.refresh(region)
            if (gen == requestGeneration && selectedRegion.value == region) {
                when (result) {
                    is NewsRefreshResult.Success -> nextCursor.value = result.nextCursor
                    is NewsRefreshResult.Error -> errorMessage.value = result.message
                }
                isRefreshing.value = false
            }
        }
    }

    fun loadMore() {
        val cursor = nextCursor.value ?: return
        if (isRefreshing.value || loadMoreJob?.isActive == true) return
        val region = selectedRegion.value
        val gen = requestGeneration
        loadMoreJob = viewModelScope.launch {
            isRefreshing.value = true
            val result = repository.loadMore(region, cursor)
            if (gen == requestGeneration && selectedRegion.value == region) {
                when (result) {
                    is NewsRefreshResult.Success -> nextCursor.value = result.nextCursor
                    is NewsRefreshResult.Error -> errorMessage.value = result.message
                }
                isRefreshing.value = false
            }
        }
    }

    companion object {
        const val KEY_REGION = "feed_region"
        const val KEY_SEARCH_QUERY = "feed_search_query"
        const val KEY_SELECTED_ARTICLE_ID = "feed_selected_article_id"
    }
}

private data class FeedMeta(
    val refreshing: Boolean,
    val error: String?,
    val cursor: String?,
    val selectedId: String?,
)
