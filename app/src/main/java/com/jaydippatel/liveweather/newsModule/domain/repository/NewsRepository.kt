package com.jaydippatel.liveweather.newsModule.domain.repository

import com.jaydippatel.liveweather.newsModule.core.NewsResult
import com.jaydippatel.liveweather.newsModule.domain.model.NewsArticle
import com.jaydippatel.liveweather.newsModule.domain.model.NewsCategory
import com.jaydippatel.liveweather.newsModule.domain.model.NewsFeed

interface NewsRepository {
    suspend fun loadCategory(category: NewsCategory, forceRefresh: Boolean = false): NewsResult<NewsFeed>
    suspend fun readCache(category: NewsCategory): List<NewsArticle>
}
