package com.jaydippatel.liveweather.launcher.util

import android.content.Context
import android.text.Html
import android.util.Xml
import com.jaydippatel.common.AppLogger
import com.jaydippatel.liveweather.launcher.model.NewsCategory
import com.jaydippatel.liveweather.launcher.model.NewsItem
import com.jaydippatel.liveweather.launcher.model.RssSource
import org.xmlpull.v1.XmlPullParser
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Fetches and parses RSS feeds for the launcher app-library news section.
 *
 * Sources and categories are fixed (Tech / Sports / Business / India).
 * In a future iteration these can be made remotely configurable.
 *
 * Network calls must NOT run on the main thread — use with [lifecycleScope.launch { withContext(Dispatchers.IO) }].
 */
object NewsFeedProvider {

    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
    private const val MAX_ITEMS = 10

    private val allSources: List<RssSource> = listOf(
        // Tech
        RssSource("google_tech",  "Google News",    googleTopic("TECHNOLOGY"),                                           NewsCategory.TECH),
        RssSource("techcrunch",   "TechCrunch",     "https://techcrunch.com/feed/",                                      NewsCategory.TECH),
        RssSource("verge",        "The Verge",      "https://www.theverge.com/rss/index.xml",                            NewsCategory.TECH),
        RssSource("bbc_tech",     "BBC Tech",       "https://feeds.bbci.co.uk/news/technology/rss.xml",                  NewsCategory.TECH),
        RssSource("ie_tech",      "Indian Express", "https://indianexpress.com/section/technology/feed/",                NewsCategory.TECH),
        // Sports
        RssSource("google_sports","Google News",    googleTopic("SPORTS"),                                               NewsCategory.SPORTS),
        RssSource("bbc_sport",    "BBC Sport",      "https://feeds.bbci.co.uk/sport/rss.xml",                            NewsCategory.SPORTS),
        RssSource("espn",         "ESPN",           "https://www.espn.com/espn/rss/news",                                NewsCategory.SPORTS),
        RssSource("cricinfo",     "ESPNCricinfo",   "https://www.espncricinfo.com/rss/content/story/feeds/0.xml",         NewsCategory.SPORTS),
        RssSource("sky_sports",   "Sky Sports",     "https://www.skysports.com/rss/12040",                               NewsCategory.SPORTS),
        // Business
        RssSource("google_biz",   "Google News",    googleTopic("BUSINESS"),                                             NewsCategory.BUSINESS),
        RssSource("et",           "Economic Times", "https://economictimes.indiatimes.com/rssfeedstopstories.cms",        NewsCategory.BUSINESS),
        RssSource("bbc_biz",      "BBC Business",   "https://feeds.bbci.co.uk/news/business/rss.xml",                    NewsCategory.BUSINESS),
        RssSource("mint",         "Mint",           "https://www.livemint.com/rss/news",                                 NewsCategory.BUSINESS),
        RssSource("hindu_biz",    "The Hindu",      "https://www.thehindu.com/business/feeder/default.rss",              NewsCategory.BUSINESS),
        // India
        RssSource("google_india", "Google News",    "https://news.google.com/rss?hl=en-IN&gl=IN&ceid=IN:en",             NewsCategory.INDIA),
        RssSource("ndtv",         "NDTV",           "https://feeds.feedburner.com/ndtvnews-india-news",                  NewsCategory.INDIA),
        RssSource("toi",          "Times of India", "https://timesofindia.indiatimes.com/rssfeedstopstories.cms",        NewsCategory.INDIA),
        RssSource("hindu_india",  "The Hindu",      "https://www.thehindu.com/news/national/feeder/default.rss",         NewsCategory.INDIA),
        RssSource("ie_india",     "Indian Express", "https://indianexpress.com/section/india/feed/",                     NewsCategory.INDIA),
    )

    fun sourcesFor(category: NewsCategory): List<RssSource> =
        allSources.filter { it.category == category }

    fun selectedSource(context: Context): RssSource {
        val category = NewsPrefs.category(context)
        val sources = sourcesFor(category)
        val savedId = NewsPrefs.sourceId(context, category)
        return sources.find { it.id == savedId } ?: sources.first()
    }

    fun loadNews(source: RssSource): List<NewsItem> = try {
        fetchRss(source).ifEmpty { fallbackNews(source.category) }
    } catch (_: Exception) {
        fallbackNews(source.category)
    }

    private fun googleTopic(topic: String): String =
        "https://news.google.com/rss/headlines/section/topic/$topic?hl=en-IN&gl=IN&ceid=IN:en"

