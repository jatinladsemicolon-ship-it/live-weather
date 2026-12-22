package com.jaydippatel.liveweather.newsModule.presentation.list

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.newsModule.core.NewsError
import com.jaydippatel.liveweather.newsModule.core.NewsResult
import com.jaydippatel.liveweather.newsModule.domain.model.NewsArticle
import com.jaydippatel.liveweather.newsModule.domain.model.NewsCategory
import com.jaydippatel.liveweather.newsModule.domain.usecase.LoadNewsCategoryUseCase
import com.jaydippatel.liveweather.newsModule.domain.usecase.ReadCachedNewsUseCase
import com.jaydippatel.liveweather.newsModule.domain.usecase.ValidateNewsArticleUseCase
import com.jaydippatel.liveweather.newsModule.domain.validation.NewsPager
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsArticleMapper
import com.jaydippatel.liveweather.newsModule.presentation.common.NewsArticleUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class NewsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val loadNewsCategoryUseCase: LoadNewsCategoryUseCase,
    private val readCachedNewsUseCase: ReadCachedNewsUseCase,
    private val validateNewsArticleUseCase: ValidateNewsArticleUseCase
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow(NewsCategory.ALL)
    val selectedCategory: StateFlow<NewsCategory> = _selectedCategory.asStateFlow()

    private val _uiState = MutableStateFlow<NewsUiState>(NewsUiState.Loading)
    val uiState: StateFlow<NewsUiState> = _uiState.asStateFlow()

    private var allArticles: List<NewsArticle> = emptyList()
    private var visibleCount: Int = 0
    private var fromCache: Boolean = false
    private var loadJob: Job? = null

    init {
        selectCategory(NewsCategory.ALL, forceRefresh = false)
    }

    fun selectCategory(category: NewsCategory, forceRefresh: Boolean = true) {
        _selectedCategory.value = category
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val cached = readCachedNewsUseCase(category)
            if (cached.isNotEmpty()) {
                allArticles = cached
                fromCache = false
                emitFirstPage(category, isRefreshing = true)
            } else {
                allArticles = emptyList()
                visibleCount = 0
                fromCache = false
                _uiState.value = NewsUiState.Loading
            }

            when (val result = loadNewsCategoryUseCase(category, forceRefresh)) {
                is NewsResult.Success -> {
                    val articles = result.data.articles
                    allArticles = articles
                    fromCache = result.data.fromCache
                    if (articles.isEmpty()) {
                        visibleCount = 0
                        _uiState.value = NewsUiState.Empty(category)
                    } else {
                        emitFirstPage(category, isRefreshing = false)
                    }
                }
                is NewsResult.Error -> {
                    if (cached.isEmpty()) {
                        val messageRes = when (result.error) {
                            NewsError.EmptyFeed -> R.string.news_module_empty
                            else -> R.string.news_module_load_error
                        }
                        _uiState.value = NewsUiState.Error(category, messageRes)
                    } else {
                        fromCache = true
                        emitFirstPage(category, isRefreshing = false)
                    }
                }
            }
        }
    }

    fun retry() {
        selectCategory(_selectedCategory.value, forceRefresh = true)
    }

    fun loadMore() {
        if (allArticles.isEmpty()) return
        val next = NewsPager.loadMore(allArticles, visibleCount)
        visibleCount = next.visibleCount
        val now = System.currentTimeMillis()
        _uiState.value = NewsUiState.Content(
            category = _selectedCategory.value,
            articles = next.articles.map { NewsArticleMapper.toUiModel(appContext, it, now) },
            canLoadMore = next.canLoadMore,
            fromCache = fromCache,
            isRefreshing = false
        )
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

    private fun emitFirstPage(category: NewsCategory, isRefreshing: Boolean) {
        val first = NewsPager.firstPage(allArticles)
        visibleCount = first.visibleCount
        val now = System.currentTimeMillis()
        _uiState.value = NewsUiState.Content(
            category = category,
            articles = first.articles.map { NewsArticleMapper.toUiModel(appContext, it, now) },
            canLoadMore = first.canLoadMore,
            fromCache = fromCache,
            isRefreshing = isRefreshing
        )
    }
}
