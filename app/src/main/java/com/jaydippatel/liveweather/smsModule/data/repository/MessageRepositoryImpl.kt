package com.jaydippatel.liveweather.smsModule.data.repository

import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.IdGenerator
import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.data.datasource.SmsLocalDataSource
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationParticipantCrossRef
import com.jaydippatel.liveweather.smsModule.data.local.entity.MessageEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.MessageWithAttachments
import com.jaydippatel.liveweather.smsModule.data.local.entity.ParticipantEntity
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsErrorMapper
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsMappers.toDomain
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsMappers.toEntity
import com.jaydippatel.liveweather.smsModule.data.telephony.SmsTelephonyDataSource
import com.jaydippatel.liveweather.smsModule.domain.model.Attachment
import com.jaydippatel.liveweather.smsModule.domain.model.ConversationType
import com.jaydippatel.liveweather.smsModule.domain.model.DeliveryState
import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.model.MessageStatus
import com.jaydippatel.liveweather.smsModule.domain.model.MessageType
import com.jaydippatel.liveweather.smsModule.domain.repository.ContactLookupRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.IncomingSmsResult
import com.jaydippatel.liveweather.smsModule.domain.repository.MessageRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MessageRepositoryImpl @Inject constructor(
    private val localDataSource: SmsLocalDataSource,
    private val telephonyDataSource: SmsTelephonyDataSource,
    private val contactLookupRepository: ContactLookupRepository,
    private val idGenerator: IdGenerator,
    private val timeProvider: TimeProvider,
    private val errorMapper: SmsErrorMapper,
    private val dispatchers: DispatcherProvider
) : MessageRepository {

    override fun observeMessages(conversationId: String, limit: Int): Flow<List<Message>> {
        return localDataSource.observeMessages(conversationId, limit)
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)
    }

    override fun observeStarredMessages(): Flow<List<Message>> {
        return localDataSource.observeStarredMessages()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)
    }

    override suspend fun searchMessages(query: String, limit: Int): SmsResult<List<Message>> =
        withContext(dispatchers.io) {
            runCatching {
                val results = localDataSource.searchMessages(query, limit).map { it.toDomain() }
                SmsResult.Success(results)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun setStarred(messageId: String, starred: Boolean): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.setStarred(messageId, starred)
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun deleteMessages(messageIds: List<String>): SmsResult<Unit> =
        withContext(dispatchers.io) {
            val cleanIds = messageIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            if (cleanIds.isEmpty()) return@withContext SmsResult.Success(Unit)
            runCatching {
                localDataSource.deleteMessages(cleanIds)
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun loadOlderMessages(
        conversationId: String,
        beforeTimestampMillis: Long,
        limit: Int
    ): SmsResult<List<Message>> = withContext(dispatchers.io) {
        runCatching {
            val cached = localDataSource.loadOlderMessages(
                conversationId = conversationId,
                beforeTimestampMillis = beforeTimestampMillis,
                limit = limit
            )
            if (cached.isNotEmpty()) {
                return@withContext SmsResult.Success(cached.map { it.toDomain() })
            }

            val threadId = conversationId.toLongOrNull()
                ?: return@withContext SmsResult.Success(emptyList())

            val fetched = telephonyDataSource.fetchOlderMessages(
                threadId = threadId,
                beforeTimestampMillis = beforeTimestampMillis,
                limit = limit
            )
            if (fetched.isEmpty()) {
                return@withContext SmsResult.Success(emptyList())
            }

            val entities = fetched.map { it.toEntity() }
            localDataSource.upsertMessages(entities, emptyList())
            val reloaded = localDataSource.loadOlderMessages(
                conversationId = conversationId,
                beforeTimestampMillis = beforeTimestampMillis,
                limit = limit
            )
            SmsResult.Success(reloaded.map { it.toDomain() })
        }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
    }

    override suspend fun getMessageById(messageId: String): SmsResult<Message> =
        withContext(dispatchers.io) {
            runCatching {
                val found = localDataSource.getMessageById(messageId)
                    ?: return@withContext SmsResult.Error(SmsError.NotFound)
                SmsResult.Success(found.toDomain())
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun createOutgoingMessage(
        conversationId: String,
        recipientAddress: String,
        body: String,
        type: MessageType,
        attachments: List<Attachment>
    ): SmsResult<Message> = withContext(dispatchers.io) {
        runCatching {
            val now = timeProvider.nowMillis()
            val localId = idGenerator.generateId()
            val messageEntity = MessageEntity(
                id = localId,
                localId = localId,
                conversationId = conversationId,
                senderId = SELF_PARTICIPANT_ID,
                recipientAddress = recipientAddress,
                body = body,
                type = type.name,
                status = MessageStatus.QUEUED.name,
                attemptCount = 0,
                lastAttemptAtMillis = null,
                failureCode = null,
                createdAtMillis = now,
                updatedAtMillis = now,
                isRead = true,
                isIncoming = false
            )
            val attachmentEntities = attachments.map { it.toEntity(localId) }
            localDataSource.upsertMessages(listOf(messageEntity), attachmentEntities)

            val participant = contactLookupRepository.resolveParticipant(recipientAddress)
            val existingConv = localDataSource.getConversationById(conversationId)?.conversation
            val convTitle = existingConv?.title?.takeIf { it.isNotBlank() && it != recipientAddress }
                ?: participant.displayName
                ?: recipientAddress
            val conversationEntity = existingConv?.copy(
                title = convTitle,
                lastMessageId = localId,
                updatedAtMillis = now,
                draftText = null,
                draftUpdatedAtMillis = null
            ) ?: ConversationEntity(
                id = conversationId,
                type = ConversationType.DIRECT.name,
                title = convTitle,
                unreadCount = 0,
                lastMessageId = localId,
                updatedAtMillis = now
            )
            val participantEntity = ParticipantEntity(
                id = recipientAddress,
                address = recipientAddress,
                displayName = participant.displayName,
                avatarUri = participant.avatarUri,
                isSelf = false
            )
            val ref = ConversationParticipantCrossRef(
                conversationId = conversationId,
                participantId = recipientAddress
            )
            localDataSource.upsertConversations(
                conversations = listOf(conversationEntity),
                participants = listOf(participantEntity),
                refs = listOf(ref)
            )

            val domain = MessageWithAttachments(messageEntity, attachmentEntities).toDomain()
            SmsResult.Success(domain)
        }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
    }

    override suspend fun saveIncomingMessage(
        conversationId: String,
        senderAddress: String,
        body: String,
        timestampMillis: Long,
        persistToSystemProvider: Boolean
    ): SmsResult<IncomingSmsResult> = withContext(dispatchers.io) {
        runCatching {
            val threadId = conversationId.toLongOrNull()
            val providerId = if (persistToSystemProvider) {
                runCatching {
                    telephonyDataSource.insertInboxSms(senderAddress, body, timestampMillis, threadId)
                }.getOrDefault(0L)
            } else {
                0L
            }

            val messageId = if (providerId > 0L) {
                "sms_$providerId"
            } else {
                "sms_in_${timestampMillis}_${senderAddress.hashCode()}"
            }
            val messageEntity = MessageEntity(
                id = messageId,
                localId = messageId,
                conversationId = conversationId,
                senderId = senderAddress,
                recipientAddress = senderAddress,
                body = body,
                type = MessageType.TEXT.name,
                status = MessageStatus.DELIVERED.name,
                attemptCount = 0,
                lastAttemptAtMillis = null,
                failureCode = null,
                createdAtMillis = timestampMillis,
                updatedAtMillis = timestampMillis,
                isRead = false,
                isIncoming = true
            )
            localDataSource.upsertMessages(listOf(messageEntity), emptyList())

            val participant = contactLookupRepository.resolveParticipant(senderAddress)
            val existingConv = localDataSource.getConversationById(conversationId)?.conversation
            val convEntity = ConversationEntity(
                id = conversationId,
                type = existingConv?.type ?: ConversationType.DIRECT.name,
                title = existingConv?.title ?: (participant.displayName ?: senderAddress),
                unreadCount = (existingConv?.unreadCount ?: 0) + 1,
                lastMessageId = messageId,
                updatedAtMillis = maxOf(existingConv?.updatedAtMillis ?: 0L, timestampMillis),
                isArchived = false,
                isPinned = existingConv?.isPinned ?: false,
                isMuted = existingConv?.isMuted ?: false,
                isTrashed = existingConv?.isTrashed ?: false,
                trashedAtMillis = existingConv?.trashedAtMillis,
                isPrivate = existingConv?.isPrivate ?: false,
                draftText = existingConv?.draftText,
                draftUpdatedAtMillis = existingConv?.draftUpdatedAtMillis
            )
            localDataSource.upsertConversations(
                conversations = listOf(convEntity),
                participants = listOf(
                    ParticipantEntity(
                        id = participant.id,
                        address = participant.address,
                        displayName = participant.displayName,
                        avatarUri = participant.avatarUri
                    )
                ),
                refs = listOf(ConversationParticipantCrossRef(conversationId, participant.id))
            )

            val domainMsg = MessageWithAttachments(messageEntity, emptyList()).toDomain()
            SmsResult.Success(
                IncomingSmsResult(
                    conversationId = conversationId,
                    message = domainMsg,
                    senderDisplayName = participant.displayName,
                    isConversationMuted = existingConv?.isMuted == true
                )
            )
        }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
    }

    override suspend fun updateDeliveryState(
        messageId: String,
        status: MessageStatus,
        deliveryState: DeliveryState
    ): SmsResult<Unit> = withContext(dispatchers.io) {
        runCatching {
            localDataSource.updateDeliveryState(
                messageId = messageId,
                status = status.name,
                attemptCount = deliveryState.attemptCount,
                lastAttemptAtMillis = deliveryState.lastAttemptAtMillis,
                failureCode = deliveryState.failureReason?.toString(),
                updatedAtMillis = timeProvider.nowMillis()
            )
            SmsResult.Success(Unit)
        }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
    }

    private companion object {
        const val SELF_PARTICIPANT_ID = "self"
    }
}