    private fun fetchRss(source: RssSource): List<NewsItem> {
        val connection = (URL(source.feedUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 12_000
            readTimeout = 12_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", USER_AGENT)
            setRequestProperty("Accept", "application/rss+xml, application/atom+xml, application/xml, text/xml, */*")
            setRequestProperty("Accept-Encoding", "identity")
        }
        return try {
            if (connection.responseCode !in 200..299) return emptyList()
            connection.inputStream.use { parseFeed(it, source) }
        } finally {
            connection.disconnect()
        }
    }

    private fun parseFeed(input: java.io.InputStream, source: RssSource): List<NewsItem> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)
        val items = mutableListOf<NewsItem>()
        var event = parser.eventType
        var inItem = false
        var title = ""; var link = ""; var pubDate = ""; var itemSource = ""; var imageUrl = ""; var tag = ""
        while (event != XmlPullParser.END_DOCUMENT && items.size < MAX_ITEMS) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    tag = parser.name.orEmpty().lowercase(Locale.US)
                    if (tag == "item" || tag == "entry") {
                        inItem = true; title = ""; link = ""; pubDate = ""; itemSource = ""; imageUrl = ""
                    } else if (inItem && tag == "link") {
                        val href = parser.getAttributeValue(null, "href")
                        if (!href.isNullOrBlank() && link.isEmpty()) link = href
                    } else if (inItem && tag == "enclosure") {
                        val url = parser.getAttributeValue(null, "url").orEmpty()
                        val type = parser.getAttributeValue(null, "type").orEmpty()
                        if (imageUrl.isEmpty() && isLikelyImageUrl(url, type)) imageUrl = url
                    } else if (inItem && (tag == "content" || tag == "thumbnail")) {
                        val url = parser.getAttributeValue(null, "url").orEmpty()
                        if (imageUrl.isEmpty() && isLikelyImageUrl(url, null)) imageUrl = url
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    if (inItem) {
                        val text = parser.text?.trim().orEmpty()
                        if (text.isNotEmpty()) when (tag) {
                            "title"                             -> if (title.isEmpty()) title = text
                            "link"                              -> if (link.isEmpty()) link = text
                            "pubdate","published","updated","dc:date" -> if (pubDate.isEmpty()) pubDate = text
                            "source"                            -> if (itemSource.isEmpty()) itemSource = text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val end = parser.name.orEmpty().lowercase(Locale.US)
                    if ((end == "item" || end == "entry") && inItem) {
                        val cleanTitle = decodeHtml(title)
                        val cleanLink = link.trim()
                        if (cleanTitle.isNotBlank() && cleanLink.isNotBlank()) {
                            items += NewsItem(
                                title = cleanTitle,
                                source = decodeHtml(itemSource).ifBlank { source.name },
                                timeAgo = formatTimeAgo(pubDate),
                                articleUrl = cleanLink,
                                category = source.category.id,
                                imageUrl = imageUrl.trim(),
                            ).also {
                                AppLogger.d("Jatin","Imgage ${imageUrl}")
                            }
                        }
                        inItem = false
                    }
                    tag = ""
                }
            }
            event = parser.next()
        }
        return items
    }

    private fun isLikelyImageUrl(url: String, mimeType: String?): Boolean {
        if (url.isBlank()) return false
        if (!mimeType.isNullOrBlank() && mimeType.startsWith("image", ignoreCase = true)) return true
        return url.contains(Regex("\\.(jpg|jpeg|png|webp|gif)(\\?|$)", RegexOption.IGNORE_CASE))
    }

    private fun decodeHtml(value: String): String {
        if (value.isBlank()) return value
        return Html.fromHtml(value, Html.FROM_HTML_MODE_LEGACY).toString().trim()
    }

    private fun formatTimeAgo(raw: String): String {
        val time = parseDate(raw) ?: return ""
        val diff = (System.currentTimeMillis() - time).coerceAtLeast(0L)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
        return when {
            minutes < 1    -> "Just now"
            minutes < 60   -> "$minutes mins ago"
            minutes < 1440 -> "${minutes / 60} hours ago"
            else           -> "${minutes / 1440} days ago"
        }
    }

    private fun parseDate(raw: String): Long? {
        if (raw.isBlank()) return null
        val patterns = listOf(
            "EEE, dd MMM yyyy HH:mm:ss z",
            "EEE, dd MMM yyyy HH:mm:ss Z",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ssXXX"
        )
        for (pattern in patterns) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale.US)
                if (pattern.contains("'Z'")) fmt.timeZone = TimeZone.getTimeZone("UTC")
                val parsed = fmt.parse(raw)
                if (parsed != null) return parsed.time
            } catch (_: Exception) { }
        }
        return null
    }

    private fun fallbackNews(category: NewsCategory): List<NewsItem> = when (category) {
        NewsCategory.TECH     -> listOf(NewsItem("Tech Giants Unveil AI Innovations at Global Summit", "TechCrunch", "2 hours ago", "https://news.google.com", category.id))
        NewsCategory.SPORTS   -> listOf(NewsItem("India vs Australia T20: Squad and Schedule Announced", "ESPNCricinfo", "3 hours ago", "https://news.google.com", category.id))
        NewsCategory.BUSINESS -> listOf(NewsItem("RBI Keeps Repo Rate Unchanged: Key Takeaways", "Economic Times", "1 hour ago", "https://news.google.com", category.id))
        NewsCategory.INDIA    -> listOf(NewsItem("ISRO Prepares for Next-Gen Satellite Launch", "Times of India", "42 mins ago", "https://news.google.com", category.id))
    }
}
