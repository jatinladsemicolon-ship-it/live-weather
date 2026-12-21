package com.jaydippatel.liveweather.alarmclockModule.presentation.snooze

data class SnoozeTimeUiState(
    val options: List<SnoozeOption> = emptyList(),
    val selectedMinutes: Int = 0,
    val isCustomSelected: Boolean = false
)
