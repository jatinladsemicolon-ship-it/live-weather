package com.jaydippatel.liveweather.smsModule.data.repository

import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.data.datasource.SmsLocalDataSource
import com.jaydippatel.liveweather.smsModule.data.local.entity.BlockedKeywordEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.BlockedNumberEntity
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsErrorMapper
import com.jaydippatel.liveweather.smsModule.domain.model.BlockedContact
import com.jaydippatel.liveweather.smsModule.domain.model.BlockedKeyword
import com.jaydippatel.liveweather.smsModule.domain.repository.BlockedNumberRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BlockedNumberRepositoryImpl @Inject constructor(
    private val localDataSource: SmsLocalDataSource,
    private val timeProvider: TimeProvider,
    private val errorMapper: SmsErrorMapper,
    private val dispatchers: DispatcherProvider
) : BlockedNumberRepository {

    override fun observeBlockedNumbers(): Flow<List<BlockedContact>> {
        return localDataSource.observeBlockedNumbers()
            .map { list ->
                list.map {
                    BlockedContact(
                        normalizedNumber = it.normalizedNumber,
                        displayNumber = it.displayNumber,
                        contactName = it.contactName,
                        blockedAtMillis = it.blockedAtMillis
                    )
                }
            }
            .flowOn(dispatchers.io)
    }

    override suspend fun isBlocked(address: String): Boolean = withContext(dispatchers.io) {
        val normalized = normalizeNumber(address)
        if (normalized.isEmpty()) return@withContext false
        localDataSource.isBlocked(normalized)
    }

    override suspend fun blockNumber(address: String, contactName: String?): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                val normalized = normalizeNumber(address)
                localDataSource.upsertBlockedNumber(
                    BlockedNumberEntity(
                        normalizedNumber = normalized,
                        displayNumber = address,
                        contactName = contactName,
                        blockedAtMillis = timeProvider.nowMillis()
                    )
                )
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun unblockNumber(address: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.deleteBlockedNumber(normalizeNumber(address))
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override fun observeBlockedKeywords(): Flow<List<BlockedKeyword>> {
        return localDataSource.observeBlockedKeywords()
            .map { list ->
                list.map {
                    BlockedKeyword(
                        normalizedKeyword = it.normalizedKeyword,
                        keyword = it.keyword,
                        createdAtMillis = it.createdAtMillis
                    )
                }
            }
            .flowOn(dispatchers.io)
    }

    override suspend fun isKeywordBlocked(body: String): Boolean = withContext(dispatchers.io) {
        if (body.isBlank()) return@withContext false
        val lowerBody = body.lowercase()
        localDataSource.getAllBlockedKeywords().any { lowerBody.contains(it.normalizedKeyword) }
    }

    override suspend fun addBlockedKeyword(keyword: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                val trimmed = keyword.trim()
                val normalized = trimmed.lowercase()
                localDataSource.upsertBlockedKeyword(
                    BlockedKeywordEntity(
                        normalizedKeyword = normalized,
                        keyword = trimmed,
                        createdAtMillis = timeProvider.nowMillis()
                    )
                )
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun removeBlockedKeyword(keyword: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.deleteBlockedKeyword(keyword.trim().lowercase())
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    private fun normalizeNumber(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return if (digits.length > 10) digits.takeLast(10) else digits.ifEmpty { raw.trim() }
    }
}
