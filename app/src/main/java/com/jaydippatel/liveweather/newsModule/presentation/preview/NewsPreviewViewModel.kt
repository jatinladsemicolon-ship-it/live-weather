package com.jaydippatel.liveweather.newsModule.presentation.preview

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.newsModule.core.NewsConstants
import com.jaydippatel.liveweather.newsModule.core.NewsResult
import com.jaydippatel.liveweather.newsModule.domain.model.NewsArticle
import com.jaydippatel.liveweather.newsModule.domain.model.NewsCategory
import com.jaydippatel.liveweather.newsModule.domain.usecase.LoadNewsPreviewUseCase
import com.jaydippatel.liveweather.newsModule.domain.usecase.ReadCachedNewsUseCase
import com.jaydippatel.liveweather.newsModule.domain.usecase.ValidateNewsArticleUseCase
import com.jaydippatel.liveweather.newsModule.domain.validation.NewsPager
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsArticleMapper
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsArticleUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface NewsPreviewUiState {
    data object Loading : NewsPreviewUiState
    data class Content(val articles: List<NewsArticleUiModel>) : NewsPreviewUiState
    data object Hidden : NewsPreviewUiState
}

@HiltViewModel
class NewsPreviewViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val loadNewsPreviewUseCase: LoadNewsPreviewUseCase,
    private val readCachedNewsUseCase: ReadCachedNewsUseCase,
    private val validateNewsArticleUseCase: ValidateNewsArticleUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow<NewsPreviewUiState>(NewsPreviewUiState.Loading)
    val uiState: StateFlow<NewsPreviewUiState> = _uiState.asStateFlow()

    init {
        loadPreview()
    }

    private fun loadPreview() {
        viewModelScope.launch {
            val cached = NewsPager.preview(
                readCachedNewsUseCase(NewsCategory.ALL),
                NewsConstants.PREVIEW_LIMIT
            )
            if (cached.isNotEmpty()) {
                val now = System.currentTimeMillis()
                _uiState.value = NewsPreviewUiState.Content(
                    cached.map { NewsArticleMapper.toUiModel(appContext, it, now) }
                )
            }

            when (val result = loadNewsPreviewUseCase(forceRefresh = false, limit = NewsConstants.PREVIEW_LIMIT)) {
                is NewsResult.Success -> {
                    val articles = result.data.articles
                    if (articles.isNotEmpty()) {
                        val now = System.currentTimeMillis()
                        _uiState.value = NewsPreviewUiState.Content(
                            articles.map { NewsArticleMapper.toUiModel(appContext, it, now) }
                        )
                    } else if (cached.isEmpty()) {
                        _uiState.value = NewsPreviewUiState.Hidden
                    }
                }
                is NewsResult.Error -> {
                    if (cached.isEmpty()) {
                        _uiState.value = NewsPreviewUiState.Hidden
                    }
                }
            }
        }
    }

    fun validateArticleForOpen(item: NewsArticleUiModel): NewsArticle? {
        val candidate = NewsArticle(
            id = item.id,
            title = item.title,
            description = item.description,
            articleUrl = item.articleUrl,
            imageUrl = item.imageUrl,
            publishedAtMillis = item.publishedAtMillis,
            sourceName = item.sourceName,
            category = item.category
        )
        return (validateNewsArticleUseCase(candidate) as? NewsResult.Success)?.data
    }
}
