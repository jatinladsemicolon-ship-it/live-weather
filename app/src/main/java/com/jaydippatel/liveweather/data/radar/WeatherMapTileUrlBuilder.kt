package com.jaydippatel.liveweather.data.radar

import com.jaydippatel.liveweather.domain.model.RadarWeatherLayer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Builds WeatherAPI forecast tile URLs independently from the map SDK.
 * The provider documents hourly UTC tiles for the next three days; it does not
 * provide observed radar frames through this endpoint.
 */
internal object WeatherMapTileUrlBuilder {

    fun frameTimeMillis(hourOffset: Int, nowMillis: Long = System.currentTimeMillis()): Long {
        val currentUtcHour = Math.floorDiv(nowMillis, MILLIS_PER_HOUR) * MILLIS_PER_HOUR
        return currentUtcHour + hourOffset.coerceIn(0, MAX_FORECAST_HOURS) * MILLIS_PER_HOUR
    }

    fun build(layer: RadarWeatherLayer, frameTimeMillis: Long): String {
        val dateHour = SimpleDateFormat(DATE_HOUR_PATTERN, Locale.US)
            .apply { timeZone = TimeZone.getTimeZone("UTC") }
            .format(Date(frameTimeMillis))

        return "$BASE_URL/${providerPath(layer)}/tiles/$dateHour/{z}/{x}/{y}.png"
    }

    private fun providerPath(layer: RadarWeatherLayer): String = when (layer) {
        RadarWeatherLayer.PRECIPITATION -> "precip"
        RadarWeatherLayer.TEMPERATURE -> "tmp2m"
        RadarWeatherLayer.WIND -> "wind"
        RadarWeatherLayer.PRESSURE -> "pressure"
    }

    private const val BASE_URL = "https://weathermaps.weatherapi.com"
    private const val DATE_HOUR_PATTERN = "yyyyMMddHH"
    private const val MILLIS_PER_HOUR = 60 * 60 * 1000L
    private const val MAX_FORECAST_HOURS = 72
}
