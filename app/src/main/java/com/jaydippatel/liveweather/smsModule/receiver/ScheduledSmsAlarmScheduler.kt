package com.jaydippatel.liveweather.smsModule.receiver

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.jaydippatel.liveweather.smsModule.domain.repository.ScheduledSmsScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScheduledSmsAlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) : ScheduledSmsScheduler {

    override fun schedule(scheduledId: String, triggerAtMillis: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = createPendingIntent(
            scheduledId = scheduledId,
            flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        val safeTriggerAt = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + MIN_TRIGGER_DELAY_MILLIS)
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        val scheduled = runCatching {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTriggerAt, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTriggerAt, pendingIntent)
            }
        }.isSuccess
        if (!scheduled) {
            runCatching {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, safeTriggerAt, pendingIntent)
            }.onFailure {
                runCatching { alarmManager.set(AlarmManager.RTC_WAKEUP, safeTriggerAt, pendingIntent) }
            }
        }
    }

    override fun cancel(scheduledId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = createPendingIntent(
            scheduledId = scheduledId,
            flags = PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun createPendingIntent(scheduledId: String, flags: Int): PendingIntent? {
        val intent = Intent(context, ScheduledSmsReceiver::class.java).apply {
            action = ScheduledSmsReceiver.ACTION_SEND_SCHEDULED_SMS
            setPackage(context.packageName)
            putExtra(ScheduledSmsReceiver.EXTRA_SCHEDULED_ID, scheduledId)
        }
        return PendingIntent.getBroadcast(
            context.applicationContext,
            scheduledId.hashCode() and 0x7fffffff,
            intent,
            flags
        )
    }

    private companion object {
        const val MIN_TRIGGER_DELAY_MILLIS = 1_000L
    }
}
