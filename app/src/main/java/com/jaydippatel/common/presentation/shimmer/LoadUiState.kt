package com.jaydippatel.common.presentation.shimmer

sealed interface LoadUiState<out T> {
    data object Loading : LoadUiState<Nothing>
    data class Content<T>(val data: T) : LoadUiState<T>
    data object Empty : LoadUiState<Nothing>
    data class Error(val message: CharSequence? = null) : LoadUiState<Nothing>
}
