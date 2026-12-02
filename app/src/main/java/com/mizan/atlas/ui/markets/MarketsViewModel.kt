package com.mizan.atlas.ui.markets

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mizan.atlas.data.model.MarketCategory
import com.mizan.atlas.data.model.MarketSeries
import com.mizan.atlas.data.repository.MarketsRepository
import com.mizan.atlas.data.repository.RefreshResult
import com.mizan.atlas.ui.components.UiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MarketsUiState(
    val selectedCategory: MarketCategory = MarketCategory.ALL,
    val isRefreshing: Boolean = false,
    val updatedAt: String? = null,
    val bannerError: String? = null,
    val contentState: UiState<List<MarketSeries>> = UiState.Loading,
)

@HiltViewModel
class MarketsViewModel @Inject constructor(
    private val repository: MarketsRepository,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val selectedCategory = MutableStateFlow(
        MarketCategory.fromCode(savedStateHandle.get<String>(KEY_CATEGORY)),
    )
    private val isRefreshing = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<MarketsUiState> = combine(
        repository.snapshot,
        selectedCategory,
        isRefreshing,
        errorMessage,
    ) { snapshot, category, refreshing, error ->
        val allSeries = snapshot?.series.orEmpty()
        val filtered = if (category == MarketCategory.ALL) {
            allSeries
        } else {
            allSeries.filter { it.category == category }
        }
        val contentState = when {
            filtered.isEmpty() && refreshing -> UiState.Loading
            filtered.isEmpty() && error != null -> UiState.Error(error)
            filtered.isEmpty() -> UiState.Empty(reason = "")
            else -> UiState.Ready(filtered)
        }
        MarketsUiState(
            selectedCategory = category,
            isRefreshing = refreshing,
            updatedAt = snapshot?.updatedAt,
            bannerError = if (filtered.isNotEmpty()) error else null,
            contentState = contentState,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MarketsUiState(selectedCategory = selectedCategory.value),
    )

    init {
        refresh()
    }

    fun selectCategory(category: MarketCategory) {
        if (selectedCategory.value == category) return
        selectedCategory.value = category
        savedStateHandle[KEY_CATEGORY] = category.code
    }

    fun dismissError() {
        errorMessage.value = null
    }

    fun refresh() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            errorMessage.value = null
            when (val result = repository.refresh()) {
                is RefreshResult.Success -> Unit
                is RefreshResult.Failure -> errorMessage.value = result.message
            }
            isRefreshing.value = false
        }
    }

    companion object {
        const val KEY_CATEGORY = "markets_category"
    }
}
