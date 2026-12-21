package com.jaydippatel.liveweather.alarmclockModule.domain.usecase

import com.jaydippatel.liveweather.alarmclockModule.domain.model.AlarmSettings
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.AlarmSettingsRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveAlarmSettingsUseCase @Inject constructor(
    private val repository: AlarmSettingsRepository
) {
    operator fun invoke(): Flow<AlarmSettings> = repository.observe()
}
