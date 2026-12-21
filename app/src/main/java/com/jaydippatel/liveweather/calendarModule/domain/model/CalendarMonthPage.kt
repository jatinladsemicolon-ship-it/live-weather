package com.jaydippatel.liveweather.calendarModule.domain.model

data class CalendarDayCell(
    val key: CalendarDayKey,
    val inMonth: Boolean,
    val events: List<DeviceCalendarEvent>
)

data class CalendarMonthPage(
    val year: Int,
    val month: Int,
    val weeks: List<List<CalendarDayCell>>
)

data class CalendarGridRange(
    val startMillis: Long,
    val endExclusiveMillis: Long,
    val start: CalendarDayKey,
    val endExclusive: CalendarDayKey
)

sealed interface CalendarStripEntry {
    data class Month(val year: Int, val month: Int) : CalendarStripEntry
    data class Year(val year: Int) : CalendarStripEntry
}
