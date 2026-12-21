package com.jaydippatel.liveweather.launcher.util

import android.content.Context
import com.jaydippatel.liveweather.launcher.model.NewsCategory

/**
 * Manages user preferences for news feed category and RSS source selection.
 */
object NewsPrefs {

    private const val PREFS = "news_feed_prefs"
    private const val KEY_CATEGORY = "category"
    private const val KEY_SOURCE_PREFIX = "source_"

    fun category(context: Context): NewsCategory {
        return NewsCategory.fromId(
            prefs(context).getString(KEY_CATEGORY, NewsCategory.INDIA.id)
        )
    }

    fun setCategory(context: Context, category: NewsCategory) {
        prefs(context).edit().putString(KEY_CATEGORY, category.id).apply()
    }

    fun sourceId(context: Context, category: NewsCategory): String {
        return prefs(context).getString(KEY_SOURCE_PREFIX + category.id, "").orEmpty()
    }

    fun setSourceId(context: Context, category: NewsCategory, sourceId: String) {
        prefs(context).edit().putString(KEY_SOURCE_PREFIX + category.id, sourceId).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
