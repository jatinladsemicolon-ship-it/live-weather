package com.jaydippatel.liveweather.alarmclockModule.voice.domain

data class AlarmDraft(
    val hour: Int? = null,
    val minute: Int? = null,
    val amPm: AmPm? = null,
    val repeatDays: Set<Int> = emptySet(),
    val isTomorrow: Boolean = false,
    val label: String? = null,
    val confidence: Float = 0f
)
