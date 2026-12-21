package com.jaydippatel.liveweather.alarmclockModule.domain.usecase

import com.jaydippatel.liveweather.alarmclockModule.domain.model.AlarmSettings
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.AlarmSettingsRepository
import javax.inject.Inject

class SaveAlarmSettingsUseCase @Inject constructor(
    private val repository: AlarmSettingsRepository
) {
    suspend operator fun invoke(settings: AlarmSettings) = repository.save(settings)
}
