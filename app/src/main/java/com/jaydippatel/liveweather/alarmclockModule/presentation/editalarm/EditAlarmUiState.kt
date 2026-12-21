package com.jaydippatel.liveweather.alarmclockModule.presentation.editalarm

import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm

data class EditAlarmUiState(
    val alarmId: Int = Alarm.NEW_ALARM_ID,
    val title: String = "",
    val hour: Int = 6,
    val minute: Int = 30,
    val isAm: Boolean = true,
    val days: Set<Int> = Alarm.WEEKDAYS,
    val isEnabled: Boolean = true,
    val isVibrationEnabled: Boolean = true,
    val snoozeMinutes: Int = Alarm.DEFAULT_SNOOZE_MINUTES,
    val ringtoneUri: String = "",
    val ringtoneName: String = ""
)
