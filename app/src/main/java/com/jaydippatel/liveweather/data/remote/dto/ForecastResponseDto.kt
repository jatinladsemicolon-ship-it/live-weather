package com.jaydippatel.liveweather.data.remote.dto

import com.google.gson.annotations.SerializedName
import com.jaydippatel.liveweather.domain.model.AirQualityInfo
import com.jaydippatel.liveweather.domain.model.AirQualityLevel
import com.jaydippatel.liveweather.domain.model.DailyForecastItem
import com.jaydippatel.liveweather.domain.model.DailyAstronomy
import com.jaydippatel.liveweather.domain.model.HourlyForecastItem
import com.jaydippatel.liveweather.domain.model.RadarPreviewInfo
import com.jaydippatel.liveweather.domain.model.SunriseSunsetInfo
import com.jaydippatel.liveweather.domain.model.WeatherAlert
import com.jaydippatel.liveweather.domain.model.WeatherDetails
import com.jaydippatel.liveweather.domain.model.WeatherOverview
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

data class ForecastResponseDto(
    @SerializedName("location")
    val location: LocationDto = LocationDto(),
    @SerializedName("current")
    val current: CurrentWeatherDto = CurrentWeatherDto(),
    @SerializedName("forecast")
    val forecast: ForecastContainerDto = ForecastContainerDto(),
    @SerializedName("alerts")
    val alerts: AlertsContainerDto? = null
)

data class CurrentWeatherDto(
    @SerializedName("last_updated_epoch")
    val lastUpdatedEpoch: Long = 0L,
    @SerializedName("temp_c")
    val tempC: Double = 0.0,
    @SerializedName("is_day")
    val isDay: Int = 1,
    @SerializedName("condition")
    val condition: WeatherConditionDto = WeatherConditionDto(),
    @SerializedName("wind_kph")
    val windKph: Double = 0.0,
    @SerializedName("humidity")
    val humidity: Int = 0,
    @SerializedName("cloud")
    val cloud: Int = 0,
    @SerializedName("feelslike_c")
    val feelslikeC: Double = 0.0,
    @SerializedName("dewpoint_c")
    val dewpointC: Double = 0.0,
    @SerializedName("vis_km")
    val visKm: Double = 0.0,
    @SerializedName("uv")
    val uv: Double = 0.0,
    @SerializedName("air_quality")
    val airQuality: AirQualityDto? = null
)

data class AirQualityDto(
    @SerializedName("pm2_5")
    val pm25: Double = 0.0,
    @SerializedName("pm10")
    val pm10: Double = 0.0,
    @SerializedName("us-epa-index")
    val usEpaIndex: Int = 1
)

data class WeatherConditionDto(
    @SerializedName("text")
    val text: String = "",
    @SerializedName("icon")
    val icon: String = "",
    @SerializedName("code")
    val code: Int = 0
)

data class ForecastContainerDto(
    @SerializedName("forecastday")
    val forecastDays: List<ForecastDayDto> = emptyList()
)

data class ForecastDayDto(
    @SerializedName("date")
    val date: String = "",
    @SerializedName("date_epoch")
    val dateEpoch: Long = 0L,
    @SerializedName("day")
    val day: DaySummaryDto = DaySummaryDto(),
    @SerializedName("astro")
    val astro: AstroDto? = null,
    @SerializedName("hour")
    val hours: List<HourWeatherDto> = emptyList()
)

data class AstroDto(
    @SerializedName("sunrise")
    val sunrise: String = "",
    @SerializedName("sunset")
    val sunset: String = "",
    @SerializedName("moonrise")
    val moonrise: String = "",
    @SerializedName("moonset")
    val moonset: String = "",
    @SerializedName("moon_phase")
    val moonPhase: String = ""
)

