package com.jaydippatel.liveweather.newsModule.data.local

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.jaydippatel.liveweather.newsModule.core.NewsConstants
import com.jaydippatel.liveweather.newsModule.domain.model.NewsArticle
import com.jaydippatel.liveweather.newsModule.domain.model.NewsCategory
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NewsCacheDataSource @Inject constructor(
    @ApplicationContext context: Context,
    private val gson: Gson
) {

    private val prefs = context.getSharedPreferences(NewsConstants.CACHE_PREFS_NAME, Context.MODE_PRIVATE)
    private val listType = object : TypeToken<List<NewsArticle>>() {}.type

    fun load(category: NewsCategory): List<NewsArticle> {
        val raw = prefs.getString(key(category), null) ?: return emptyList()
        return runCatching {
            gson.fromJson<List<NewsArticle>>(raw, listType).orEmpty()
        }.getOrDefault(emptyList())
    }

    fun save(category: NewsCategory, articles: List<NewsArticle>) {
        prefs.edit().putString(key(category), gson.toJson(articles, listType)).apply()
    }

    private fun key(category: NewsCategory): String = "news_cache_v1_${category.name}"
}
