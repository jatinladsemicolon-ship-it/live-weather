package com.jaydippatel.liveweather.contactModule.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.presentation.incall.InCallActivity
import com.jaydippatel.liveweather.contactModule.receiver.CallActionReceiver
import com.jaydippatel.liveweather.contactModule.receiver.MissedCallActionReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun buildIncomingCallNotification(callerNameOrNumber: String): Notification {
        ensureChannels()
        val answerIntent = PendingIntent.getBroadcast(
            context,
            101,
            Intent(context, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_ANSWER),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val rejectIntent = PendingIntent.getBroadcast(
            context,
            102,
            Intent(context, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_REJECT),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_INCOMING)
            .setSmallIcon(R.drawable.ic_dial_icon)
            .setContentTitle(callerNameOrNumber.ifBlank { context.getString(R.string.contact_unknown_caller) })
            .setContentText(context.getString(R.string.contact_incoming_call))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setContentIntent(inCallPendingIntent())
            .setFullScreenIntent(inCallPendingIntent(), true)
            .addAction(0, context.getString(R.string.contact_call_answer), answerIntent)
            .addAction(0, context.getString(R.string.contact_call_decline), rejectIntent)
            .build()
    }

    fun buildOngoingCallNotification(callerNameOrNumber: String): Notification {
        ensureChannels()
        val hangUpIntent = PendingIntent.getBroadcast(
            context,
            103,
            Intent(context, CallActionReceiver::class.java).setAction(CallActionReceiver.ACTION_HANG_UP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_dial_icon)
            .setContentTitle(callerNameOrNumber.ifBlank { context.getString(R.string.contact_unknown_caller) })
            .setContentText(context.getString(R.string.contact_ongoing_call))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setOngoing(true)
            .setContentIntent(inCallPendingIntent())
            .addAction(0, context.getString(R.string.contact_call_hang_up), hangUpIntent)
            .build()
    }

    private fun inCallPendingIntent(): PendingIntent {
        val intent = Intent(context, InCallActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return PendingIntent.getActivity(
            context,
            100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showMissedCallNotification(number: String, displayName: String?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannels()
        val notificationId = (number.hashCode() and 0x0fffffff) + 20_000
        val callBackIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            Intent(context, MissedCallActionReceiver::class.java).apply {
                action = MissedCallActionReceiver.ACTION_MISSED_CALL_CALLBACK
                putExtra(MissedCallActionReceiver.EXTRA_NUMBER, number)
                putExtra(MissedCallActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_MISSED)
            .setSmallIcon(R.drawable.ic_dial_icon)
            .setContentTitle(context.getString(R.string.contact_missed_call))
            .setContentText(displayName?.takeIf { it.isNotBlank() } ?: number)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .addAction(0, context.getString(R.string.contact_call_back), callBackIntent)
            .build()

        NotificationManagerCompat.from(context).notify(notificationId, notification)
    }

    fun cancelCallNotification() {
        NotificationManagerCompat.from(context).cancel(ONGOING_NOTIFICATION_ID)
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_INCOMING) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_INCOMING,
                    context.getString(R.string.contact_channel_incoming),
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
        }
        if (manager.getNotificationChannel(CHANNEL_ONGOING) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ONGOING,
                    context.getString(R.string.contact_channel_ongoing),
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
        if (manager.getNotificationChannel(CHANNEL_MISSED) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_MISSED,
                    context.getString(R.string.contact_channel_missed),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
    }

    companion object {
        const val ONGOING_NOTIFICATION_ID = 2001
        private const val CHANNEL_INCOMING = "contact_incoming_calls"
        private const val CHANNEL_ONGOING = "contact_ongoing_calls"
        private const val CHANNEL_MISSED = "contact_missed_calls"
    }
}
