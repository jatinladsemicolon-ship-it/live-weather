package com.jaydippatel.liveweather.launcher.model

/**
 * Represents a single news article in the app library feed.
 */
data class NewsItem(
    val title: String,
    val source: String,
    val timeAgo: String,
    val articleUrl: String,
    val category: String = "Trending",
    val imageUrl: String = "",
)
