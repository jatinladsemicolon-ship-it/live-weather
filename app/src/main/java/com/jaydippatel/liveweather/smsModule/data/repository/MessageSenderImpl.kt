package com.jaydippatel.liveweather.smsModule.data.repository

import com.jaydippatel.liveweather.smsModule.core.ConnectivityObserver
import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.data.datasource.SmsLocalDataSource
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsErrorMapper
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsMappers.toDomain
import com.jaydippatel.liveweather.smsModule.data.telephony.SmsTelephonyDataSource
import com.jaydippatel.liveweather.smsModule.domain.model.DeliveryState
import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.model.MessageStatus
import com.jaydippatel.liveweather.smsModule.domain.repository.MessageRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.MessageSender
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MessageSenderImpl @Inject constructor(
    private val localDataSource: SmsLocalDataSource,
    private val messageRepository: MessageRepository,
    private val telephonyDataSource: SmsTelephonyDataSource,
    private val connectivityObserver: ConnectivityObserver,
    private val timeProvider: TimeProvider,
    private val errorMapper: SmsErrorMapper,
    private val dispatchers: DispatcherProvider
) : MessageSender {

    override suspend fun send(message: Message): SmsResult<Message> =
        withContext(dispatchers.io) {
            if (!connectivityObserver.isCurrentlyConnected()) {
                // Keep QUEUED offline; queued messages are flushed when connectivity returns.
                return@withContext SmsResult.Success(message)
            }
            dispatchMessage(message)
        }

    override suspend fun retry(messageId: String): SmsResult<Message> =
        withContext(dispatchers.io) {
            val found = localDataSource.getMessageById(messageId)?.toDomain()
                ?: return@withContext SmsResult.Error(SmsError.NotFound)
            dispatchMessage(found)
        }

    override suspend fun processPendingQueue(): SmsResult<Int> =
        withContext(dispatchers.io) {
            if (!connectivityObserver.isCurrentlyConnected()) {
                return@withContext SmsResult.Success(0)
            }
            runCatching {
                val queued = localDataSource.getMessagesByStatus(
                    listOf(MessageStatus.QUEUED.name)
                )
                var sentCount = 0
                for (item in queued) {
                    val result = dispatchMessage(item.toDomain())
                    if (result is SmsResult.Success &&
                        result.data.status == MessageStatus.SENT
                    ) {
                        sentCount += 1
                    }
                }
                SmsResult.Success(sentCount)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    private suspend fun dispatchMessage(message: Message): SmsResult<Message> {
        val attemptTime = timeProvider.nowMillis()
        val nextAttempt = message.deliveryState.attemptCount + 1

        messageRepository.updateDeliveryState(
            messageId = message.id,
            status = MessageStatus.SENDING,
            deliveryState = DeliveryState(
                status = MessageStatus.SENDING,
                attemptCount = nextAttempt,
                lastAttemptAtMillis = attemptTime
            )
        )

        return runCatching {
            telephonyDataSource.sendSms(
                address = message.recipientAddress,
                body = message.body,
                threadId = message.conversationId.toLongOrNull(),
                messageId = message.id,
                attemptCount = nextAttempt
            )
            val sentState = DeliveryState(
                status = MessageStatus.SENT,
                attemptCount = nextAttempt,
                lastAttemptAtMillis = attemptTime,
                failureReason = null
            )
            messageRepository.updateDeliveryState(
                messageId = message.id,
                status = MessageStatus.SENT,
                deliveryState = sentState
            )
            val updated = localDataSource.getMessageById(message.id)?.toDomain()
                ?: message.copy(
                    status = MessageStatus.SENT,
                    deliveryState = sentState,
                    updatedAtMillis = attemptTime
                )
            SmsResult.Success(updated)
        }.getOrElse { throwable ->
            val mappedError = errorMapper.map(throwable)
            val failedState = DeliveryState(
                status = MessageStatus.FAILED,
                attemptCount = nextAttempt,
                lastAttemptAtMillis = attemptTime,
                failureReason = mappedError
            )
            messageRepository.updateDeliveryState(
                messageId = message.id,
                status = MessageStatus.FAILED,
                deliveryState = failedState
            )
            SmsResult.Error(mappedError)
        }
    }
}
