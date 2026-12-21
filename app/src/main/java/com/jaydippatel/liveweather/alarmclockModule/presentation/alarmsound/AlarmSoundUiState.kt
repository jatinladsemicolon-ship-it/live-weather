package com.jaydippatel.liveweather.alarmclockModule.presentation.alarmsound

import com.jaydippatel.liveweather.alarmclockModule.domain.model.AlarmSound

data class AlarmSoundUiState(
    val sounds: List<AlarmSound> = emptyList(),
    val selectedUri: String = ""
)
