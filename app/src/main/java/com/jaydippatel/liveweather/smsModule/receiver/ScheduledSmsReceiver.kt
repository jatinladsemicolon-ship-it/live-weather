package com.jaydippatel.liveweather.smsModule.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.domain.model.MessageStatus
import com.jaydippatel.liveweather.smsModule.domain.repository.ScheduledMessageRepository
import com.jaydippatel.liveweather.smsModule.domain.usecase.SendGroupMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SendMessageUseCase
import com.jaydippatel.liveweather.smsModule.worker.SmsWorkScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class ScheduledSmsReceiver : BroadcastReceiver() {

    @Inject lateinit var scheduledMessageRepository: ScheduledMessageRepository
    @Inject lateinit var sendMessageUseCase: SendMessageUseCase
    @Inject lateinit var sendGroupMessageUseCase: SendGroupMessageUseCase
    @Inject lateinit var workScheduler: SmsWorkScheduler
    @Inject lateinit var dispatchers: DispatcherProvider

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        if (intent.action != ACTION_SEND_SCHEDULED_SMS) return

        val scheduledId = intent.getStringExtra(EXTRA_SCHEDULED_ID).orEmpty()
        if (scheduledId.isBlank()) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + dispatchers.io).launch {
            try {
                val scheduled = scheduledMessageRepository.getScheduledMessageById(scheduledId)
                    ?: return@launch
                if (scheduled.isDispatched) return@launch

                val result = if (scheduled.conversationId.startsWith(GROUP_PREFIX)) {
                    val groupId = scheduled.conversationId.removePrefix(GROUP_PREFIX)
                    sendGroupMessageUseCase(groupId, scheduled.body)
                } else {
                    sendMessageUseCase(
                        conversationId = scheduled.conversationId,
                        recipientAddress = scheduled.recipientAddress,
                        body = scheduled.body
                    )
                }
                if (result is SmsResult.Success) {
                    scheduledMessageRepository.markScheduledDispatched(scheduled.id)
                    if (result.data.status == MessageStatus.QUEUED) {
                        workScheduler.enqueueQueueFlush()
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_SEND_SCHEDULED_SMS = "com.jaydippatel.liveweather.smsModule.ACTION_SEND_SCHEDULED_SMS"
        const val EXTRA_SCHEDULED_ID = "extra_scheduled_id"
        private const val GROUP_PREFIX = "group_"
    }
}
