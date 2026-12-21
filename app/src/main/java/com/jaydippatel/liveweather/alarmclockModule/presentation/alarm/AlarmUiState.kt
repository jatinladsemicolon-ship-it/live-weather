package com.jaydippatel.liveweather.alarmclockModule.presentation.alarm

import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm

data class AlarmUiState(
    val alarms: List<Alarm> = emptyList()
) {
    val isEmpty: Boolean get() = alarms.isEmpty()
}
