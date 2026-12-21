package com.jaydippatel.liveweather.smsModule.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.domain.repository.ScheduledMessageRepository
import com.jaydippatel.liveweather.smsModule.worker.SmsWorkScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class SmsBootReceiver : BroadcastReceiver() {

    @Inject
    lateinit var workScheduler: SmsWorkScheduler

    @Inject
    lateinit var scheduledMessageRepository: ScheduledMessageRepository

    @Inject
    lateinit var alarmScheduler: ScheduledSmsAlarmScheduler

    @Inject
    lateinit var timeProvider: TimeProvider

    @Inject
    lateinit var dispatchers: DispatcherProvider

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_USER_UNLOCKED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + dispatchers.io).launch {
            try {
                workScheduler.enqueueSync()
                workScheduler.enqueueQueueFlush()
                workScheduler.enqueueTrashAutoPurge()

                val now = timeProvider.nowMillis()
                scheduledMessageRepository.listPending().forEach { scheduled ->
                    val triggerAt = if (scheduled.scheduledAtMillis < now) {
                        now + PAST_TRIGGER_DELAY_MILLIS
                    } else {
                        scheduled.scheduledAtMillis
                    }
                    alarmScheduler.schedule(scheduled.id, triggerAt)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private companion object {
        const val PAST_TRIGGER_DELAY_MILLIS = 5_000L
    }
}
