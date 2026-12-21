package com.jaydippatel.liveweather.notification

import java.util.Calendar
import java.util.TimeZone

internal const val WEATHER_NOTIFICATION_WORK_TAG = "tag_weather_notification_checks"
internal const val WEATHER_NOTIFICATION_TIMES_INPUT = "weather_notification_times"

internal object WeatherAlertSchedule {
    val defaultTimes = listOf("08:00", "14:00", "20:00")

    fun nextRunAtMillis(
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault(),
        configuredTimes: List<String> = defaultTimes
    ): Long {
        val times = parseTimes(configuredTimes) ?: parseTimes(defaultTimes)!!

        return times
            .map { (hour, minute) ->
                Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, hour)
                    set(Calendar.MINUTE, minute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= nowMillis) {
                        add(Calendar.DAY_OF_YEAR, 1)
                    }
                }.timeInMillis
            }
            .minOrNull() ?: error("Default weather alert schedule must not be empty.")
    }

    private fun parseTimes(times: List<String>): List<Pair<Int, Int>>? {
        if (times.isEmpty()) return null

        val parsed = times.map { value ->
            val match = TIME_PATTERN.matchEntire(value) ?: return null
            val hour = match.groupValues[1].toInt()
            val minute = match.groupValues[2].toInt()
            hour to minute
        }

        if (parsed.distinct().size != parsed.size) return null
        return parsed.sortedWith(compareBy({ it.first }, { it.second }))
    }

    private val TIME_PATTERN = Regex("([01]\\d|2[0-3]):([0-5]\\d)")
}
