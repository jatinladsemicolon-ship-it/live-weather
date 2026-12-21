package com.jaydippatel.liveweather.alarmclockModule.domain.usecase

import com.jaydippatel.liveweather.alarmclockModule.domain.repository.AlarmRepository
import com.jaydippatel.liveweather.alarmclockModule.domain.scheduler.AlarmScheduler
import javax.inject.Inject

class SeedDefaultAlarmsUseCase @Inject constructor(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler
) {
    suspend operator fun invoke() {
        repository.seedDefaultsIfEmpty()
        repository.getAlarms()
            .filter { it.isEnabled && it.days.isNotEmpty() }
            .forEach { scheduler.schedule(it) }
    }
}
