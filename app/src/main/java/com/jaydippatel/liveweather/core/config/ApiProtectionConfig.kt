package com.jaydippatel.liveweather.core.config

import java.util.Locale
import java.util.concurrent.TimeUnit

object ApiProtectionConfig {

    const val FORECAST_CACHE_TTL_MILLIS = 20 * 60 * 1000L
    const val ALERT_CACHE_TTL_MILLIS = 5 * 60 * 1000L
    const val MAX_CACHED_ALERT_QUERIES = 20
    const val SAVED_CITY_WEATHER_CACHE_TTL_MILLIS = 30 * 60 * 1000L
    const val MAX_CACHED_FORECASTS = 10
    const val MAX_PARALLEL_SAVED_CITY_REFRESHES = 3
    const val HOME_REFRESH_COOLDOWN_MILLIS = 2 * 60 * 1000L
    const val SEARCH_DEBOUNCE_MILLIS = 400L
    const val COORDINATE_DECIMAL_PLACES = 2
    const val WEATHER_API_MAX_REQUESTS_PER_MINUTE = 30
    const val WEATHER_API_RATE_WINDOW_MILLIS = 60 * 1000L
    const val MAP_TILE_MAX_CONCURRENT_REQUESTS_PER_HOST = 4
    const val MAP_TILE_MAX_TOTAL_CONCURRENT_REQUESTS = 16

    private val refreshTimesNanos = mutableMapOf<String, Long>()

    fun normalizeWeatherQuery(query: String): String {
        val trimmed = query.trim()
        val coordinates = trimmed.split(',', limit = 2)
        if (coordinates.size != 2) return trimmed

        val latitude = coordinates[0].trim().toDoubleOrNull() ?: return trimmed
        val longitude = coordinates[1].trim().toDoubleOrNull() ?: return trimmed
        if (!latitude.isFinite() || !longitude.isFinite() ||
            latitude !in -90.0..90.0 || longitude !in -180.0..180.0
        ) return trimmed

        return String.format(
            Locale.US,
            "%.${COORDINATE_DECIMAL_PLACES}f,%.${COORDINATE_DECIMAL_PLACES}f",
            latitude,
            longitude
        )
    }

    fun forecastCacheKey(query: String, days: Int): String =
        "forecast:$days:${normalizeWeatherQuery(query)}"

    fun alertCacheKey(query: String): String =
        normalizeWeatherQuery(query).lowercase(Locale.ROOT)

    fun isForecastCacheFresh(cachedAtMillis: Long, nowMillis: Long): Boolean {
        val ageMillis = nowMillis - cachedAtMillis
        return ageMillis in 0..FORECAST_CACHE_TTL_MILLIS
    }

    fun isAlertCacheFresh(cachedAtMillis: Long, nowMillis: Long): Boolean {
        val ageMillis = nowMillis - cachedAtMillis
        return ageMillis in 0..ALERT_CACHE_TTL_MILLIS
    }

    fun tryAcquireHomeRefresh(query: String, nowNanos: Long = System.nanoTime()): Boolean {
        val key = normalizeWeatherQuery(query)
        val cooldownNanos = TimeUnit.MILLISECONDS.toNanos(HOME_REFRESH_COOLDOWN_MILLIS)
        synchronized(refreshTimesNanos) {
            refreshTimesNanos.entries.removeAll { (_, lastRefreshNanos) ->
                nowNanos >= lastRefreshNanos && nowNanos - lastRefreshNanos >= cooldownNanos
            }
            val lastRefreshNanos = refreshTimesNanos[key]
            if (lastRefreshNanos != null &&
                nowNanos >= lastRefreshNanos &&
                nowNanos - lastRefreshNanos < cooldownNanos
            ) {
                return false
            }
            refreshTimesNanos[key] = nowNanos
            return true
        }
    }
}
