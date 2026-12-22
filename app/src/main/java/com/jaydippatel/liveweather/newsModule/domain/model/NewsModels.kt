package com.jaydippatel.liveweather.newsModule.domain.model

enum class NewsCategory {
    ALL,
    TOP_STORY,
    TRENDING
}

data class NewsArticle(
    val id: String,
    val title: String,
    val description: String = "",
    val articleUrl: String,
    val imageUrl: String? = null,
    val publishedAtMillis: Long = 0L,
    val sourceName: String = "",
    val category: NewsCategory = NewsCategory.ALL
)

data class NewsFeed(
    val category: NewsCategory,
    val articles: List<NewsArticle>,
    val fromCache: Boolean
)

data class NewsFeedCatalog(
    val category: NewsCategory,
    val feedUrls: List<String>
)
