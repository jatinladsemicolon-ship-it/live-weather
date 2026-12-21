package com.jaydippatel.liveweather.calendarModule.presentation

import androidx.annotation.StringRes
import com.jaydippatel.liveweather.calendarModule.domain.model.CalendarDayKey

data class CalendarEventUi(
    val eventId: Long,
    val title: String,
    val allDay: Boolean,
    val timeLabel: String?,
    val color: Int
)

data class CalendarDayUi(
    val key: CalendarDayKey,
    val inMonth: Boolean,
    val isToday: Boolean,
    val events: List<CalendarEventUi>
)

data class CalendarWeekUi(
    val days: List<CalendarDayUi>
)

data class CalendarMonthPageUi(
    val year: Int,
    val month: Int,
    val weeks: List<CalendarWeekUi>
)

sealed interface CalendarStripItem {
    val stableId: String

    data class Month(
        val year: Int,
        val month: Int,
        val label: String,
        val selected: Boolean
    ) : CalendarStripItem {
        override val stableId: String = "m-$year-$month"
    }

    data class Year(val year: Int, val label: String) : CalendarStripItem {
        override val stableId: String = "y-$year"
    }
}

data class CalendarUiState(
    val title: String = "",
    val todayBadge: String = "",
    val pages: List<CalendarMonthPageUi> = emptyList(),
    val strip: List<CalendarStripItem> = emptyList(),
    val showPermissionDialog: Boolean = false,
    val visibleYear: Int = 0,
    val visibleMonth: Int = 0
)

sealed interface CalendarEffect {
    data class CreateEvent(val day: CalendarDayKey) : CalendarEffect
    data class ViewEvent(val eventId: Long) : CalendarEffect
    data class ShowMessage(@StringRes val messageRes: Int) : CalendarEffect
}
