package com.jaydippatel.liveweather.contactModule.data.repository

import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.domain.model.AfterCallSummary
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import com.jaydippatel.liveweather.contactModule.domain.repository.AfterCallRepository
import com.jaydippatel.liveweather.contactModule.domain.repository.CallLogRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AfterCallRepositoryImpl @Inject constructor(
    private val callLogRepository: CallLogRepository
) : AfterCallRepository {

    override suspend fun latestCall(number: String?): ContactResult<AfterCallSummary?> {
        val logs = if (number.isNullOrBlank()) {
            callLogRepository.getCallLogs(limit = 1)
        } else {
            callLogRepository.getCallLogsForNumber(number.trim(), limit = 1)
        }
        return when (logs) {
            is ContactResult.Error -> logs
            is ContactResult.Success -> ContactResult.Success(logs.data.firstOrNull()?.toAfterCall())
        }
    }

    private fun CallLogEntry.toAfterCall(): AfterCallSummary = AfterCallSummary(
        number = number,
        name = name,
        photoUri = photoUri,
        type = type,
        timestampMillis = timestampMillis,
        durationSeconds = durationSeconds
    )
}
