package com.jaydippatel.liveweather.smsModule.receiver

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.domain.model.AfterCallReminder
import com.jaydippatel.liveweather.smsModule.domain.repository.AfterCallReminderRepository
import com.jaydippatel.liveweather.smsModule.presentation.aftercall.SmsAfterCallActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class AfterCallReminderReceiver : BroadcastReceiver() {

    @Inject lateinit var reminderRepository: AfterCallReminderRepository
    @Inject lateinit var dispatchers: DispatcherProvider

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent?.action != ACTION_FIRE_REMINDER) return
        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID).orEmpty()
        if (reminderId.isBlank()) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + dispatchers.io).launch {
            try {
                val reminder = reminderRepository.getReminderById(reminderId) ?: return@launch
                if (!reminder.isTriggered) {
                    showReminderNotification(context.applicationContext, reminder)
                    reminderRepository.markTriggered(reminder.id)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun showReminderNotification(context: Context, reminder: AfterCallReminder) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel(context)
        val openIntent = SmsAfterCallActivity.createIntent(
            context = context,
            phoneNumber = reminder.phoneNumber
        )
        val notifId = (reminder.id.hashCode() and 0x0fffffff) + NOTIF_BASE
        val pendingIntent = PendingIntent.getActivity(
            context,
            notifId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tool_msg)
            .setContentTitle(context.getString(R.string.sms_after_call_reminder_title))
            .setContentText(reminder.title)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reminder.title))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.sms_after_call_reminder_title),
            NotificationManager.IMPORTANCE_HIGH
        )
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_FIRE_REMINDER =
            "com.jaydippatel.liveweather.smsModule.ACTION_FIRE_AFTER_CALL_REMINDER"
        const val EXTRA_REMINDER_ID = "extra_after_call_reminder_id"
        private const val CHANNEL_ID = "sms_after_call_reminders"
        private const val NOTIF_BASE = 74_000
    }
}