data class DaySummaryDto(
    @SerializedName("maxtemp_c")
    val maxTempC: Double = 0.0,
    @SerializedName("mintemp_c")
    val minTempC: Double = 0.0,
    @SerializedName("daily_chance_of_rain")
    val dailyChanceOfRain: Int = 0,
    @SerializedName("condition")
    val condition: WeatherConditionDto = WeatherConditionDto()
)

data class HourWeatherDto(
    @SerializedName("time_epoch")
    val timeEpoch: Long = 0L,
    @SerializedName("time")
    val time: String = "",
    @SerializedName("temp_c")
    val tempC: Double = 0.0,
    @SerializedName("is_day")
    val isDay: Int = 1,
    @SerializedName("condition")
    val condition: WeatherConditionDto = WeatherConditionDto(),
    @SerializedName("chance_of_rain")
    val chanceOfRain: Int = 0,
    @SerializedName("feelslike_c")
    val feelsLikeC: Double = 0.0,
    @SerializedName("wind_kph")
    val windKph: Double = 0.0,
    @SerializedName("wind_dir")
    val windDirection: String = "",
    @SerializedName("humidity")
    val humidity: Int = 0,
    @SerializedName("uv")
    val uv: Double = 0.0,
    @SerializedName("cloud")
    val cloud: Int = 0,
    @SerializedName("precip_mm")
    val precipitationMm: Double = 0.0
)

data class AlertsContainerDto(
    @SerializedName("alert")
    val alertList: List<AlertItemDto> = emptyList()
)

data class AlertItemDto(
    @SerializedName("headline")
    val headline: String = "",
    @SerializedName("severity")
    val severity: String = "",
    @SerializedName("event")
    val event: String = "",
    @SerializedName("effective")
    val effective: String = "",
    @SerializedName("expires")
    val expires: String = "",
    @SerializedName("desc")
    val desc: String = "",
    @SerializedName("instruction")
    val instruction: String = ""
)

