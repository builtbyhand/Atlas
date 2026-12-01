package com.mizan.atlas.ui.components

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Empty(val reason: String, val actionLabel: String? = null) : UiState<Nothing>
    data class Error(val message: String) : UiState<Nothing>
    data class Ready<T>(val data: T, val offlineAgeLabel: String? = null) : UiState<T>
}
