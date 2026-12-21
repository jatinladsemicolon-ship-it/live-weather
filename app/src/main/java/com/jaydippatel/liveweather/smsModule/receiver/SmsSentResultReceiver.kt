package com.jaydippatel.liveweather.smsModule.receiver

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.domain.model.DeliveryState
import com.jaydippatel.liveweather.smsModule.domain.model.MessageStatus
import com.jaydippatel.liveweather.smsModule.domain.repository.MessageRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SmsSentResultReceiver : BroadcastReceiver() {

    @Inject lateinit var messageRepository: MessageRepository
    @Inject lateinit var timeProvider: TimeProvider
    @Inject lateinit var dispatchers: DispatcherProvider

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val action = intent.action
        if (action != ACTION_SMS_SENT && action != ACTION_SMS_DELIVERED) return

        val messageId = intent.getStringExtra(EXTRA_MESSAGE_ID).orEmpty()
        val attemptCount = intent.getIntExtra(EXTRA_ATTEMPT_COUNT, 1)
        if (messageId.isBlank()) return

        val success = resultCode == Activity.RESULT_OK
        val code = resultCode
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + dispatchers.io).launch {
            try {
                val now = timeProvider.nowMillis()
                val status = when {
                    action == ACTION_SMS_DELIVERED && success -> MessageStatus.DELIVERED
                    success -> MessageStatus.SENT
                    else -> MessageStatus.FAILED
                }
                messageRepository.updateDeliveryState(
                    messageId = messageId,
                    status = status,
                    deliveryState = DeliveryState(
                        status = status,
                        attemptCount = attemptCount,
                        lastAttemptAtMillis = now,
                        failureReason = if (success) null else SmsError.SendFailed(errorCode = code)
                    )
                )
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SMS_SENT = "com.jaydippatel.liveweather.smsModule.ACTION_SMS_SENT"
        const val ACTION_SMS_DELIVERED = "com.jaydippatel.liveweather.smsModule.ACTION_SMS_DELIVERED"
        const val EXTRA_MESSAGE_ID = "extra_message_id"
        const val EXTRA_ATTEMPT_COUNT = "extra_attempt_count"
        private const val DELIVERED_REQUEST_SALT = 0x5F3759DF

        fun createPendingIntent(
            context: Context,
            messageId: String,
            attemptCount: Int
        ): PendingIntent = buildPendingIntent(
            context = context,
            action = ACTION_SMS_SENT,
            messageId = messageId,
            attemptCount = attemptCount,
            requestCode = messageId.hashCode()
        )

        fun createDeliveredPendingIntent(
            context: Context,
            messageId: String,
            attemptCount: Int
        ): PendingIntent = buildPendingIntent(
            context = context,
            action = ACTION_SMS_DELIVERED,
            messageId = messageId,
            attemptCount = attemptCount,
            requestCode = messageId.hashCode() xor DELIVERED_REQUEST_SALT
        )

        private fun buildPendingIntent(
            context: Context,
            action: String,
            messageId: String,
            attemptCount: Int,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, SmsSentResultReceiver::class.java).apply {
                this.action = action
                setPackage(context.packageName)
                putExtra(EXTRA_MESSAGE_ID, messageId)
                putExtra(EXTRA_ATTEMPT_COUNT, attemptCount)
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            return PendingIntent.getBroadcast(
                context.applicationContext,
                requestCode and 0x7fffffff,
                intent,
                flags
            )
        }
    }
}
