package com.jaydippatel.liveweather.calendarModule.domain.model

import java.util.Calendar
import java.util.TimeZone

/**
 * Expands one calendar instance onto the dates it occupies inside a visible grid.
 * All-day events use UTC date fields so the labeled day matches the calendar provider.
 * Timed events use the device time zone. The end instant is exclusive.
 */
object CalendarDaySpan {

    private const val MAX_VISIBLE_DAYS = 45

    fun coveredDays(
        beginMillis: Long,
        endMillis: Long,
        allDay: Boolean,
        rangeStart: CalendarDayKey,
        rangeEndExclusive: CalendarDayKey
    ): List<CalendarDayKey> {
        val eventStart = if (allDay) utcKey(beginMillis) else CalendarDayKey.fromMillis(beginMillis)
        val eventEndExclusive = if (allDay) {
            val exclusive = utcKey(endMillis)
            if (exclusive <= eventStart) eventStart.plusDays(1) else exclusive
        } else {
            CalendarDayKey.fromMillis((endMillis - 1).coerceAtLeast(beginMillis)).plusDays(1)
        }

        var cursor = if (eventStart > rangeStart) eventStart else rangeStart
        val limit = if (eventEndExclusive < rangeEndExclusive) eventEndExclusive else rangeEndExclusive
        val days = mutableListOf<CalendarDayKey>()
        while (cursor < limit && days.size < MAX_VISIBLE_DAYS) {
            days.add(cursor)
            cursor = cursor.plusDays(1)
        }
        return days
    }

    private fun utcKey(millis: Long): CalendarDayKey {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = millis
        }
        return CalendarDayKey(
            year = calendar.get(Calendar.YEAR),
            month = calendar.get(Calendar.MONTH) + 1,
            day = calendar.get(Calendar.DAY_OF_MONTH)
        )
    }
}
