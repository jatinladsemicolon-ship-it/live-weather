package com.jaydippatel.liveweather.presentation.settings

import android.content.Context
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt
import com.jaydippatel.liveweather.R

internal object WeatherDisplayFormatter {

    fun formatTemperature(context: Context, celsius: Int, settings: WeatherDisplaySettings): String {
        val value = when (settings.temperature) {
            TemperatureUnit.CELSIUS -> celsius
            TemperatureUnit.FAHRENHEIT -> (celsius * 9.0 / 5.0 + 32.0).roundToInt()
        }
        return context.getString(R.string.temp_degree_format, value)
    }

    fun formatHighLowFeelsLike(
        context: Context,
        highC: Int,
        lowC: Int,
        feelsLikeC: Int,
        settings: WeatherDisplaySettings
    ): String = context.getString(
        R.string.high_low_feels_like_format,
        settings.displayTemperature(highC),
        settings.displayTemperature(lowC),
        settings.displayTemperature(feelsLikeC)
    )

    fun formatVisibility(context: Context, kilometers: Double, settings: WeatherDisplaySettings): String {
        val value = when (settings.visibility) {
            VisibilityUnit.KILOMETERS -> kilometers
            VisibilityUnit.MILES -> kilometers * KILOMETERS_TO_MILES
        }
        val formatRes = if (settings.visibility == VisibilityUnit.KILOMETERS) {
            R.string.visibility_km_format
        } else {
            R.string.visibility_miles_format
        }
        return context.getString(formatRes, value)
    }

    fun formatHour(epochSeconds: Long, isNow: Boolean, timeZoneId: String, settings: WeatherDisplaySettings): String {
        if (isNow) return "Now"
        val pattern = if (settings.time == TimeFormat.HOUR_24) "HH:mm" else "h a"
        return SimpleDateFormat(pattern, Locale.getDefault())
            .apply { timeZone = TimeZone.getTimeZone(timeZoneId) }
            .format(Date(epochSeconds * MILLIS_PER_SECOND))
    }

    fun formatHourlyTime(epochSeconds: Long, timeZoneId: String, settings: WeatherDisplaySettings): String {
        val pattern = if (settings.time == TimeFormat.HOUR_24) "HH:mm" else "hh:mm a"
        return formatEpoch(epochSeconds, pattern, timeZoneId)
    }

    fun formatHourlyDate(epochSeconds: Long, timeZoneId: String, settings: WeatherDisplaySettings): String {
        val date = Date(epochSeconds * MILLIS_PER_SECOND)
        val timeZone = TimeZone.getTimeZone(timeZoneId)
        val weekday = SimpleDateFormat("EEEE", Locale.getDefault())
            .apply { this.timeZone = timeZone }
            .format(date)
        val formattedDate = SimpleDateFormat("d MMMM", Locale.getDefault())
            .apply { this.timeZone = timeZone }
            .format(date)
        return "$weekday, $formattedDate"
    }

    fun formatLastUpdated(epochSeconds: Long, timeZoneId: String, settings: WeatherDisplaySettings): String {
        val pattern = if (settings.time == TimeFormat.HOUR_24) "HH:mm z" else "h:mm a z"
        return formatEpoch(epochSeconds, pattern, timeZoneId)
    }

    fun formatWindSpeed(
        context: Context,
        windKph: Double,
        direction: String,
        settings: WeatherDisplaySettings
    ): String {
        val (speed, unit, decimals) = when (settings.windSpeed) {
            WindSpeedUnit.KILOMETERS_PER_HOUR -> Triple(windKph, "km/h", 0)
            WindSpeedUnit.MILES_PER_HOUR -> Triple(windKph * KILOMETERS_TO_MILES, "mph", 0)
            WindSpeedUnit.METERS_PER_SECOND -> Triple(windKph / 3.6, "m/s", 1)
        }
        val formattedSpeed = String.format(Locale.getDefault(), "%.${decimals}f", speed)
        val formattedDirection = direction.takeIf { it.isNotBlank() }
            ?.let { "$it " }
            .orEmpty()
        return context.getString(
            R.string.hourly_wind_format,
            formattedDirection + formattedSpeed,
            unit
        )
    }

