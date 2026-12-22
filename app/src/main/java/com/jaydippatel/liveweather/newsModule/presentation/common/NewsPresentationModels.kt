package com.jaydippatel.liveweather.newsModule.presentation.common

import android.content.Context
import androidx.annotation.StringRes
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.newsModule.domain.model.NewsArticle
import com.jaydippatel.liveweather.newsModule.domain.model.NewsCategory
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NewsArticleUiModel(
    val id: String,
    val title: String,
    val description: String,
    val articleUrl: String,
    val imageUrl: String?,
    val formattedTime: String,
    val sourceName: String,
    val publishedAtMillis: Long,
    val category: NewsCategory
)

object NewsArticleMapper {

    private const val MINUTE_MS = 60_000L
    private const val HOUR_MS = 60L * MINUTE_MS
    private const val DAY_MS = 24L * HOUR_MS
    private const val WEEK_MS = 7L * DAY_MS

    fun toUiModel(
        context: Context,
        article: NewsArticle,
        nowMillis: Long = System.currentTimeMillis()
    ): NewsArticleUiModel {
        return NewsArticleUiModel(
            id = article.id,
            title = article.title.trim(),
            description = article.description.trim(),
            articleUrl = article.articleUrl.trim(),
            imageUrl = article.imageUrl?.trim()?.takeIf { it.isNotEmpty() },
            formattedTime = formatTimestamp(context, article.publishedAtMillis, nowMillis),
            sourceName = shortenSource(article.sourceName),
            publishedAtMillis = article.publishedAtMillis,
            category = article.category
        )
    }

    private fun shortenSource(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val firstPart = trimmed
            .split(":", "|", "—", "–", " - ")
            .firstOrNull()
            ?.trim()
            .orEmpty()
            .ifBlank { trimmed }
        return if (firstPart.length > 26) firstPart.take(25).trimEnd() + "…" else firstPart
    }

    @StringRes
    fun categoryTitleRes(category: NewsCategory): Int = when (category) {
        NewsCategory.ALL -> R.string.news_module_all
        NewsCategory.TOP_STORY -> R.string.news_module_top_story
        NewsCategory.TRENDING -> R.string.news_module_trending
    }

    private fun formatTimestamp(
        context: Context,
        publishedAtMillis: Long,
        nowMillis: Long
    ): String {
        if (publishedAtMillis <= 0L) return ""
        val diff = nowMillis - publishedAtMillis
        return when {
            diff < MINUTE_MS -> context.getString(R.string.news_module_just_now)
            diff < HOUR_MS -> {
                val mins = (diff / MINUTE_MS).toInt().coerceAtLeast(1)
                context.getString(R.string.news_module_minutes_ago, mins)
            }
            diff < DAY_MS -> {
                val hours = (diff / HOUR_MS).toInt().coerceAtLeast(1)
                context.getString(R.string.news_module_hours_ago, hours)
            }
            diff < WEEK_MS -> {
                val days = (diff / DAY_MS).toInt().coerceAtLeast(1)
                context.getString(R.string.news_module_days_ago, days)
            }
            else -> SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(publishedAtMillis))
        }
    }
}
