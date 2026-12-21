package com.jaydippatel.liveweather.contactModule.data.repository

import com.jaydippatel.liveweather.contactModule.core.ContactConstants
import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.ContactError
import com.jaydippatel.liveweather.contactModule.core.ContactIdGenerator
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.core.ContactTimeProvider
import com.jaydippatel.liveweather.contactModule.core.ContactValidationFailureReason
import com.jaydippatel.liveweather.contactModule.data.datasource.ContactLocalDataSource
import com.jaydippatel.liveweather.contactModule.data.local.entity.QuickCallResponseEntity
import com.jaydippatel.liveweather.contactModule.data.mapper.ContactErrorMapper
import com.jaydippatel.liveweather.contactModule.domain.model.QuickCallResponse
import com.jaydippatel.liveweather.contactModule.domain.repository.QuickResponseRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuickResponseRepositoryImpl @Inject constructor(
    private val localDataSource: ContactLocalDataSource,
    private val idGenerator: ContactIdGenerator,
    private val timeProvider: ContactTimeProvider,
    private val errorMapper: ContactErrorMapper,
    private val dispatchers: ContactDispatcherProvider
) : QuickResponseRepository {

    override fun observeQuickResponses(): Flow<List<QuickCallResponse>> {
        val defaults = defaultQuickResponses()
        return localDataSource.observeCustomQuickResponses()
            .map { customList ->
                val customMapped = customList
                    .filter { custom -> defaults.none { it.text.equals(custom.text, ignoreCase = true) } }
                    .map {
                        QuickCallResponse(
                            id = it.id,
                            text = it.text,
                            isCustom = true,
                            createdAtMillis = it.createdAtMillis
                        )
                    }
                defaults + customMapped
            }
            .flowOn(dispatchers.io)
    }

    override suspend fun addQuickResponse(text: String): ContactResult<QuickCallResponse> =
        withContext(dispatchers.io) {
            runCatching {
                val trimmed = text.trim()
                if (trimmed.isEmpty()) {
                    return@withContext ContactResult.Error(
                        ContactError.ValidationError(ContactValidationFailureReason.EMPTY_CONTENT)
                    )
                }
                val normalized = trimmed.lowercase()
                val matchesDefault = ContactConstants.DEFAULT_QUICK_RESPONSES.any {
                    it.equals(trimmed, ignoreCase = true)
                }
                if (matchesDefault || localDataSource.existsQuickResponse(normalized)) {
                    return@withContext ContactResult.Error(
                        ContactError.ValidationError(ContactValidationFailureReason.DUPLICATE_ENTRY)
                    )
                }

                val now = timeProvider.nowMillis()
                val entity = QuickCallResponseEntity(
                    id = idGenerator.generateId(),
                    text = trimmed,
                    normalizedText = normalized,
                    createdAtMillis = now
                )
                localDataSource.insertQuickResponse(entity)
                ContactResult.Success(
                    QuickCallResponse(
                        id = entity.id,
                        text = entity.text,
                        isCustom = true,
                        createdAtMillis = entity.createdAtMillis
                    )
                )
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    override suspend fun deleteQuickResponse(id: String): ContactResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                if (id.startsWith(DEFAULT_ID_PREFIX)) {
                    return@withContext ContactResult.Error(
                        ContactError.ValidationError(ContactValidationFailureReason.CANNOT_DELETE_DEFAULT)
                    )
                }
                localDataSource.getQuickResponseById(id)
                    ?: return@withContext ContactResult.Error(ContactError.NotFound)
                localDataSource.deleteQuickResponse(id)
                ContactResult.Success(Unit)
            }.getOrElse { ContactResult.Error(errorMapper.map(it)) }
        }

    private fun defaultQuickResponses(): List<QuickCallResponse> =
        ContactConstants.DEFAULT_QUICK_RESPONSES.mapIndexed { index, text ->
            QuickCallResponse(
                id = "${DEFAULT_ID_PREFIX}$index",
                text = text,
                isCustom = false,
                createdAtMillis = 0L
            )
        }

    private companion object {
        const val DEFAULT_ID_PREFIX = "default_call_quick_"
    }
}
