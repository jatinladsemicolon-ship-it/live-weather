package com.jaydippatel.liveweather.alarmclockModule.voice.presentation

import android.content.Context
import android.content.Intent
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.presentation.editalarm.EditAlarmActivity
import com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel.EditAlarmViewModel
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.AlarmDraft
import com.jaydippatel.liveweather.alarmclockModule.voice.domain.AmPm
import java.util.Calendar
import javax.inject.Inject

class AlarmDraftMapper @Inject constructor() {

    fun toEditIntent(
        context: Context,
        draft: AlarmDraft,
        nowMillis: Long = System.currentTimeMillis()
    ): Intent {
        val intent = Intent(context, EditAlarmActivity::class.java)
            .putExtra(EditAlarmViewModel.EXTRA_ALARM_ID, Alarm.NEW_ALARM_ID)
        val prefill = toPrefill(draft, nowMillis) ?: return intent
        return intent
            .putExtra(EditAlarmViewModel.EXTRA_VOICE_PREFILL, true)
            .putExtra(EditAlarmViewModel.EXTRA_VOICE_HOUR, prefill.hour)
            .putExtra(EditAlarmViewModel.EXTRA_VOICE_MINUTE, prefill.minute)
            .putExtra(EditAlarmViewModel.EXTRA_VOICE_IS_AM, prefill.isAm)
            .putExtra(EditAlarmViewModel.EXTRA_VOICE_DAYS, prefill.days.toIntArray())
            .putExtra(EditAlarmViewModel.EXTRA_VOICE_TITLE, prefill.title)
    }

    fun toPrefill(
        draft: AlarmDraft,
        nowMillis: Long = System.currentTimeMillis()
    ): VoicePrefill? {
        val hour = draft.hour
        if (hour == null || draft.confidence < CONFIDENCE_THRESHOLD) return null
        val (hour12, isAm) = toTwelveHour(hour, draft.amPm)
        val minute = (draft.minute ?: 0).coerceIn(0, 59)
        return VoicePrefill(
            hour = hour12,
            minute = minute,
            isAm = isAm,
            days = mapDays(draft, hour12, isAm, minute, nowMillis),
            title = draft.label.orEmpty()
        )
    }

    data class VoicePrefill(
        val hour: Int,
        val minute: Int,
        val isAm: Boolean,
        val days: Set<Int>,
        val title: String
    )

    private fun mapDays(
        draft: AlarmDraft,
        hour12: Int,
        isAm: Boolean,
        minute: Int,
        nowMillis: Long
    ): Set<Int> {
        if (draft.repeatDays.size >= 7) return Alarm.EVERY_DAY
        if (draft.repeatDays.isNotEmpty()) return draft.repeatDays
        val calendar = Calendar.getInstance().apply { timeInMillis = nowMillis }
        if (draft.isTomorrow) {
            calendar.add(Calendar.DAY_OF_MONTH, 1)
            return setOf(calendarDayToAlarm(calendar.get(Calendar.DAY_OF_WEEK)))
        }
        return setOf(nextOccurrenceAlarmDay(hour12, isAm, minute, nowMillis))
    }

    private fun nextOccurrenceAlarmDay(
        hour12: Int,
        isAm: Boolean,
        minute: Int,
        nowMillis: Long
    ): Int {
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, toTwentyFourHour(hour12, isAm))
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!target.after(now)) {
            target.add(Calendar.DAY_OF_MONTH, 1)
        }
        return calendarDayToAlarm(target.get(Calendar.DAY_OF_WEEK))
    }

    private fun toTwelveHour(hour: Int, amPm: AmPm?): Pair<Int, Boolean> {
        return when {
            hour == 0 -> 12 to true
            hour in 13..23 -> (hour - 12) to false
            hour == 12 -> 12 to (amPm != AmPm.AM)
            else -> {
                val hour12 = hour.coerceIn(1, 12)
                val isAm = when (amPm) {
                    AmPm.AM -> true
                    AmPm.PM -> false
                    null -> true
                }
                hour12 to isAm
            }
        }
    }

    private fun toTwentyFourHour(hour12: Int, isAm: Boolean): Int {
        return when {
            hour12 == 12 && isAm -> 0
            hour12 == 12 && !isAm -> 12
            !isAm -> hour12 + 12
            else -> hour12
        }
    }

    private fun calendarDayToAlarm(calendarDay: Int): Int = when (calendarDay) {
        Calendar.MONDAY -> Alarm.MONDAY
        Calendar.TUESDAY -> Alarm.TUESDAY
        Calendar.WEDNESDAY -> Alarm.WEDNESDAY
        Calendar.THURSDAY -> Alarm.THURSDAY
        Calendar.FRIDAY -> Alarm.FRIDAY
        Calendar.SATURDAY -> Alarm.SATURDAY
        else -> Alarm.SUNDAY
    }

    companion object {
        const val CONFIDENCE_THRESHOLD = 0.5f
    }
}
