package com.jaydippatel.liveweather.launcher.model

/**
 * Represents a search query in the launcher app search history.
 */
data class SearchHistory(
    var id: Long? = null,
    var query: String,
    var timestamp: Long = System.currentTimeMillis()
)
