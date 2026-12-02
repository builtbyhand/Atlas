package com.mizan.atlas.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizan.atlas.data.model.NewsItem
import com.mizan.atlas.data.model.NewsRegion
import com.mizan.atlas.data.repository.NewsRefreshResult
import com.mizan.atlas.data.repository.NewsRepository
import com.mizan.atlas.ui.components.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
    val contentState: UiState<List<NewsItem>> = UiState.Loading,
)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModel @Inject constructor(
    private val repository: NewsRepository,
) : ViewModel() {

    private val selectedRegion = MutableStateFlow(NewsRegion.GLOBAL)
    private val searchQuery = MutableStateFlow("")
    private val isRefreshing = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)
    private val nextCursor = MutableStateFlow<String?>(null)
    private val selectedArticleId = MutableStateFlow<String?>(null)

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
            contentState = contentState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = FeedUiState(),
    )

    init {
        refresh()
    }

    fun selectRegion(region: NewsRegion) {
        if (selectedRegion.value == region) return
        selectedRegion.value = region
        nextCursor.value = null
        selectedArticleId.value = null
        refresh(region)
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun selectArticle(articleId: String?) {
        selectedArticleId.value = articleId
    }

    fun refresh(region: NewsRegion = selectedRegion.value) {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            errorMessage.value = null
            when (val result = repository.refresh(region)) {
                is NewsRefreshResult.Success -> nextCursor.value = result.nextCursor
                is NewsRefreshResult.Error -> errorMessage.value = result.message
            }
            isRefreshing.value = false
        }
    }

    fun loadMore() {
        val cursor = nextCursor.value ?: return
        if (isRefreshing.value) return
        val region = selectedRegion.value
        viewModelScope.launch {
            isRefreshing.value = true
            when (val result = repository.loadMore(region, cursor)) {
                is NewsRefreshResult.Success -> nextCursor.value = result.nextCursor
                is NewsRefreshResult.Error -> errorMessage.value = result.message
            }
            isRefreshing.value = false
        }
    }
}

private data class FeedMeta(
    val refreshing: Boolean,
    val error: String?,
    val cursor: String?,
    val selectedId: String?,
)
