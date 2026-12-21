package com.jaydippatel.liveweather.alarmclockModule.presentation.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.domain.scheduler.AlarmScheduleKeys
import com.jaydippatel.liveweather.alarmclockModule.presentation.ringing.AlarmRingPlayer
import com.jaydippatel.liveweather.alarmclockModule.presentation.ringing.AlarmRingingActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class AlarmRingingService : Service() {

    private val player = AlarmRingPlayer()
    private var extras: Intent? = null
    private var playing = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            player.stop()
            playing = false
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent != null && intent.action != ACTION_REPOST) {
            extras = Intent(intent)
        }
        val ringingIntent = ringingActivityIntent()
        startForegroundCompat(createAlarmNotification(ringingIntent))
        if (!playing) {
            val source = extras ?: intent
            player.start(
                this,
                source?.getStringExtra(AlarmScheduleKeys.EXTRA_ALARM_SOUND_URI).orEmpty(),
                source?.getBooleanExtra(AlarmScheduleKeys.EXTRA_ALARM_VIBRATION, true) ?: true
            )
            playing = true
        }
        if (intent?.action != ACTION_REPOST) {
            try {
                startActivity(ringingIntent)
            } catch (_: Exception) {
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        player.stop()
        playing = false
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun ringingActivityIntent(): Intent {
        val source = extras
        return AlarmRingingActivity.createIntent(
            context = this,
            alarmId = source?.getIntExtra(AlarmScheduleKeys.EXTRA_ALARM_ID, -1) ?: -1,
            title = source?.getStringExtra(AlarmScheduleKeys.EXTRA_ALARM_TITLE).orEmpty(),
            hour = source?.getIntExtra(AlarmScheduleKeys.EXTRA_HOUR, 8) ?: 8,
            minute = source?.getIntExtra(AlarmScheduleKeys.EXTRA_MINUTE, 0) ?: 0,
            isAm = source?.getBooleanExtra(AlarmScheduleKeys.EXTRA_ALARM_IS_AM, true) ?: true,
            vibrationEnabled = source?.getBooleanExtra(AlarmScheduleKeys.EXTRA_ALARM_VIBRATION, true) ?: true,
            ringtoneUri = source?.getStringExtra(AlarmScheduleKeys.EXTRA_ALARM_SOUND_URI).orEmpty(),
            snoozeMinutes = source?.getIntExtra(AlarmScheduleKeys.EXTRA_ALARM_SNOOZE_DURATION, 10) ?: 10
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createAlarmNotification(ringingIntent: Intent): Notification {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.alarm_ring_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.alarm_ring_channel_description)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
                setBypassDnd(true)
                enableVibration(true)
                setSound(null, null)
            }
            manager.createNotificationChannel(channel)
        }
        val alarmId = extras?.getIntExtra(AlarmScheduleKeys.EXTRA_ALARM_ID, -1) ?: NOTIFICATION_ID
        val requestCode = alarmId.takeIf { it != -1 } ?: NOTIFICATION_ID
        val contentPending = PendingIntent.getActivity(
            this,
            requestCode,
            ringingIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val title = extras?.getStringExtra(AlarmScheduleKeys.EXTRA_ALARM_TITLE)
            ?.ifBlank { null }
            ?: getString(R.string.alarm_clock_title_alarm)
        val hour = extras?.getIntExtra(AlarmScheduleKeys.EXTRA_HOUR, 8) ?: 8
        val minute = extras?.getIntExtra(AlarmScheduleKeys.EXTRA_MINUTE, 0) ?: 0
        val time = String.format("%02d:%02d", hour, minute)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_clock_vector)
            .setContentTitle(title)
            .setContentText(getString(R.string.alarm_ring_notification_text, time))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(contentPending, true)
            .setContentIntent(contentPending)
            .build()
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 8888
        private const val CHANNEL_ID = "alarm_ringing_channel"
        const val ACTION_STOP = "com.jaydippatel.liveweather.ACTION_STOP_RINGING"
        const val ACTION_REPOST = "com.jaydippatel.liveweather.ACTION_REPOST_RINGING"

        fun createIntent(
            context: Context,
            alarmId: Int,
            title: String,
            hour: Int,
            minute: Int,
            isAm: Boolean,
            vibrationEnabled: Boolean,
            ringtoneUri: String,
            snoozeMinutes: Int
        ): Intent {
            return Intent(context, AlarmRingingService::class.java)
                .putExtra(AlarmScheduleKeys.EXTRA_ALARM_ID, alarmId)
                .putExtra(AlarmScheduleKeys.EXTRA_ALARM_TITLE, title)
                .putExtra(AlarmScheduleKeys.EXTRA_HOUR, hour)
                .putExtra(AlarmScheduleKeys.EXTRA_MINUTE, minute)
                .putExtra(AlarmScheduleKeys.EXTRA_ALARM_IS_AM, isAm)
                .putExtra(AlarmScheduleKeys.EXTRA_ALARM_VIBRATION, vibrationEnabled)
                .putExtra(AlarmScheduleKeys.EXTRA_ALARM_SOUND_URI, ringtoneUri)
                .putExtra(AlarmScheduleKeys.EXTRA_ALARM_SNOOZE_DURATION, snoozeMinutes)
        }
    }
}
