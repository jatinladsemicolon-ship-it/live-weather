package com.jaydippatel.liveweather.newsModule.data.repository

import com.jaydippatel.liveweather.newsModule.core.NewsDispatcherProvider
import com.jaydippatel.liveweather.newsModule.core.NewsError
import com.jaydippatel.liveweather.newsModule.core.NewsResult
import com.jaydippatel.liveweather.newsModule.data.local.NewsCacheDataSource
import com.jaydippatel.liveweather.newsModule.data.remote.RssNewsDataSource
import com.jaydippatel.liveweather.newsModule.domain.catalog.NewsFeedCatalogs
import com.jaydippatel.liveweather.newsModule.domain.model.NewsArticle
import com.jaydippatel.liveweather.newsModule.domain.model.NewsCategory
import com.jaydippatel.liveweather.newsModule.domain.model.NewsFeed
import com.jaydippatel.liveweather.newsModule.domain.repository.NewsRepository
import com.jaydippatel.liveweather.newsModule.domain.validation.NewsFeedNormalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NewsRepositoryImpl @Inject constructor(
    private val remoteDataSource: RssNewsDataSource,
    private val cacheDataSource: NewsCacheDataSource,
    private val dispatchers: NewsDispatcherProvider
) : NewsRepository {

    override suspend fun loadCategory(
        category: NewsCategory,
        forceRefresh: Boolean
    ): NewsResult<NewsFeed> = withContext(dispatchers.io) {
        try {
            val catalog = NewsFeedCatalogs.catalogFor(category)
            val fetched = coroutineScope {
                catalog.feedUrls.map { url ->
                    async {
                        runCatching { remoteDataSource.fetchFeed(url, category) }
                            .getOrDefault(emptyList())
                    }
                }.awaitAll().flatten()
            }
            val normalized = NewsFeedNormalizer.dedupeAndSort(fetched)
            if (normalized.isNotEmpty()) {
                cacheDataSource.save(category, normalized)
                NewsResult.Success(
                    NewsFeed(category = category, articles = normalized, fromCache = false)
                )
            } else {
                cacheFallback(category)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (io: IOException) {
            cacheFallback(category, NewsError.NetworkUnavailable)
        } catch (error: Exception) {
            cacheFallback(category, NewsError.Unknown(error.message))
        }
    }

    override suspend fun readCache(category: NewsCategory): List<NewsArticle> =
        withContext(dispatchers.io) {
            cacheDataSource.load(category)
        }

    private fun cacheFallback(
        category: NewsCategory,
        emptyError: NewsError = NewsError.EmptyFeed
    ): NewsResult<NewsFeed> {
        val cached = cacheDataSource.load(category)
        return if (cached.isNotEmpty()) {
            NewsResult.Success(
                NewsFeed(category = category, articles = cached, fromCache = true)
            )
        } else {
            NewsResult.Error(emptyError)
        }
    }
}
