package com.jaydippatel.liveweather.data.remote.dto

import com.google.gson.annotations.SerializedName
import com.jaydippatel.liveweather.domain.model.WeatherAlert
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class AlertsResponseDto(
    @SerializedName("location")
    val location: LocationDto = LocationDto(),
    @SerializedName("alerts")
    val alerts: AlertsContainerDto? = null
)

fun AlertsResponseDto.toDomain(): List<WeatherAlert> {
    val locationDisplay = listOf(location.name, location.country)
        .filter { it.isNotBlank() }
        .joinToString(", ")

    return alerts?.alertList.orEmpty().mapNotNull { item ->
        item.toDomainOrNull(
            locationDisplay = locationDisplay,
            timeZone = TimeZone.getTimeZone(location.tzId.ifBlank { TimeZone.getDefault().id })
        )
    }
}

fun AlertItemDto.toDomainOrNull(
    locationDisplay: String,
    timeZone: TimeZone = TimeZone.getDefault()
): WeatherAlert? {
    val title = event.ifBlank { headline }
    if (title.isBlank()) return null
    val startDate = parseAlertDateTime(effective, timeZone)
    val endDate = parseAlertDateTime(expires, timeZone)

    return WeatherAlert(
        locationDisplay = locationDisplay,
        title = title,
        startTime = startDate?.let { formatAlertDateTime(it, timeZone) }.orEmpty(),
        endTime = endDate?.let { formatAlertDateTime(it, timeZone) }.orEmpty(),
        headline = headline.trim(),
        description = desc.trim(),
        instruction = instruction.trim(),
        severity = severity.trim(),
        startEpochMillis = startDate?.time,
        endEpochMillis = endDate?.time,
        timeZoneId = timeZone.id
    )
}

private fun parseAlertDateTime(value: String, timeZone: TimeZone): Date? {
    val normalized = value.trim()
    if (normalized.isEmpty()) return null
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
        "yyyy-MM-dd'T'HH:mm:ssXXX",
        "yyyy-MM-dd'T'HH:mm:ss.SSSX",
        "yyyy-MM-dd'T'HH:mm:ssX",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd HH:mm"
    )
    for (pattern in patterns) {
        val parser = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
            isLenient = false
            this.timeZone = timeZone
        }
        val position = ParsePosition(0)
        val parsed = parser.parse(normalized, position)
        if (parsed != null && position.index == normalized.length) {
            return parsed
        }
    }
    return null
}

private fun formatAlertDateTime(date: Date, timeZone: TimeZone): String =
    SimpleDateFormat("d/MM EEE HH:mm", Locale.ENGLISH)
        .apply { this.timeZone = timeZone }
        .format(date)
