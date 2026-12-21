package com.jaydippatel.liveweather.launcher.util

import android.content.Context

object SmartSearchHistory {

    private const val PREFS = "smart_search_history"
    private const val KEY_QUERIES = "queries"
    private const val MAX_ITEMS = 10

    fun load(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_QUERIES, "")
            .orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
    }

    fun add(context: Context, query: String) {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return
        val next = (listOf(cleaned) + load(context).filter { !it.equals(cleaned, ignoreCase = true) })
            .take(MAX_ITEMS)
        save(context, next)
    }

    fun remove(context: Context, query: String) {
        save(context, load(context).filter { !it.equals(query, ignoreCase = true) })
    }

    private fun save(context: Context, items: List<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_QUERIES, items.joinToString("\n"))
            .apply()
    }
}
