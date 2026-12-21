package com.jaydippatel.liveweather.domain.model

data class WeatherOverview(
    val cityName: String,
    val region: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val tempC: Int,
    val highC: Int,
    val lowC: Int,
    val feelsLikeC: Int,
    val conditionText: String,
    val conditionCode: Int,
    val isDay: Boolean,
    val conditionIconUrl: String,
    val alert: WeatherAlert?,
    val hourlyForecast: List<HourlyForecastItem>,
    val weatherDetails: WeatherDetails,
    val dailyForecast: List<DailyForecastItem>,
    val sunriseSunset: SunriseSunsetInfo?,
    val radarPreview: RadarPreviewInfo?,
    val airQuality: AirQualityInfo?,
    val timeZoneId: String = "",
    val lastUpdatedEpoch: Long = 0L,
    val alerts: List<WeatherAlert> = emptyList()
) {
    val cityRegionDisplay: String
        get() = listOf(cityName, region)
            .filter { it.isNotBlank() }
            .joinToString(", ")
}

data class WeatherAlert(
    val locationDisplay: String,
    val title: String,
    val startTime: String,
    val endTime: String,
    val headline: String = "",
    val description: String = "",
    val instruction: String = "",
    val severity: String = "",
    val startEpochMillis: Long? = null,
    val endEpochMillis: Long? = null,
    val timeZoneId: String = ""
) {
    val isSevere: Boolean
        get() = severity.equals("Severe", ignoreCase = true) ||
            severity.equals("Extreme", ignoreCase = true)
}

data class HourlyForecastItem(
    val timeEpoch: Long,
    val timeLabel: String,
    val iconUrl: String,
    val tempC: Int,
    val chanceOfRain: Int,
    val isNow: Boolean,
    val isDay: Boolean = true,
    val conditionText: String = "",
    val feelsLikeC: Int = tempC,
    val windKph: Double = 0.0,
    val windDirection: String = "",
    val humidityPct: Int = 0,
    val uvIndex: Double = 0.0,
    val cloudCoverPct: Int = 0,
    val rainAmountMm: Double = 0.0
)

data class WeatherDetails(
    val precipitationPct: Int,
    val uvIndex: Int,
    val dewPointC: Int,
    val humidityPct: Int,
    val cloudCoverPct: Int,
    val visibilityKm: Double
)

data class DailyForecastItem(
    val date: String,
    val dayLabel: String,
    val dateLabel: String,
    val iconUrl: String,
    val conditionText: String,
    val lowC: Int,
    val highC: Int,
    val isToday: Boolean,
    val dayForecast: HourlyForecastItem? = null,
    val nightForecast: HourlyForecastItem? = null,
    val astronomy: DailyAstronomy? = null
)

data class DailyAstronomy(
    val sunrise: String,
    val sunset: String,
    val moonrise: String,
    val moonset: String,
    val moonPhase: String,
    val dayLength: String
)

data class SunriseSunsetInfo(
    val sunrise: String,
    val sunset: String,
    val dayLength: String
)

data class RadarPreviewInfo(
    val baseMapTileUrl: String,
    val fallbackBaseMapTileUrl: String? = null,
    val radarOverlayTileUrl: String?,
    val pinOffsetXFrac: Float = 0.5f,
    val pinOffsetYFrac: Float = 0.5f
)

enum class AirQualityLevel {
    GOOD,
    MODERATE,
    SENSITIVE,
    UNHEALTHY,
    VERY_UNHEALTHY,
    HAZARDOUS
}

data class AirQualityInfo(
    val aqiScore: Int,
    val level: AirQualityLevel
)
