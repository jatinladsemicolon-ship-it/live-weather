package com.jaydippatel.liveweather.smsModule.data.repository

import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.IdGenerator
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.data.datasource.SmsLocalDataSource
import com.jaydippatel.liveweather.smsModule.data.local.entity.AfterCallReminderEntity
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsErrorMapper
import com.jaydippatel.liveweather.smsModule.domain.model.AfterCallReminder
import com.jaydippatel.liveweather.smsModule.domain.repository.AfterCallReminderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AfterCallReminderRepositoryImpl @Inject constructor(
    private val localDataSource: SmsLocalDataSource,
    private val idGenerator: IdGenerator,
    private val timeProvider: TimeProvider,
    private val errorMapper: SmsErrorMapper,
    private val dispatchers: DispatcherProvider
) : AfterCallReminderRepository {

    override fun observeReminders(): Flow<List<AfterCallReminder>> {
        return localDataSource.observeReminders()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)
    }

    override suspend fun createReminder(
        phoneNumber: String,
        title: String,
        remindAtMillis: Long
    ): SmsResult<AfterCallReminder> = withContext(dispatchers.io) {
        runCatching {
            val entity = AfterCallReminderEntity(
                id = idGenerator.generateId(),
                phoneNumber = phoneNumber,
                title = title,
                remindAtMillis = remindAtMillis,
                createdAtMillis = timeProvider.nowMillis(),
                isTriggered = false
            )
            localDataSource.upsertReminder(entity)
            SmsResult.Success(entity.toDomain())
        }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
    }

    override suspend fun getReminderById(id: String): AfterCallReminder? =
        withContext(dispatchers.io) {
            localDataSource.getReminderById(id)?.toDomain()
        }

    override suspend fun markTriggered(id: String) = withContext(dispatchers.io) {
        localDataSource.markReminderTriggered(id)
    }

    override suspend fun deleteReminder(id: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.deleteReminder(id)
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    private fun AfterCallReminderEntity.toDomain(): AfterCallReminder = AfterCallReminder(
        id = id,
        phoneNumber = phoneNumber,
        title = title,
        remindAtMillis = remindAtMillis,
        createdAtMillis = createdAtMillis,
        isTriggered = isTriggered
    )
}
