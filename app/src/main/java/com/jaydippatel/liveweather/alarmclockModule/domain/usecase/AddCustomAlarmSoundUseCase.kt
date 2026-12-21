package com.jaydippatel.liveweather.alarmclockModule.domain.usecase

import com.jaydippatel.liveweather.alarmclockModule.domain.model.AlarmSound
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.AlarmRepository
import javax.inject.Inject

class AddCustomAlarmSoundUseCase @Inject constructor(
    private val repository: AlarmRepository
) {
    suspend operator fun invoke(sourceUri: String, displayName: String): AlarmSound {
        return repository.addCustomSound(sourceUri, displayName)
    }
}
