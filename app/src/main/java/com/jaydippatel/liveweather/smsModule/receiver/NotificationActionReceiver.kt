package com.jaydippatel.liveweather.smsModule.receiver

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.domain.usecase.MarkConversationReadUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SendMessageUseCase
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {

    @Inject lateinit var markConversationReadUseCase: MarkConversationReadUseCase
    @Inject lateinit var sendMessageUseCase: SendMessageUseCase
    @Inject lateinit var dispatchers: DispatcherProvider

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val conversationId = intent.getStringExtra(EXTRA_CONVERSATION_ID).orEmpty()
        val address = intent.getStringExtra(EXTRA_ADDRESS).orEmpty()
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)

        when (intent.action) {
            ACTION_MARK_READ -> {
                if (conversationId.isBlank()) return
                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + dispatchers.io).launch {
                    try {
                        markConversationReadUseCase(conversationId)
                        if (notificationId != -1) {
                            NotificationManagerCompat.from(context).cancel(notificationId)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_REPLY -> {
                val replyText = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(KEY_TEXT_REPLY)
                    ?.toString()
                    .orEmpty()
                if (replyText.isBlank() || conversationId.isBlank() || address.isBlank()) return

                val pendingResult = goAsync()
                CoroutineScope(SupervisorJob() + dispatchers.io).launch {
                    try {
                        sendMessageUseCase(
                            conversationId = conversationId,
                            recipientAddress = address,
                            body = replyText
                        )
                        markConversationReadUseCase(conversationId)
                        if (notificationId != -1) {
                            NotificationManagerCompat.from(context).cancel(notificationId)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ACTION_COPY_OTP -> {
                val otpCode = intent.getStringExtra(EXTRA_OTP_CODE).orEmpty()
                if (otpCode.isBlank()) return
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                clipboard?.setPrimaryClip(ClipData.newPlainText("OTP Code", otpCode))
                Toast.makeText(
                    context,
                    context.getString(R.string.sms_otp_copied_fmt, otpCode),
                    Toast.LENGTH_SHORT
                ).show()
                if (notificationId != -1) {
                    NotificationManagerCompat.from(context).cancel(notificationId)
                }
            }
        }
    }

    companion object {
        const val ACTION_MARK_READ = "com.jaydippatel.liveweather.smsModule.ACTION_MARK_READ"
        const val ACTION_REPLY = "com.jaydippatel.liveweather.smsModule.ACTION_REPLY"
        const val ACTION_COPY_OTP = "com.jaydippatel.liveweather.smsModule.ACTION_COPY_OTP"
        const val KEY_TEXT_REPLY = "key_text_reply"
        const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
        const val EXTRA_ADDRESS = "extra_address"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_OTP_CODE = "extra_otp_code"
    }
}
