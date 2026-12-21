package com.jaydippatel.liveweather.smsModule.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.provider.Telephony
import com.jaydippatel.liveweather.smsModule.core.DefaultSmsRoleHelper
import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.SmsConstants
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.domain.repository.SmsSettingsRepository
import com.jaydippatel.liveweather.smsModule.domain.usecase.HandleIncomingSmsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SyncMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.validation.OtpExtractor
import com.jaydippatel.liveweather.smsModule.notification.SmsNotificationHelper
import com.jaydippatel.liveweather.smsModule.service.OtpOverlayService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SmsReceiver : BroadcastReceiver() {

    @Inject lateinit var dispatchers: DispatcherProvider
    @Inject lateinit var timeProvider: TimeProvider
    @Inject lateinit var roleHelper: DefaultSmsRoleHelper
    @Inject lateinit var handleIncomingSmsUseCase: HandleIncomingSmsUseCase
    @Inject lateinit var syncMessagesUseCase: SyncMessagesUseCase
    @Inject lateinit var notificationHelper: SmsNotificationHelper
    @Inject lateinit var otpExtractor: OtpExtractor
    @Inject lateinit var settingsRepository: SmsSettingsRepository

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val action = intent.action
        if (action != Telephony.Sms.Intents.SMS_DELIVER_ACTION &&
            action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION
        ) {
            return
        }

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val sender = messages[0].displayOriginatingAddress.orEmpty()
        val body = messages.joinToString(separator = "") { it.displayMessageBody.orEmpty() }
        val pduTimestamp = messages.map { it.timestampMillis }.filter { it > 0L }.maxOrNull()
            ?: timeProvider.nowMillis()

        val now = timeProvider.nowMillis()
        synchronized(SmsReceiver::class.java) {
            if (body == lastProcessedBody &&
                (now - lastProcessedTimeMillis) < SmsConstants.DUPLICATE_WINDOW_MILLIS
            ) {
                return
            }
            lastProcessedBody = body
            lastProcessedTimeMillis = now
        }

        val isDeliver = action == Telephony.Sms.Intents.SMS_DELIVER_ACTION
        val isDefaultSms = roleHelper.isDefaultSmsApp()
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + dispatchers.io).launch {
            try {
                if (!isDeliver && !isDefaultSms) {
                    syncMessagesUseCase(forceFull = false)
                    return@launch
                }

                val threadId = runCatching {
                    Telephony.Threads.getOrCreateThreadId(context, sender)
                }.getOrDefault(0L)
                val conversationId = if (threadId > 0L) threadId.toString() else sender

                val result = handleIncomingSmsUseCase(
                    conversationId = conversationId,
                    senderAddress = sender,
                    body = body,
                    timestampMillis = pduTimestamp,
                    persistToSystemProvider = isDefaultSms
                )
                if (result is SmsResult.Success) {
                    val saved = result.data ?: return@launch
                    if (!saved.isConversationMuted) {
                        notificationHelper.showIncomingSmsNotification(
                            conversationId = saved.conversationId,
                            senderAddress = sender,
                            senderName = saved.senderDisplayName,
                            body = body
                        )
                    }
                    showOtpOverlayIfEnabled(context, body)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private suspend fun showOtpOverlayIfEnabled(context: Context, body: String) {
        val code = otpExtractor.extractOtp(body) ?: return
        if (!settingsRepository.observeSettings().first().quickOtpEnabled) return
        if (!Settings.canDrawOverlays(context)) return
        OtpOverlayService.start(context, code)
    }

    private companion object {
        @Volatile var lastProcessedBody: String = ""
        @Volatile var lastProcessedTimeMillis: Long = 0L
    }
}
