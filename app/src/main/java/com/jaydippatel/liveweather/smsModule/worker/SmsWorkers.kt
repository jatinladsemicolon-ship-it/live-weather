package com.jaydippatel.liveweather.smsModule.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.domain.repository.MessageSender
import com.jaydippatel.liveweather.smsModule.domain.repository.ScheduledMessageRepository
import com.jaydippatel.liveweather.smsModule.domain.usecase.PurgeOldTrashedConversationsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SendMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SyncMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SyncMmsUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@HiltWorker
class SmsQueueFlushWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val messageSender: MessageSender,
    private val scheduledMessageRepository: ScheduledMessageRepository,
    private val sendMessageUseCase: SendMessageUseCase,
    private val timeProvider: TimeProvider
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val dueScheduled = scheduledMessageRepository.getDueScheduledMessages(timeProvider.nowMillis())
        for (scheduled in dueScheduled) {
            val sendResult = sendMessageUseCase(
                conversationId = scheduled.conversationId,
                recipientAddress = scheduled.recipientAddress,
                body = scheduled.body
            )
            if (sendResult is SmsResult.Success) {
                scheduledMessageRepository.markScheduledDispatched(scheduled.id)
            }
        }

        return when (messageSender.processPendingQueue()) {
            is SmsResult.Success -> Result.success()
            is SmsResult.Error -> Result.retry()
        }
    }
}

@HiltWorker
class SmsSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val syncMessagesUseCase: SyncMessagesUseCase
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return when (syncMessagesUseCase(forceFull = false)) {
            is SmsResult.Success -> Result.success()
            is SmsResult.Error -> Result.retry()
        }
    }
}

@HiltWorker
class MmsSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val syncMmsUseCase: SyncMmsUseCase
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return when (syncMmsUseCase(forceFull = false)) {
            is SmsResult.Success -> Result.success()
            is SmsResult.Error -> Result.retry()
        }
    }
}

@HiltWorker
class TrashAutoPurgeWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val purgeOldTrashedConversationsUseCase: PurgeOldTrashedConversationsUseCase,
    private val timeProvider: TimeProvider
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val cutoffMillis = timeProvider.nowMillis() - TimeUnit.DAYS.toMillis(TRASH_RETENTION_DAYS)
        return when (purgeOldTrashedConversationsUseCase(cutoffMillis)) {
            is SmsResult.Success -> Result.success()
            is SmsResult.Error -> Result.retry()
        }
    }

    private companion object {
        const val TRASH_RETENTION_DAYS = 30L
    }
}

@Singleton
class SmsWorkScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun enqueueQueueFlush() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<SmsQueueFlushWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_FLUSH_QUEUE,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun enqueueSync() {
        val request = OneTimeWorkRequestBuilder<SmsSyncWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_SYNC_SMS,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun enqueueMmsSync() {
        val request = OneTimeWorkRequestBuilder<MmsSyncWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_SYNC_MMS,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun enqueueTrashAutoPurge() {
        val request = PeriodicWorkRequestBuilder<TrashAutoPurgeWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_TRASH_PURGE,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    private companion object {
        const val WORK_FLUSH_QUEUE = "sms_flush_queue_work"
        const val WORK_SYNC_SMS = "sms_sync_work"
        const val WORK_SYNC_MMS = "sms_sync_mms_work"
        const val WORK_TRASH_PURGE = "sms_trash_auto_purge_work"
    }
}
