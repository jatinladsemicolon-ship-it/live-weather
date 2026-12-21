package com.jaydippatel.liveweather.alarmclockModule.presentation.ringing

data class AlarmRingingUiState(
    val title: String = "",
    val hour: Int = 8,
    val minute: Int = 0,
    val isAm: Boolean = true,
    val dateLabel: String = ""
)