fun ForecastResponseDto.toDomain(radarPreview: RadarPreviewInfo? = null): WeatherOverview {
    val today = forecast.forecastDays.firstOrNull()
    val tz = TimeZone.getTimeZone(location.tzId.ifBlank { TimeZone.getDefault().id })
    val nowEpoch = location.localtimeEpoch

    val allHours = forecast.forecastDays.flatMap { it.hours }
    val currentHourStartEpoch = nowEpoch - (nowEpoch % 3600L)
    val upcomingHours = allHours
        .filter { it.timeEpoch >= currentHourStartEpoch }
        .mapIndexed { index, hour ->
            val isNow = index == 0
            HourlyForecastItem(
                timeEpoch = hour.timeEpoch,
                timeLabel = if (isNow) "Now" else formatHourLabel(hour.timeEpoch, tz),
                iconUrl = normalizeIconUrl(hour.condition.icon),
                tempC = hour.tempC.roundToInt(),
                chanceOfRain = hour.chanceOfRain,
                isNow = isNow,
                isDay = hour.isDay == 1,
                conditionText = hour.condition.text,
                feelsLikeC = hour.feelsLikeC.roundToInt(),
                windKph = hour.windKph,
                windDirection = hour.windDirection,
                humidityPct = hour.humidity,
                uvIndex = hour.uv,
                cloudCoverPct = hour.cloud,
                rainAmountMm = hour.precipitationMm
            )
        }

    val dailyItems = forecast.forecastDays.mapIndexed { index, forecastDay ->
        val isToday = index == 0
        val dayHours = forecastDay.hours.map { it.toDomain(tz) }
        val dayForecast = selectRepresentativeHour(dayHours, tz, isDay = true)
        val nightForecast = selectRepresentativeHour(dayHours, tz, isDay = false)
        val astronomy = forecastDay.astro?.let { astro ->
            DailyAstronomy(
                sunrise = astro.sunrise,
                sunset = astro.sunset,
                moonrise = astro.moonrise,
                moonset = astro.moonset,
                moonPhase = astro.moonPhase,
                dayLength = calculateDayLength(astro.sunrise, astro.sunset)
            )
        }
        DailyForecastItem(
            date = forecastDay.date,
            dayLabel = if (isToday) "Today" else formatDayName(forecastDay.dateEpoch, tz),
            dateLabel = formatShortDate(forecastDay.dateEpoch, tz),
            iconUrl = normalizeIconUrl(forecastDay.day.condition.icon),
            conditionText = forecastDay.day.condition.text,
            lowC = forecastDay.day.minTempC.roundToInt(),
            highC = forecastDay.day.maxTempC.roundToInt(),
            isToday = isToday,
            dayForecast = dayForecast,
            nightForecast = nightForecast,
            astronomy = astronomy
        )
    }

    val locationDisplay = listOf(location.name, location.country)
        .filter { it.isNotBlank() }
        .joinToString(", ")

    val weatherAlerts = alerts?.alertList.orEmpty().mapNotNull { item ->
        item.toDomainOrNull(locationDisplay = locationDisplay, timeZone = tz)
    }

    val sunriseSunset = today?.astro?.takeIf {
        it.sunrise.isNotBlank() && it.sunset.isNotBlank()
    }?.let { astro ->
        SunriseSunsetInfo(
            sunrise = trimLeadingZero(astro.sunrise),
            sunset = trimLeadingZero(astro.sunset),
            dayLength = calculateDayLength(astro.sunrise, astro.sunset)
        )
    }

    val airQuality = current.airQuality?.let { aq ->
        val aqiScore = calculateUsEpaAqiFromPm25(aq.pm25)
        AirQualityInfo(
            aqiScore = aqiScore,
            level = mapAqiLevel(aqiScore, aq.usEpaIndex)
        )
    }

    return WeatherOverview(
        cityName = location.name,
        region = location.region,
        country = location.country,
        latitude = location.lat,
        longitude = location.lon,
        tempC = current.tempC.roundToInt(),
        highC = (today?.day?.maxTempC ?: current.tempC).roundToInt(),
        lowC = (today?.day?.minTempC ?: current.tempC).roundToInt(),
        feelsLikeC = current.feelslikeC.roundToInt(),
        conditionText = current.condition.text,
        conditionCode = current.condition.code,
        isDay = current.isDay == 1,
        conditionIconUrl = normalizeIconUrl(current.condition.icon),
        alert = weatherAlerts.firstOrNull(),
        alerts = weatherAlerts,
        hourlyForecast = upcomingHours,
        weatherDetails = WeatherDetails(
            precipitationPct = today?.day?.dailyChanceOfRain ?: 0,
            uvIndex = current.uv.roundToInt(),
            dewPointC = current.dewpointC.roundToInt(),
            humidityPct = current.humidity,
            cloudCoverPct = current.cloud,
            visibilityKm = current.visKm
        ),
        dailyForecast = dailyItems,
        sunriseSunset = sunriseSunset,
        radarPreview = radarPreview,
        airQuality = airQuality,
        timeZoneId = location.tzId.ifBlank { TimeZone.getDefault().id },
        lastUpdatedEpoch = current.lastUpdatedEpoch
    )
}

private fun normalizeIconUrl(rawUrl: String): String =
    if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl

private fun HourWeatherDto.toDomain(timeZone: TimeZone): HourlyForecastItem =
    HourlyForecastItem(
        timeEpoch = timeEpoch,
        timeLabel = formatHourLabel(timeEpoch, timeZone),
        iconUrl = normalizeIconUrl(condition.icon),
        tempC = tempC.roundToInt(),
        chanceOfRain = chanceOfRain,
        isNow = false,
        isDay = isDay == 1,
        conditionText = condition.text,
        feelsLikeC = feelsLikeC.roundToInt(),
        windKph = windKph,
        windDirection = windDirection,
        humidityPct = humidity,
        uvIndex = uv,
        cloudCoverPct = cloud,
        rainAmountMm = precipitationMm
    )

