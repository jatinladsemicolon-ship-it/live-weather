package com.jaydippatel.liveweather.smsModule.data.repository

import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.IdGenerator
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.data.datasource.SmsLocalDataSource
import com.jaydippatel.liveweather.smsModule.data.local.entity.ScheduledMessageEntity
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsErrorMapper
import com.jaydippatel.liveweather.smsModule.domain.model.ScheduledMessage
import com.jaydippatel.liveweather.smsModule.domain.repository.ScheduledMessageRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.ScheduledSmsScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScheduledMessageRepositoryImpl @Inject constructor(
    private val localDataSource: SmsLocalDataSource,
    private val scheduledSmsScheduler: ScheduledSmsScheduler,
    private val idGenerator: IdGenerator,
    private val timeProvider: TimeProvider,
    private val errorMapper: SmsErrorMapper,
    private val dispatchers: DispatcherProvider
) : ScheduledMessageRepository {

    override fun observeScheduledMessages(): Flow<List<ScheduledMessage>> {
        return localDataSource.observeScheduledMessages()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)
    }

    override suspend fun scheduleMessage(
        conversationId: String,
        recipientAddress: String,
        body: String,
        scheduledAtMillis: Long
    ): SmsResult<ScheduledMessage> = withContext(dispatchers.io) {
        runCatching {
            val entity = ScheduledMessageEntity(
                id = idGenerator.generateId(),
                conversationId = conversationId,
                recipientAddress = recipientAddress,
                body = body,
                scheduledAtMillis = scheduledAtMillis,
                createdAtMillis = timeProvider.nowMillis(),
                isDispatched = false
            )
            localDataSource.upsertScheduledMessage(entity)
            scheduledSmsScheduler.schedule(entity.id, entity.scheduledAtMillis)
            SmsResult.Success(entity.toDomain())
        }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
    }

    override suspend fun cancelScheduledMessage(id: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.deleteScheduledMessage(id)
                scheduledSmsScheduler.cancel(id)
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun getDueScheduledMessages(nowMillis: Long): List<ScheduledMessage> =
        withContext(dispatchers.io) {
            localDataSource.getDueScheduledMessages(nowMillis).map { it.toDomain() }
        }

    override suspend fun listPending(): List<ScheduledMessage> = withContext(dispatchers.io) {
        localDataSource.listPendingScheduledMessages().map { it.toDomain() }
    }

    override suspend fun getScheduledMessageById(id: String): ScheduledMessage? =
        withContext(dispatchers.io) {
            localDataSource.getScheduledMessageById(id)?.toDomain()
        }

    override suspend fun markScheduledDispatched(id: String) = withContext(dispatchers.io) {
        localDataSource.markScheduledDispatched(id)
        scheduledSmsScheduler.cancel(id)
    }

    private fun ScheduledMessageEntity.toDomain(): ScheduledMessage = ScheduledMessage(
        id = id,
        conversationId = conversationId,
        recipientAddress = recipientAddress,
        body = body,
        scheduledAtMillis = scheduledAtMillis,
        createdAtMillis = createdAtMillis,
        isDispatched = isDispatched
    )
}
