package com.jaydippatel.liveweather.newsModule.domain.validation

import com.jaydippatel.liveweather.newsModule.domain.model.NewsArticle

object NewsFeedNormalizer {

    fun dedupeAndSort(articles: List<NewsArticle>): List<NewsArticle> {
        val result = mutableListOf<NewsArticle>()
        for (article in articles.sortedByDescending { it.publishedAtMillis }) {
            if (article.title.isBlank() || article.articleUrl.isBlank()) continue
            val duplicate = result.any { existing -> isDuplicate(existing, article) }
            if (!duplicate) {
                result += article
            }
        }
        return result
    }

    fun isDuplicate(first: NewsArticle, second: NewsArticle): Boolean {
        val firstUrl = first.articleUrl.trim().lowercase()
        val secondUrl = second.articleUrl.trim().lowercase()
        if (firstUrl.isNotBlank() && firstUrl == secondUrl) return true
        if (first.id.isNotBlank() && first.id == second.id) return true
        val firstTitle = first.title.trim().lowercase()
        val secondTitle = second.title.trim().lowercase()
        return firstTitle.isNotBlank() && firstTitle == secondTitle
    }
}
