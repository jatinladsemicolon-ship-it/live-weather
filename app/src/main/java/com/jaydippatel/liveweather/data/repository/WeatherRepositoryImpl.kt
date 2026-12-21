package com.jaydippatel.liveweather.data.repository

import com.google.gson.Gson
import com.jaydippatel.common.AppLogger
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.core.config.ApiProtectionConfig
import com.jaydippatel.liveweather.data.local.dao.WeatherForecastCacheDao
import com.jaydippatel.liveweather.data.local.entity.WeatherForecastCacheEntity
import com.jaydippatel.liveweather.data.remote.ApiRequestPolicy
import com.jaydippatel.liveweather.data.remote.api.WeatherApiService
import com.jaydippatel.liveweather.data.remote.dto.toDomain
import com.jaydippatel.liveweather.domain.model.RadarPreviewInfo
import com.jaydippatel.liveweather.domain.model.WeatherOverview
import com.jaydippatel.liveweather.domain.repository.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.tan

class WeatherRepositoryImpl @Inject constructor(
    private val weatherApiService: WeatherApiService,
    private val appPreferences: AppPreferences,
    private val weatherForecastCacheDao: WeatherForecastCacheDao,
    private val gson: Gson,
    private val apiRequestPolicy: ApiRequestPolicy
) : WeatherRepository {

    override suspend fun getWeatherForecast(query: String, days: Int): WeatherOverview =
        coroutineScope {
            require(query.isNotBlank()) { "Weather query parameter 'q' cannot be blank." }
            val normalizedQuery = ApiProtectionConfig.normalizeWeatherQuery(query)
            val cacheKey = ApiProtectionConfig.forecastCacheKey(normalizedQuery, days)
            val cached = readCachedWeatherForecast(cacheKey)
            if (cached != null && ApiProtectionConfig.isForecastCacheFresh(
                    cachedAtMillis = cached.first,
                    nowMillis = System.currentTimeMillis()
                )
            ) {
                return@coroutineScope cached.second
            }

            apiRequestPolicy.getOrLoadForecast(cacheKey) {
                val latestCached = readCachedWeatherForecast(cacheKey)
                if (latestCached != null && ApiProtectionConfig.isForecastCacheFresh(
                        cachedAtMillis = latestCached.first,
                        nowMillis = System.currentTimeMillis()
                    )
                ) {
                    return@getOrLoadForecast latestCached.second
                }

                val forecastDeferred = async {
                    weatherApiService.getWeatherForecast(query = normalizedQuery, days = days)
                }
                val radarDeferred = async {
                    try {
                        weatherApiService.getRainViewerMaps()
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Exception) {
                        null
                    }
                }

                val forecastResponse = forecastDeferred.await()
                val radarMaps = radarDeferred.await()

                val radarPreview = buildRadarPreview(
                    lat = forecastResponse.location.lat,
                    lon = forecastResponse.location.lon,
                    host = radarMaps?.host,
                    latestPath = radarMaps?.radar?.past?.lastOrNull()?.path
                )

                forecastResponse.toDomain(radarPreview).also { weather ->
                    cacheForecast(cacheKey, weather)
                }
            }
        }

    override suspend fun getCachedWeatherForecast(query: String, days: Int): WeatherOverview? {
        val normalizedQuery = ApiProtectionConfig.normalizeWeatherQuery(query)
        val cacheKey = ApiProtectionConfig.forecastCacheKey(normalizedQuery, days)
        return readCachedWeatherForecast(cacheKey)?.second
    }

    private suspend fun readCachedWeatherForecast(cacheKey: String): Pair<Long, WeatherOverview>? {
        return try {
            weatherForecastCacheDao.getForecast(cacheKey)?.let { cacheEntry ->
                cacheEntry.cachedAt to gson.fromJson(cacheEntry.weatherJson, WeatherOverview::class.java)
            }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            AppLogger.e(TAG, "Could not read cached weather forecast.", exception)
            null
        }
    }

    override suspend fun getWeatherForNotification(query: String): WeatherOverview =
        weatherApiService.getWeatherForecast(query = query, days = 1).toDomain()

    override fun getSelectedCityQuery(): Flow<String> =
        appPreferences.getString(KEY_SELECTED_CITY_QUERY, "")

    override suspend fun saveSelectedCityQuery(query: String) {
        if (query.isNotBlank()) {
            appPreferences.putString(KEY_SELECTED_CITY_QUERY, query)
        }
    }

    private suspend fun cacheForecast(cacheKey: String, weather: WeatherOverview) {
        try {
            weatherForecastCacheDao.saveForecast(
                WeatherForecastCacheEntity(
                    query = cacheKey,
                    weatherJson = gson.toJson(weather),
                    cachedAt = System.currentTimeMillis()
                )
            )
            weatherForecastCacheDao.retainMostRecent(ApiProtectionConfig.MAX_CACHED_FORECASTS)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            AppLogger.e(TAG, "Could not cache weather forecast.", exception)
        }
    }

    private fun buildRadarPreview(
        lat: Double,
        lon: Double,
        host: String?,
        latestPath: String?
    ): RadarPreviewInfo {
        val zoom = RADAR_PREVIEW_ZOOM
        val n = 1 shl zoom
        val xExact = ((lon + 180.0) / 360.0) * n
        val latRad = lat * PI / 180.0
        val yExact = (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n

        val xTile = xExact.toInt().coerceIn(0, n - 1)
        val yTile = yExact.toInt().coerceIn(0, n - 1)

        val pinOffsetXFrac = (xExact - xTile).toFloat().coerceIn(0.05f, 0.95f)
        val pinOffsetYFrac = (yExact - yTile).toFloat().coerceIn(0.05f, 0.95f)

        val osmUrl = "https://tile.openstreetmap.org/$zoom/$xTile/$yTile.png"
        val cartoDbUrl = "https://a.basemaps.cartocdn.com/rastertiles/voyager/$zoom/$xTile/$yTile.png"
        val radarUrl = if (!host.isNullOrBlank() && !latestPath.isNullOrBlank()) {
            "$host$latestPath/256/$zoom/$xTile/$yTile/2/1_1.png"
        } else {
            null
        }
        return RadarPreviewInfo(
            baseMapTileUrl = osmUrl,
            fallbackBaseMapTileUrl = cartoDbUrl,
            radarOverlayTileUrl = radarUrl,
            pinOffsetXFrac = pinOffsetXFrac,
            pinOffsetYFrac = pinOffsetYFrac
        )
    }

    private companion object {
        const val TAG = "WeatherRepository"
        const val KEY_SELECTED_CITY_QUERY = "selected_city_query"
        const val RADAR_PREVIEW_ZOOM = 7
    }
}
