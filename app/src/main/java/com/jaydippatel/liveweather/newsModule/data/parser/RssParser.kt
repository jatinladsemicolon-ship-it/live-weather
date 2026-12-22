package com.jaydippatel.liveweather.newsModule.data.parser

import android.util.Xml
import com.jaydippatel.liveweather.newsModule.domain.model.NewsArticle
import com.jaydippatel.liveweather.newsModule.domain.model.NewsCategory
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import java.util.Locale

class RssParser {

    fun parse(
        input: InputStream,
        defaultSourceName: String,
        category: NewsCategory
    ): List<NewsArticle> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true)
        parser.setInput(input, null)

        val items = mutableListOf<NewsArticle>()
        var channelTitle = defaultSourceName
        var event = parser.eventType
        var inItem = false
        var title = ""
        var link = ""
        var guid = ""
        var pubDate = ""
        var itemSource = ""
        var imageUrl = ""
        var description = ""
        var tag = ""

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    tag = parser.name.orEmpty().lowercase(Locale.US)
                    if (tag == "item" || tag == "entry") {
                        inItem = true
                        title = ""
                        link = ""
                        guid = ""
                        pubDate = ""
                        itemSource = ""
                        imageUrl = ""
                        description = ""
                    } else if (inItem && tag == "link") {
                        val href = parser.getAttributeValue(null, "href").orEmpty()
                        if (href.isNotBlank() && link.isEmpty()) link = href
                    } else if (inItem && (tag == "enclosure" || tag == "thumbnail" || tag == "content")) {
                        val url = parser.getAttributeValue(null, "url").orEmpty()
                        if (imageUrl.isEmpty() && url.isNotBlank()) imageUrl = url
                    }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> {
                    val text = parser.text?.trim().orEmpty()
                    if (text.isEmpty()) {
                        // skip empty text
                    } else if (!inItem && tag == "title" && channelTitle == defaultSourceName) {
                        channelTitle = NewsHtmlUtils.stripHtml(text).ifBlank { defaultSourceName }
                    } else if (inItem) {
                        when (tag) {
                            "title" -> if (title.isEmpty()) title = text
                            "link" -> if (link.isEmpty()) link = text
                            "guid", "id" -> if (guid.isEmpty()) guid = text
                            "pubdate", "published", "updated", "date" -> if (pubDate.isEmpty()) pubDate = text
                            "source" -> if (itemSource.isEmpty()) itemSource = text
                            "description", "summary", "encoded" -> if (description.isEmpty()) description = text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val end = parser.name.orEmpty().lowercase(Locale.US)
                    if ((end == "item" || end == "entry") && inItem) {
                        buildArticle(
                            title = title,
                            link = link,
                            guid = guid,
                            pubDate = pubDate,
                            itemSource = itemSource,
                            imageUrl = imageUrl,
                            description = description,
                            defaultSource = channelTitle.ifBlank { defaultSourceName },
                            category = category
                        )?.let { items += it }
                        inItem = false
                    }
                    tag = ""
                }
            }
            event = parser.next()
        }
        return items
    }

    private fun buildArticle(
        title: String,
        link: String,
        guid: String,
        pubDate: String,
        itemSource: String,
        imageUrl: String,
        description: String,
        defaultSource: String,
        category: NewsCategory
    ): NewsArticle? {
        val cleanTitle = NewsHtmlUtils.stripHtml(title)
        val cleanLink = link.trim()
        if (cleanTitle.isBlank() || cleanLink.isBlank()) return null
        val cleanDescription = NewsHtmlUtils.stripHtml(description).take(2_000)
        val resolvedImage = imageUrl.trim().ifBlank {
            NewsHtmlUtils.extractImageFromHtml(description).orEmpty()
        }.ifBlank { null }
        val id = guid.ifBlank { cleanLink }
        return NewsArticle(
            id = id,
            title = cleanTitle,
            description = cleanDescription,
            articleUrl = cleanLink,
            imageUrl = resolvedImage,
            publishedAtMillis = NewsDateUtils.parsePubDate(pubDate) ?: 0L,
            sourceName = NewsHtmlUtils.stripHtml(itemSource).ifBlank { defaultSource },
            category = category
        )
    }
}
