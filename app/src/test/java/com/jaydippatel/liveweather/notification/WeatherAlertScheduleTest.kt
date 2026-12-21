package com.jaydippatel.liveweather.notification

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class WeatherAlertScheduleTest {

    @Test
    fun selectsNextSlotOnSameDay() {
        val now = localTime(2026, Calendar.DECEMBER, 2, 7, 30)

        assertEquals(
            localTime(2026, Calendar.DECEMBER, 2, 8, 0),
            WeatherAlertSchedule.nextRunAtMillis(now, UTC)
        )
    }

    @Test
    fun exactSlotTimeAdvancesToTheFollowingSlot() {
        val now = localTime(2026, Calendar.DECEMBER, 2, 14, 0)

        assertEquals(
            localTime(2026, Calendar.DECEMBER, 2, 20, 0),
            WeatherAlertSchedule.nextRunAtMillis(
                nowMillis = now,
                timeZone = UTC,
                configuredTimes = listOf("08:00", "14:00", "20:00")
            )
        )
    }

    @Test
    fun afterLastSlotSelectsFirstSlotOnNextDay() {
        val now = localTime(2026, Calendar.DECEMBER, 2, 20, 1)

        assertEquals(
            localTime(2026, Calendar.DECEMBER, 3, 8, 0),
            WeatherAlertSchedule.nextRunAtMillis(now, UTC)
        )
    }

    @Test
    fun acceptsValidDynamicTimesAndSortsThem() {
        val now = localTime(2026, Calendar.DECEMBER, 2, 10, 0)

        assertEquals(
            localTime(2026, Calendar.DECEMBER, 2, 17, 30),
            WeatherAlertSchedule.nextRunAtMillis(
                nowMillis = now,
                timeZone = UTC,
                configuredTimes = listOf("21:00", "17:30", "09:00")
            )
        )
    }

    @Test
    fun invalidDynamicTimesFallBackToDefaults() {
        val now = localTime(2026, Calendar.DECEMBER, 2, 10, 0)

        val fallbackResult = WeatherAlertSchedule.nextRunAtMillis(
            nowMillis = now,
            timeZone = UTC,
            configuredTimes = listOf("25:00")
        )
        val defaultScheduleResult = WeatherAlertSchedule.nextRunAtMillis(
            nowMillis = now,
            timeZone = UTC,
            configuredTimes = WeatherAlertSchedule.defaultTimes
        )

        assertEquals(defaultScheduleResult, fallbackResult)
    }

    private fun localTime(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int
    ): Long = Calendar.getInstance(UTC).apply {
        clear()
        set(year, month, day, hour, minute, 0)
    }.timeInMillis

    private companion object {
        val UTC: TimeZone = TimeZone.getTimeZone("UTC")
    }
}
