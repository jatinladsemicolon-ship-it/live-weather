package com.jaydippatel.liveweather.alarmclockModule.presentation.alarm

import android.content.Context
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm

object AlarmDaysFormatter {

    fun format(context: Context, days: Set<Int>): String {
        if (days.containsAll(Alarm.EVERY_DAY) && days.size == Alarm.EVERY_DAY.size) {
            return context.getString(R.string.alarm_repeat_every_day)
        }
        val labels = listOf(
            Alarm.MONDAY to R.string.alarm_day_mon,
            Alarm.TUESDAY to R.string.alarm_day_tue,
            Alarm.WEDNESDAY to R.string.alarm_day_wed,
            Alarm.THURSDAY to R.string.alarm_day_thu,
            Alarm.FRIDAY to R.string.alarm_day_fri,
            Alarm.SATURDAY to R.string.alarm_day_sat,
            Alarm.SUNDAY to R.string.alarm_day_sun
        )
        return labels
            .filter { it.first in days }
            .joinToString(", ") { context.getString(it.second) }
    }

    fun formatTime(hour: Int, minute: Int, isAm: Boolean): String {
        val amPm = if (isAm) "AM" else "PM"
        return String.format("%02d:%02d %s", hour, minute, amPm)
    }

    fun formatSnooze(context: Context, minutes: Int): String {
        return context.getString(R.string.alarm_snooze_minutes, minutes)
    }
}
