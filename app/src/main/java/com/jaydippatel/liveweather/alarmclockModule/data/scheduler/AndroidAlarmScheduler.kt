package com.jaydippatel.liveweather.alarmclockModule.data.scheduler

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.domain.scheduler.AlarmScheduleKeys
import com.jaydippatel.liveweather.alarmclockModule.domain.scheduler.AlarmScheduler
import com.jaydippatel.liveweather.alarmclockModule.domain.scheduler.AlarmTriggerCalculator
import com.jaydippatel.liveweather.alarmclockModule.presentation.receiver.AlarmReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) : AlarmScheduler {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun schedule(alarm: Alarm) {
        if (!alarm.isEnabled || alarm.days.isEmpty()) return
        val triggerAt = AlarmTriggerCalculator.nextTriggerMillis(alarm) ?: return
        arm(triggerAt, pendingIntent(alarm))
    }

    override fun snooze(alarm: Alarm) {
        val minutes = alarm.snoozeMinutes.coerceAtLeast(1)
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        arm(triggerAt, pendingIntent(alarm))
    }

    override fun cancel(alarmId: Int) {
        try {
            val intent = Intent(context, AlarmReceiver::class.java)
            val pending = PendingIntent.getBroadcast(
                context,
                alarmId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pending)
        } catch (_: Exception) {
        }
    }

    private fun pendingIntent(alarm: Alarm): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmScheduleKeys.EXTRA_ALARM_ID, alarm.id)
            putExtra(AlarmScheduleKeys.EXTRA_ALARM_TITLE, alarm.title)
            putExtra(AlarmScheduleKeys.EXTRA_HOUR, alarm.hour)
            putExtra(AlarmScheduleKeys.EXTRA_MINUTE, alarm.minute)
            putExtra(AlarmScheduleKeys.EXTRA_ALARM_IS_AM, alarm.isAm)
            putExtra(AlarmScheduleKeys.EXTRA_ALARM_VIBRATION, alarm.isVibrationEnabled)
            putExtra(AlarmScheduleKeys.EXTRA_ALARM_SOUND_URI, alarm.ringtoneUri)
            putExtra(AlarmScheduleKeys.EXTRA_ALARM_SNOOZE_DURATION, alarm.snoozeMinutes)
            addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        }
        return PendingIntent.getBroadcast(
            context,
            alarm.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun arm(triggerAtMillis: Long, pendingIntent: PendingIntent) {
        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
                alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } catch (_: Exception) {
            }
        } catch (_: Exception) {
        }
    }
}
