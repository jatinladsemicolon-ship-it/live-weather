package com.jaydippatel.liveweather.data.repository

import com.jaydippatel.liveweather.core.config.ApiProtectionConfig
import com.jaydippatel.liveweather.data.remote.api.WeatherApiService
import com.jaydippatel.liveweather.data.remote.dto.toDomain
import com.jaydippatel.liveweather.domain.model.WeatherAlert
import com.jaydippatel.liveweather.domain.repository.AlertRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject

class AlertRepositoryImpl @Inject constructor(
    private val weatherApiService: WeatherApiService
) : AlertRepository {

    private val cacheMutex = Mutex()
    private val cachedAlerts = linkedMapOf<String, CachedAlerts>()
    private val inFlightRequests = mutableMapOf<String, CompletableDeferred<List<WeatherAlert>>>()

    override suspend fun getWeatherAlerts(query: String): List<WeatherAlert> {
        val normalizedQuery = ApiProtectionConfig.normalizeWeatherQuery(query)
        if (normalizedQuery.isBlank()) return emptyList()

        val cacheKey = ApiProtectionConfig.alertCacheKey(normalizedQuery)
        val now = System.currentTimeMillis()
        val lookup = cacheMutex.withLock {
            val cached = cachedAlerts[cacheKey]
            if (cached != null &&
                ApiProtectionConfig.isAlertCacheFresh(cached.cachedAtMillis, now)
            ) {
                cachedAlerts.remove(cacheKey)
                cachedAlerts[cacheKey] = cached
                RequestLookup.Cached(cached.alerts)
            } else {
                cachedAlerts.remove(cacheKey)
                val currentRequest = inFlightRequests[cacheKey]
                if (currentRequest != null) {
                    RequestLookup.Join(currentRequest)
                } else {
                    CompletableDeferred<List<WeatherAlert>>().also {
                        inFlightRequests[cacheKey] = it
                    }.let(RequestLookup::Load)
                }
            }
        }

        when (lookup) {
            is RequestLookup.Cached -> return lookup.alerts
            is RequestLookup.Join -> return lookup.result.await()
            is RequestLookup.Load -> return loadAndCache(
                query = normalizedQuery,
                cacheKey = cacheKey,
                result = lookup.result
            )
        }
    }

    private suspend fun loadAndCache(
        query: String,
        cacheKey: String,
        result: CompletableDeferred<List<WeatherAlert>>
    ): List<WeatherAlert> {
        try {
            val alerts = weatherApiService.getWeatherAlerts(query).toDomain()
            cacheMutex.withLock {
                cachedAlerts.remove(cacheKey)
                cachedAlerts[cacheKey] = CachedAlerts(
                    alerts = alerts,
                    cachedAtMillis = System.currentTimeMillis()
                )
                while (cachedAlerts.size > ApiProtectionConfig.MAX_CACHED_ALERT_QUERIES) {
                    cachedAlerts.remove(cachedAlerts.keys.first())
                }
            }
            result.complete(alerts)
            return alerts
        } catch (cancellation: CancellationException) {
            result.completeExceptionally(cancellation)
            throw cancellation
        } catch (failure: Throwable) {
            result.completeExceptionally(failure)
            throw failure
        } finally {
            withContext(NonCancellable) {
                cacheMutex.withLock {
                    if (inFlightRequests[cacheKey] === result) {
                        inFlightRequests.remove(cacheKey)
                    }
                }
            }
        }
    }

    private data class CachedAlerts(
        val alerts: List<WeatherAlert>,
        val cachedAtMillis: Long
    )

    private sealed interface RequestLookup {
        data class Cached(val alerts: List<WeatherAlert>) : RequestLookup
        data class Join(val result: CompletableDeferred<List<WeatherAlert>>) : RequestLookup
        data class Load(val result: CompletableDeferred<List<WeatherAlert>>) : RequestLookup
    }
}
