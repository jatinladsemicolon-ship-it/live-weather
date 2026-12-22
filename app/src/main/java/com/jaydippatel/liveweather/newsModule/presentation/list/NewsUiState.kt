package com.jaydippatel.liveweather.newsModule.presentation.list

import androidx.annotation.StringRes
import com.jaydippatel.liveweather.newsModule.domain.model.NewsCategory
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsArticleUiModel

sealed interface NewsUiState {
    data object Loading : NewsUiState
    data class Content(
        val category: NewsCategory,
        val articles: List<NewsArticleUiModel>,
        val canLoadMore: Boolean,
        val fromCache: Boolean,
        val isRefreshing: Boolean = false
    ) : NewsUiState

    data class Empty(val category: NewsCategory) : NewsUiState
    data class Error(
        val category: NewsCategory,
        @param:StringRes val messageRes: Int
    ) : NewsUiState
}
