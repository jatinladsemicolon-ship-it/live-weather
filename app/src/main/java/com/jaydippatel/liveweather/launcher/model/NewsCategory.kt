package com.jaydippatel.liveweather.launcher.model

/**
 * News categories for the app library news feed.
 */
enum class NewsCategory(val id: String) {
    TECH("tech"),
    SPORTS("sports"),
    BUSINESS("business"),
    INDIA("india");

    companion object {
        fun fromId(id: String?): NewsCategory =
            entries.find { it.id == id } ?: INDIA
    }
}

/**
 * RSS feed source configuration.
 */
data class RssSource(
    val id: String,
    val name: String,
    val feedUrl: String,
    val category: NewsCategory
)
