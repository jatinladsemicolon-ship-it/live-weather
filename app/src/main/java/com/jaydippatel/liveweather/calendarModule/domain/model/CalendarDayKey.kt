package com.jaydippatel.liveweather.calendarModule.domain.model

import java.util.Calendar
import java.util.TimeZone

/** A calendar date in the device time zone. Month is 1–12. */
data class CalendarDayKey(
    val year: Int,
    val month: Int,
    val day: Int
) : Comparable<CalendarDayKey> {

    private val packed: Int
        get() = year * 10_000 + month * 100 + day

    override fun compareTo(other: CalendarDayKey): Int = packed.compareTo(other.packed)

    fun plusDays(amount: Int): CalendarDayKey {
        val calendar = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, amount)
        }
        return from(calendar)
    }

    fun plusMonths(amount: Int): CalendarDayKey {
        val calendar = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, amount)
        }
        return from(calendar)
    }

    /** Local midnight at the start of this date. */
    fun startMillis(): Long {
        return Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    companion object {
        fun today(): CalendarDayKey = from(Calendar.getInstance())

        fun fromMillis(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): CalendarDayKey {
            return from(Calendar.getInstance(timeZone).apply { timeInMillis = millis })
        }

        private fun from(calendar: Calendar): CalendarDayKey {
            return CalendarDayKey(
                year = calendar.get(Calendar.YEAR),
                month = calendar.get(Calendar.MONTH) + 1,
                day = calendar.get(Calendar.DAY_OF_MONTH)
            )
        }
    }
}
