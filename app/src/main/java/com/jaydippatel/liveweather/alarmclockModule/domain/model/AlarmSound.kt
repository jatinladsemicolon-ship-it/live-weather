package com.jaydippatel.liveweather.alarmclockModule.domain.model

data class AlarmSound(
    val name: String,
    val uri: String,
    val isSilent: Boolean = uri == Alarm.SILENT_URI
)
