package com.jaydippatel.liveweather.alarmclockModule.domain.usecase

import com.jaydippatel.liveweather.alarmclockModule.domain.repository.AlarmRepository
import com.jaydippatel.liveweather.alarmclockModule.domain.scheduler.AlarmScheduler
import javax.inject.Inject

class ToggleAlarmUseCase @Inject constructor(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler
) {
    suspend operator fun invoke(alarmId: Int, enabled: Boolean) {
        val updated = repository.getAlarms().map { alarm ->
            if (alarm.id == alarmId) alarm.copy(isEnabled = enabled) else alarm
        }
        repository.saveAlarms(updated)
        val alarm = updated.firstOrNull { it.id == alarmId } ?: return
        if (alarm.isEnabled && alarm.days.isNotEmpty()) {
            scheduler.schedule(alarm)
        } else {
            scheduler.cancel(alarm.id)
        }
    }
}