    fun formatRainAmount(context: Context, millimeters: Double, settings: WeatherDisplaySettings): String {
        val amount = if (settings.rainfall == RainfallUnit.MILLIMETERS) {
            millimeters
        } else {
            millimeters * MILLIMETERS_TO_INCHES
        }
        val unit = if (settings.rainfall == RainfallUnit.MILLIMETERS) "mm" else "in"
        return context.getString(R.string.hourly_rain_amount_format, amount, unit)
    }

    fun formatUvLevel(context: Context, uvIndex: Double): String {
        val levelRes = when {
            uvIndex < 3 -> R.string.uv_level_low
            uvIndex < 6 -> R.string.uv_level_moderate
            uvIndex < 8 -> R.string.uv_level_high
            uvIndex < 11 -> R.string.uv_level_very_high
            else -> R.string.uv_level_extreme
        }
        return context.getString(R.string.hourly_uv_format, uvIndex.roundToInt(), context.getString(levelRes))
    }

    fun formatEpochDateTime(epochMillis: Long, timeZoneId: String, settings: WeatherDisplaySettings): String {
        val timePattern = if (settings.time == TimeFormat.HOUR_24) "HH:mm" else "h:mm a"
        return SimpleDateFormat("${settings.date.pattern} $timePattern", Locale.getDefault())
            .apply { timeZone = TimeZone.getTimeZone(timeZoneId) }
            .format(Date(epochMillis))
    }

    fun formatDate(date: String, settings: WeatherDisplaySettings): String {
        val parsed = parseDate(date) ?: return date
        return SimpleDateFormat(settings.date.pattern, Locale.getDefault()).format(parsed)
    }

    fun formatMonthDay(date: String): String {
        val parsed = parseDate(date) ?: return date
        return SimpleDateFormat("MMM d", Locale.getDefault()).format(parsed)
    }

    fun formatWeekdayDate(date: String): String {
        val parsed = parseDate(date) ?: return date
        val weekday = SimpleDateFormat("EEEE", Locale.getDefault()).format(parsed)
        val formattedDate = SimpleDateFormat("d MMMM", Locale.getDefault()).format(parsed)
        return "$weekday, $formattedDate"
    }

    fun formatDate(date: String): String {
        val parsed = parseDate(date) ?: return date
        val formattedDate = SimpleDateFormat("d MMMM", Locale.getDefault()).format(parsed)
        return "$formattedDate"
    }

    fun formatDateWeekday(date: String): String {
        val parsed = parseDate(date) ?: return date
        return SimpleDateFormat("EEE", Locale.getDefault()).format(parsed)
    }

    private fun parseDate(date: String): Date? {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).apply {
            isLenient = false
        }
        val position = ParsePosition(0)
        val parsed = parser.parse(date, position)
        return parsed?.takeIf { position.index == date.length }
    }

    fun formatClock(time: String, settings: WeatherDisplaySettings): String {
        val inputPatterns = listOf("h:mm a", "hh:mm a", "H:mm", "HH:mm")
        val parsed = inputPatterns.firstNotNullOfOrNull { pattern ->
            runCatching {
                SimpleDateFormat(pattern, Locale.ENGLISH).apply {
                    isLenient = false
                }.parse(time.trim())
            }.getOrNull()
        } ?: return time
        val outputPattern = if (settings.time == TimeFormat.HOUR_24) "HH:mm" else "h:mm a"
        return SimpleDateFormat(outputPattern, Locale.getDefault()).format(parsed)
    }

    private fun formatEpoch(epochSeconds: Long, pattern: String, timeZoneId: String): String =
        SimpleDateFormat(pattern, Locale.getDefault())
            .apply { timeZone = TimeZone.getTimeZone(timeZoneId) }
            .format(Date(epochSeconds * MILLIS_PER_SECOND))

    private fun WeatherDisplaySettings.displayTemperature(celsius: Int): Int =
        when (temperature) {
            TemperatureUnit.CELSIUS -> celsius
            TemperatureUnit.FAHRENHEIT -> (celsius * 9.0 / 5.0 + 32.0).roundToInt()
        }

    private const val KILOMETERS_TO_MILES = 0.621371
    private const val MILLIMETERS_TO_INCHES = 0.0393701
    private const val MILLIS_PER_SECOND = 1000L
}
