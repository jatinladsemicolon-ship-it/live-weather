package com.jaydippatel.liveweather.alarmclockModule.domain.usecase

import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.AlarmRepository
import com.jaydippatel.liveweather.alarmclockModule.domain.scheduler.AlarmScheduler
import javax.inject.Inject

class SaveAlarmUseCase @Inject constructor(
    private val repository: AlarmRepository,
    private val scheduler: AlarmScheduler
) {
    suspend operator fun invoke(alarm: Alarm) {
        val current = repository.getAlarms().toMutableList()
        val saved = if (alarm.id == Alarm.NEW_ALARM_ID) {
            val nextId = (current.maxOfOrNull { it.id } ?: 0) + 1
            val created = alarm.copy(id = nextId)
            current.add(created)
            created
        } else {
            val index = current.indexOfFirst { it.id == alarm.id }
            if (index >= 0) current[index] = alarm else current.add(alarm)
            alarm
        }
        repository.saveAlarms(current)
        if (saved.isEnabled && saved.days.isNotEmpty()) {
            scheduler.schedule(saved)
        } else {
            scheduler.cancel(saved.id)
        }
    }
}
