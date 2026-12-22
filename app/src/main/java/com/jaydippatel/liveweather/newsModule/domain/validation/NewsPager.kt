package com.jaydippatel.liveweather.newsModule.domain.validation

import com.jaydippatel.liveweather.newsModule.core.NewsConstants
import com.jaydippatel.liveweather.newsModule.domain.model.NewsArticle

data class NewsPage(
    val articles: List<NewsArticle>,
    val visibleCount: Int,
    val canLoadMore: Boolean
)

object NewsPager {

    fun preview(articles: List<NewsArticle>, limit: Int = NewsConstants.PREVIEW_LIMIT): List<NewsArticle> {
        val safeLimit = limit.coerceAtLeast(0)
        return articles.take(safeLimit)
    }

    fun firstPage(articles: List<NewsArticle>, pageSize: Int = NewsConstants.PAGE_SIZE): NewsPage {
        return page(articles, pageSize)
    }

    fun loadMore(
        articles: List<NewsArticle>,
        currentVisibleCount: Int,
        pageSize: Int = NewsConstants.PAGE_SIZE
    ): NewsPage {
        return page(articles, currentVisibleCount + pageSize)
    }

    private fun page(articles: List<NewsArticle>, visibleCount: Int): NewsPage {
        val safeCount = visibleCount.coerceAtLeast(0)
        val slice = articles.take(safeCount)
        return NewsPage(
            articles = slice,
            visibleCount = slice.size,
            canLoadMore = slice.size < articles.size
        )
    }
}
