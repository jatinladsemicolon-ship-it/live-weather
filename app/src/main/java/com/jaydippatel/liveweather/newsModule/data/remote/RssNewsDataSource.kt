package com.jaydippatel.liveweather.newsModule.data.remote

import com.jaydippatel.liveweather.newsModule.core.NewsConstants
import com.jaydippatel.liveweather.newsModule.data.parser.RssParser
import com.jaydippatel.liveweather.newsModule.domain.model.NewsArticle
import com.jaydippatel.liveweather.newsModule.domain.model.NewsCategory
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RssNewsDataSource @Inject constructor(
    private val parser: RssParser
) {

    fun fetchFeed(feedUrl: String, category: NewsCategory): List<NewsArticle> {
        val connection = (URL(feedUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = NewsConstants.CONNECT_TIMEOUT_MS
            readTimeout = NewsConstants.READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", NewsConstants.HTTP_USER_AGENT)
            setRequestProperty(
                "Accept",
                "application/rss+xml, application/atom+xml, application/xml, text/xml, */*"
            )
            setRequestProperty("Accept-Encoding", "identity")
        }
        return try {
            if (connection.responseCode !in 200..299) {
                emptyList()
            } else {
                connection.inputStream.use { stream ->
                    parser.parse(stream, guessSourceName(feedUrl), category)
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun guessSourceName(feedUrl: String): String {
        return when {
            feedUrl.contains("bbci.co.uk", ignoreCase = true) -> "BBC"
            feedUrl.contains("thehindu.com", ignoreCase = true) -> "The Hindu"
            feedUrl.contains("indiatimes.com", ignoreCase = true) -> "Times of India"
            feedUrl.contains("news.google.com", ignoreCase = true) -> "Google News"
            else -> runCatching {
                URI(feedUrl).host.orEmpty().replace("www.", "").ifBlank { "News" }
            }.getOrDefault("News")
        }
    }
}
