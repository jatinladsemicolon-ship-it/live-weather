package com.jaydippatel.liveweather.alarmclockModule.domain.model

import java.util.Calendar

data class AlarmSettings(
    val use24HourFormat: Boolean = false,
    val increaseVolumeGradually: Boolean = true,
    val isVibrationEnabled: Boolean = true,
    val startWeekDay: Int = Calendar.SUNDAY
)
