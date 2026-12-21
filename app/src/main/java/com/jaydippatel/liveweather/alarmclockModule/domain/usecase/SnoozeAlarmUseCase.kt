package com.jaydippatel.liveweather.alarmclockModule.domain.usecase

import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.domain.scheduler.AlarmScheduler
import javax.inject.Inject

class SnoozeAlarmUseCase @Inject constructor(
    private val scheduler: AlarmScheduler
) {
    operator fun invoke(alarm: Alarm) {
        scheduler.snooze(alarm)
    }
}
