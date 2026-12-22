package com.jaydippatel.liveweather.newsModule.domain.catalog

import com.jaydippatel.liveweather.newsModule.domain.model.NewsCategory
import com.jaydippatel.liveweather.newsModule.domain.model.NewsFeedCatalog

object NewsFeedCatalogs {

    fun catalogFor(category: NewsCategory): NewsFeedCatalog = when (category) {
        NewsCategory.ALL -> NewsFeedCatalog(
            category = category,
            feedUrls = listOf(
                "https://feeds.bbci.co.uk/news/world/rss.xml",
                "https://www.thehindu.com/news/national/feeder/default.rss",
                "https://timesofindia.indiatimes.com/rssfeedstopstories.cms",
                "https://news.google.com/rss?hl=en-IN&gl=IN&ceid=IN:en"
            )
        )
        NewsCategory.TOP_STORY -> NewsFeedCatalog(
            category = category,
            feedUrls = listOf(
                "https://feeds.bbci.co.uk/news/rss.xml",
                "https://timesofindia.indiatimes.com/rssfeedstopstories.cms"
            )
        )
        NewsCategory.TRENDING -> NewsFeedCatalog(
            category = category,
            feedUrls = listOf(
                "https://feeds.bbci.co.uk/news/technology/rss.xml",
                "https://www.thehindu.com/sci-tech/technology/feeder/default.rss",
                "https://feeds.bbci.co.uk/news/entertainment_and_arts/rss.xml"
            )
        )
    }
}
