package com.jaydippatel.liveweather.contactModule.receiver

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.domain.repository.CallLogRepository
import com.jaydippatel.liveweather.contactModule.notification.CallNotificationHelper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MissedCallActionReceiver : BroadcastReceiver() {

    @Inject lateinit var callLogRepository: CallLogRepository
    @Inject lateinit var callNotificationHelper: CallNotificationHelper
    @Inject lateinit var dispatchers: ContactDispatcherProvider

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        when (intent.action) {
            TelecomManager.ACTION_SHOW_MISSED_CALLS_NOTIFICATION -> {
                val count = intent.getIntExtra(TelecomManager.EXTRA_NOTIFICATION_COUNT, 0)
                if (count == 0) return
                val number = intent.getStringExtra(TelecomManager.EXTRA_NOTIFICATION_PHONE_NUMBER).orEmpty()
                callNotificationHelper.showMissedCallNotification(number, displayName = null)
                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + dispatchers.io).launch {
                    try {
                        callLogRepository.markMissedCallsRead(number.ifBlank { null })
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_MISSED_CALL_CALLBACK -> {
                val number = intent.getStringExtra(EXTRA_NUMBER).orEmpty()
                val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
                if (notificationId != -1) {
                    NotificationManagerCompat.from(context).cancel(notificationId)
                }
                if (number.isBlank()) return
                val hasCallPerm = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CALL_PHONE
                ) == PackageManager.PERMISSION_GRANTED
                if (!hasCallPerm) return

                runCatching {
                    val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                    telecomManager?.placeCall(Uri.parse("tel:$number"), Bundle())
                }
            }
        }
    }

    companion object {
        const val ACTION_MISSED_CALL_CALLBACK =
            "com.jaydippatel.liveweather.contactModule.MISSED_CALL_CALL_BACK"
        const val EXTRA_NUMBER = "extra_number"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    }
}
