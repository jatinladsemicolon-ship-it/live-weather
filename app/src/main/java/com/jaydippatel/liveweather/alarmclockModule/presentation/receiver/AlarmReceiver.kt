package com.jaydippatel.liveweather.alarmclockModule.presentation.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.AlarmRepository
import com.jaydippatel.liveweather.alarmclockModule.domain.scheduler.AlarmScheduleKeys
import com.jaydippatel.liveweather.alarmclockModule.domain.scheduler.AlarmScheduler
import com.jaydippatel.liveweather.alarmclockModule.presentation.ringing.AlarmRingingActivity
import com.jaydippatel.liveweather.alarmclockModule.presentation.service.AlarmRingingService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {

    @Inject
    lateinit var repository: AlarmRepository

    @Inject
    lateinit var scheduler: AlarmScheduler

    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getIntExtra(AlarmScheduleKeys.EXTRA_ALARM_ID, -1)
        val title = intent.getStringExtra(AlarmScheduleKeys.EXTRA_ALARM_TITLE).orEmpty()
        val hour = intent.getIntExtra(AlarmScheduleKeys.EXTRA_HOUR, 8)
        val minute = intent.getIntExtra(AlarmScheduleKeys.EXTRA_MINUTE, 0)
        val isAm = intent.getBooleanExtra(AlarmScheduleKeys.EXTRA_ALARM_IS_AM, true)
        val vibration = intent.getBooleanExtra(AlarmScheduleKeys.EXTRA_ALARM_VIBRATION, true)
        val soundUri = intent.getStringExtra(AlarmScheduleKeys.EXTRA_ALARM_SOUND_URI).orEmpty()
        val snoozeMinutes = intent.getIntExtra(AlarmScheduleKeys.EXTRA_ALARM_SNOOZE_DURATION, 10)

        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                rescheduleNext(alarmId)
            } finally {
                pending.finish()
            }
        }

        wakeScreen(context)
        val serviceIntent = AlarmRingingService.createIntent(
            context, alarmId, title, hour, minute, isAm, vibration, soundUri, snoozeMinutes
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent)
            } else {
                context.startService(serviceIntent)
            }
        } catch (_: Exception) {
            try {
                context.startActivity(
                    AlarmRingingActivity.createIntent(
                        context, alarmId, title, hour, minute, isAm, vibration, soundUri, snoozeMinutes
                    ).addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                )
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun rescheduleNext(alarmId: Int) {
        if (alarmId == -1) return
        val alarm = repository.getAlarms().firstOrNull { it.id == alarmId } ?: return
        if (alarm.isEnabled && alarm.days.isNotEmpty()) {
            scheduler.schedule(alarm)
        }
    }

    @Suppress("DEPRECATION")
    private fun wakeScreen(context: Context) {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = powerManager.newWakeLock(
            PowerManager.FULL_WAKE_LOCK or
                PowerManager.ACQUIRE_CAUSES_WAKEUP or
                PowerManager.ON_AFTER_RELEASE,
            "LiveWeather:AlarmWakeLock"
        )
        wakeLock.acquire(10_000L)
    }
}
