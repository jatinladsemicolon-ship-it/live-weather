package com.jaydippatel.liveweather.calendarModule.domain.repository

import com.jaydippatel.liveweather.calendarModule.domain.model.DeviceCalendarEvent

interface DeviceCalendarRepository {

    fun hasReadPermission(): Boolean

    /**
     * Events that overlap [startMillis, endExclusiveMillis).
     * Returns an empty list when calendar permission is missing.
     */
    suspend fun eventsBetween(
        startMillis: Long,
        endExclusiveMillis: Long
    ): Result<List<DeviceCalendarEvent>>
}
