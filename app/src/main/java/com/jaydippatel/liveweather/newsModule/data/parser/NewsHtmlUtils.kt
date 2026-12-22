package com.jaydippatel.liveweather.newsModule.data.parser

import android.text.Html

object NewsHtmlUtils {

    fun stripHtml(raw: String): String {
        if (raw.isBlank()) return ""
        return Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString().trim()
    }

    fun extractImageFromHtml(raw: String): String? {
        if (raw.isBlank()) return null
        val match = IMG_SRC.find(raw) ?: return null
        return match.groupValues.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
    }

    private val IMG_SRC = Regex("""<img[^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
}
