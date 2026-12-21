package com.jaydippatel.liveweather.alarmclockModule.domain.scheduler

import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm

interface AlarmScheduler {
    fun schedule(alarm: Alarm)
    fun snooze(alarm: Alarm)
    fun cancel(alarmId: Int)
}
