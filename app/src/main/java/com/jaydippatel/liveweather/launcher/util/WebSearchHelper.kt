package com.jaydippatel.liveweather.launcher.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.jaydippatel.liveweather.launcher.config.launcherConfig

object WebSearchHelper {

    fun buildSearchUrl(context: Context, query: String): String {
        val trimmed = query.trim()
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            return trimmed
        }
        val encodedQuery = Uri.encode(trimmed)
        return when (context.launcherConfig.searchEngine.lowercase()) {
            "bing" -> "https://www.bing.com/search?q=$encodedQuery"
            "duckduckgo" -> "https://duckduckgo.com/?q=$encodedQuery"
            "yahoo" -> "https://search.yahoo.com/search?p=$encodedQuery"
            else -> "https://www.google.com/search?q=$encodedQuery"
        }
    }

    fun openWebSearch(context: Context, query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        SmartSearchHistory.add(context, trimmed)
        val searchUrl = buildSearchUrl(context, trimmed)
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(searchUrl))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}
