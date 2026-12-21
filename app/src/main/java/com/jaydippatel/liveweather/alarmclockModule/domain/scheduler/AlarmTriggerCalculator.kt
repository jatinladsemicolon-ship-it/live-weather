package com.jaydippatel.liveweather.alarmclockModule.domain.scheduler

import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import java.util.Calendar

object AlarmTriggerCalculator {

    fun hourOfDay(hour: Int, isAm: Boolean): Int {
        return if (isAm) hour % 12 else (hour % 12) + 12
    }

    fun nextTriggerMillis(alarm: Alarm, nowMillis: Long = System.currentTimeMillis()): Long? {
        if (!alarm.isEnabled || alarm.days.isEmpty()) return null
        val hourOfDay = hourOfDay(alarm.hour, alarm.isAm)
        val repeatDays = calendarDays(alarm.days)
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        var best: Calendar? = null
        for (dayOffset in 0..7) {
            val candidate = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.HOUR_OF_DAY, hourOfDay)
                set(Calendar.MINUTE, alarm.minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val matchesDay = repeatDays.contains(candidate.get(Calendar.DAY_OF_WEEK))
            if (candidate.after(now) && matchesDay) {
                val currentBest = best
                if (currentBest == null || candidate.before(currentBest)) {
                    best = candidate
                }
            }
        }
        return best?.timeInMillis
    }

    private fun calendarDays(days: Set<Int>): Set<Int> {
        return days.map { day ->
            when (day) {
                Alarm.MONDAY -> Calendar.MONDAY
                Alarm.TUESDAY -> Calendar.TUESDAY
                Alarm.WEDNESDAY -> Calendar.WEDNESDAY
                Alarm.THURSDAY -> Calendar.THURSDAY
                Alarm.FRIDAY -> Calendar.FRIDAY
                Alarm.SATURDAY -> Calendar.SATURDAY
                else -> Calendar.SUNDAY
            }
        }.toSet()
    }
}
