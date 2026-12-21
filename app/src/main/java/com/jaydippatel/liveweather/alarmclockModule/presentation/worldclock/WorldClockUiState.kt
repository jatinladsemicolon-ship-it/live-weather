package com.jaydippatel.liveweather.alarmclockModule.presentation.worldclock

data class WorldClockUiState(
    val nowMillis: Long = System.currentTimeMillis(),
    val localTimeHourMinute: String = "",
    val localSeconds: String = "",
    val localAmPm: String = "",
    val localTimezone: String = "",
    val localDate: String = "",
    val clocks: List<WorldClockItemUi> = emptyList()
) {
    val isEmpty: Boolean get() = clocks.isEmpty()
}

data class WorldClockItemUi(
    val id: String,
    val cityLine: String,
    val timezoneId: String,
    val timeText: String,
    val dateText: String,
    val offsetText: String
)
