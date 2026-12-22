package com.jaydippatel.liveweather.contactModule.data.repository

import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.data.mapper.ContactErrorMapper
import com.jaydippatel.liveweather.contactModule.data.provider.CallLogProviderDataSource
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import com.jaydippatel.liveweather.contactModule.domain.model.CallType
import com.jaydippatel.liveweather.contactModule.domain.repository.CallLogRepository
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CallLogRepositoryImpl @Inject constructor(
    private val callLogProvider: CallLogProviderDataSource,
    private val errorMapper: ContactErrorMapper,
    private val dispatchers: ContactDispatcherProvider
) : CallLogRepository {

    override suspend fun getCallLogs(limit: Int): ContactResult<List<CallLogEntry>> =
        withContext(dispatchers.io) {
            runCatching {
                ContactResult.Success(callLogProvider.fetchCallLogs(limit))
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun getCallLogsForNumber(
        number: String,
        limit: Int
    ): ContactResult<List<CallLogEntry>> = withContext(dispatchers.io) {
        runCatching {
            ContactResult.Success(callLogProvider.fetchCallLogsForNumber(number, limit))
        }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
    }

    override suspend fun deleteCallLog(callLogId: Long): ContactResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                callLogProvider.deleteCallLog(callLogId)
                ContactResult.Success(Unit)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun clearAllCallLogs(): ContactResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                callLogProvider.clearAllCallLogs()
                ContactResult.Success(Unit)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun markMissedCallsRead(number: String?): ContactResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                callLogProvider.markMissedCallsRead(number)
                ContactResult.Success(Unit)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun insertCallLog(
        number: String,
        type: CallType,
        timestampMillis: Long,
        durationSeconds: Long
    ): ContactResult<Unit> = withContext(dispatchers.io) {
        runCatching {
            callLogProvider.insertCallLog(number, type, timestampMillis, durationSeconds)
            ContactResult.Success(Unit)
        }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
    }

    override suspend fun hasRecentCallLog(
        number: String,
        aroundTimestampMillis: Long,
        windowMillis: Long
    ): Boolean = withContext(dispatchers.io) {
        runCatching {
            callLogProvider.hasRecentCallLog(number, aroundTimestampMillis, windowMillis)
        }.getOrDefault(false)
    }
}
