package com.jaydippatel.liveweather.smsModule.data.repository

import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.IdGenerator
import com.jaydippatel.liveweather.smsModule.core.SmsConstants
import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.core.ValidationFailureReason
import com.jaydippatel.liveweather.smsModule.data.datasource.SmsLocalDataSource
import com.jaydippatel.liveweather.smsModule.data.local.entity.QuickMessageEntity
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsErrorMapper
import com.jaydippatel.liveweather.smsModule.domain.model.QuickMessage
import com.jaydippatel.liveweather.smsModule.domain.repository.QuickMessageRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuickMessageRepositoryImpl @Inject constructor(
    private val localDataSource: SmsLocalDataSource,
    private val idGenerator: IdGenerator,
    private val timeProvider: TimeProvider,
    private val errorMapper: SmsErrorMapper,
    private val dispatchers: DispatcherProvider
) : QuickMessageRepository {

    override fun observeQuickMessages(): Flow<List<QuickMessage>> {
        val defaults = defaultQuickMessages()
        return localDataSource.observeCustomQuickMessages()
            .map { customList ->
                val customMapped = customList
                    .filter { custom ->
                        defaults.none { it.text.equals(custom.text, ignoreCase = true) }
                    }
                    .map { entity ->
                        QuickMessage(
                            id = entity.id,
                            text = entity.text,
                            isCustom = true,
                            createdAtMillis = entity.createdAtMillis
                        )
                    }
                defaults + customMapped
            }
            .flowOn(dispatchers.io)
    }

    override suspend fun addQuickMessage(text: String): SmsResult<QuickMessage> =
        withContext(dispatchers.io) {
            runCatching {
                val trimmed = text.trim()
                if (trimmed.isEmpty()) {
                    return@withContext SmsResult.Error(
                        SmsError.ValidationError(ValidationFailureReason.EMPTY_CONTENT)
                    )
                }
                val normalized = trimmed.lowercase()
                val matchesDefault = SmsConstants.DEFAULT_QUICK_MESSAGES.any {
                    it.equals(trimmed, ignoreCase = true)
                }
                if (matchesDefault || localDataSource.existsQuickMessage(normalized)) {
                    return@withContext SmsResult.Error(
                        SmsError.ValidationError(ValidationFailureReason.DUPLICATE_ENTRY)
                    )
                }

                val now = timeProvider.nowMillis()
                val entity = QuickMessageEntity(
                    id = idGenerator.generateId(),
                    text = trimmed,
                    normalizedText = normalized,
                    createdAtMillis = now
                )
                localDataSource.insertQuickMessage(entity)
                SmsResult.Success(
                    QuickMessage(
                        id = entity.id,
                        text = entity.text,
                        isCustom = true,
                        createdAtMillis = entity.createdAtMillis
                    )
                )
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun deleteQuickMessage(id: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                if (id.startsWith(DEFAULT_ID_PREFIX)) {
                    return@withContext SmsResult.Error(
                        SmsError.ValidationError(ValidationFailureReason.CANNOT_DELETE_DEFAULT)
                    )
                }
                localDataSource.getQuickMessageById(id)
                    ?: return@withContext SmsResult.Error(SmsError.NotFound)
                localDataSource.deleteQuickMessage(id)
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    private fun defaultQuickMessages(): List<QuickMessage> =
        SmsConstants.DEFAULT_QUICK_MESSAGES.mapIndexed { index, text ->
            QuickMessage(
                id = "${DEFAULT_ID_PREFIX}$index",
                text = text,
                isCustom = false,
                createdAtMillis = 0L
            )
        }

    private companion object {
        const val DEFAULT_ID_PREFIX = "default_quick_"
    }
}
