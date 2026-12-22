package com.jaydippatel.liveweather.newsModule.domain.usecase

import com.jaydippatel.liveweather.newsModule.core.NewsConstants
import com.jaydippatel.liveweather.newsModule.core.NewsError
import com.jaydippatel.liveweather.newsModule.core.NewsResult
import com.jaydippatel.liveweather.newsModule.core.NewsValidationFailureReason
import com.jaydippatel.liveweather.newsModule.domain.model.NewsArticle
import com.jaydippatel.liveweather.newsModule.domain.model.NewsCategory
import com.jaydippatel.liveweather.newsModule.domain.model.NewsFeed
import com.jaydippatel.liveweather.newsModule.domain.repository.NewsRepository
import com.jaydippatel.liveweather.newsModule.domain.validation.NewsPager
import javax.inject.Inject

class LoadNewsPreviewUseCase @Inject constructor(
    private val newsRepository: NewsRepository
) {
    suspend operator fun invoke(
        forceRefresh: Boolean = false,
        limit: Int = NewsConstants.PREVIEW_LIMIT
    ): NewsResult<NewsFeed> {
        if (limit <= 0) {
            return NewsResult.Error(
                NewsError.ValidationError(NewsValidationFailureReason.INVALID_LIMIT)
            )
        }
        return when (val result = newsRepository.loadCategory(NewsCategory.ALL, forceRefresh)) {
            is NewsResult.Error -> result
            is NewsResult.Success -> NewsResult.Success(
                result.data.copy(articles = NewsPager.preview(result.data.articles, limit))
            )
        }
    }
}

class LoadNewsCategoryUseCase @Inject constructor(
    private val newsRepository: NewsRepository
) {
    suspend operator fun invoke(
        category: NewsCategory,
        forceRefresh: Boolean = false
    ): NewsResult<NewsFeed> {
        return newsRepository.loadCategory(category, forceRefresh)
    }
}

class ReadCachedNewsUseCase @Inject constructor(
    private val newsRepository: NewsRepository
) {
    suspend operator fun invoke(category: NewsCategory): List<NewsArticle> {
        return newsRepository.readCache(category)
    }
}

class ValidateNewsArticleUseCase @Inject constructor() {
    operator fun invoke(article: NewsArticle): NewsResult<NewsArticle> {
        if (article.articleUrl.isBlank()) {
            return NewsResult.Error(
                NewsError.ValidationError(NewsValidationFailureReason.BLANK_ARTICLE_URL)
            )
        }
        return NewsResult.Success(article)
    }
}
