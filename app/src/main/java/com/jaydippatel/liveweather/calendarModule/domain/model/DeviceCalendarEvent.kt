package com.jaydippatel.liveweather.calendarModule.domain.model

/** One occurrence of a device-calendar event on a single grid day. */
data class DeviceCalendarEvent(
    val eventId: Long,
    val title: String,
    val day: CalendarDayKey,
    val allDay: Boolean,
    /** Minutes from local midnight on the event's start day. Null for all-day events. */
    val startMinuteOfDay: Int?,
    val color: Int
)