private fun selectRepresentativeHour(
    hours: List<HourlyForecastItem>,
    timeZone: TimeZone,
    isDay: Boolean
): HourlyForecastItem? {
    val matchingHours = hours.filter { it.isDay == isDay }
    val candidates = matchingHours.ifEmpty { hours }
    val targetHour = if (isDay) 12 else 0
    return candidates.minByOrNull { hour ->
        val calendar = java.util.Calendar.getInstance(timeZone).apply {
            timeInMillis = hour.timeEpoch * 1000L
        }
        val localHour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
        val distance = kotlin.math.abs(localHour - targetHour)
        if (!isDay) minOf(distance, 24 - distance) else distance
    }
}

private fun formatHourLabel(epochSeconds: Long, timeZone: TimeZone): String {
    val formatter = SimpleDateFormat("h a", Locale.ENGLISH).apply {
        this.timeZone = timeZone
    }
    return formatter.format(Date(epochSeconds * 1000L))
}

private fun formatDayName(epochSeconds: Long, timeZone: TimeZone): String {
    val formatter = SimpleDateFormat("EEE", Locale.ENGLISH).apply {
        this.timeZone = timeZone
    }
    return formatter.format(Date(epochSeconds * 1000L))
}

private fun formatShortDate(epochSeconds: Long, timeZone: TimeZone): String {
    val formatter = SimpleDateFormat("MMM d", Locale.ENGLISH).apply {
        this.timeZone = timeZone
    }
    return formatter.format(Date(epochSeconds * 1000L))
}

private fun trimLeadingZero(timeStr: String): String =
    timeStr.trimStart('0')

private fun calculateDayLength(sunrise: String, sunset: String): String {
    return runCatching {
        val parser = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
        val riseDate = parser.parse(sunrise.trim()) ?: return@runCatching "--"
        val setDate = parser.parse(sunset.trim()) ?: return@runCatching "--"
        val diffMillis = (setDate.time - riseDate.time).coerceAtLeast(0L)
        val totalMinutes = diffMillis / 60_000L
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        String.format(Locale.ENGLISH, "%d hrs %02d mins", hours, minutes)
    }.getOrDefault("--")
}

private fun calculateUsEpaAqiFromPm25(pm25: Double): Int {
    val c = (pm25 * 10).toInt() / 10.0
    return when {
        c <= 12.0 -> linearAqi(c, 0.0, 12.0, 0, 50)
        c <= 35.4 -> linearAqi(c, 12.1, 35.4, 51, 100)
        c <= 55.4 -> linearAqi(c, 35.5, 55.4, 101, 150)
        c <= 150.4 -> linearAqi(c, 55.5, 150.4, 151, 200)
        c <= 250.4 -> linearAqi(c, 150.5, 250.4, 201, 300)
        c <= 500.4 -> linearAqi(c, 250.5, 500.4, 301, 500)
        else -> 500
    }
}

private fun linearAqi(c: Double, cLow: Double, cHigh: Double, iLow: Int, iHigh: Int): Int {
    return (((iHigh - iLow) / (cHigh - cLow)) * (c - cLow) + iLow).roundToInt()
}

private fun mapAqiLevel(aqiScore: Int, usEpaIndex: Int): AirQualityLevel {
    return when {
        aqiScore <= 50 || usEpaIndex == 1 -> AirQualityLevel.GOOD
        aqiScore <= 100 || usEpaIndex == 2 -> AirQualityLevel.MODERATE
        aqiScore <= 150 || usEpaIndex == 3 -> AirQualityLevel.SENSITIVE
        aqiScore <= 200 || usEpaIndex == 4 -> AirQualityLevel.UNHEALTHY
        aqiScore <= 300 || usEpaIndex == 5 -> AirQualityLevel.VERY_UNHEALTHY
        else -> AirQualityLevel.HAZARDOUS
    }
}
