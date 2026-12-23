package com.jaydippatel.liveweather.smsModule.data.repository

import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.SmsConstants
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.data.datasource.SmsLocalDataSource
import com.jaydippatel.liveweather.smsModule.data.local.entity.AttachmentEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationParticipantCrossRef
import com.jaydippatel.liveweather.smsModule.data.local.entity.MessageEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.ParticipantEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.SyncCursorEntity
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsErrorMapper
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsMappers.toEntity
import com.jaydippatel.liveweather.smsModule.data.telephony.SmsTelephonyDataSource
import com.jaydippatel.liveweather.smsModule.domain.model.ConversationType
import com.jaydippatel.liveweather.smsModule.domain.model.MessageStatus
import com.jaydippatel.liveweather.smsModule.domain.model.MessageType
import com.jaydippatel.liveweather.smsModule.domain.model.SyncState
import com.jaydippatel.liveweather.smsModule.domain.model.SyncSummary
import com.jaydippatel.liveweather.smsModule.domain.repository.ContactLookupRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.MessageSyncRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MessageSyncRepositoryImpl @Inject constructor(
    private val localDataSource: SmsLocalDataSource,
    private val telephonyDataSource: SmsTelephonyDataSource,
    private val contactLookupRepository: ContactLookupRepository,
    private val timeProvider: TimeProvider,
    private val errorMapper: SmsErrorMapper,
    private val dispatchers: DispatcherProvider
) : MessageSyncRepository {

    private val syncMutex = Mutex()
    private val _syncState = MutableStateFlow<SyncState>(SyncState.Idle)

    override fun observeSyncState(): Flow<SyncState> = _syncState.asStateFlow()

    override suspend fun sync(forceFull: Boolean): SmsResult<SyncSummary> =
        withContext(dispatchers.io) {
            syncMutex.withLock {
                _syncState.value = SyncState.Syncing
                runCatching {
                    val cursor = if (forceFull) {
                        0L
                    } else {
                        localDataSource.getSyncCursor(SmsConstants.SYNC_CURSOR_KEY)
                            ?.cursorToken?.toLongOrNull() ?: 0L
                    }

                    val records = telephonyDataSource.fetchMessagesSince(cursor)
                    var importedCount = 0
                    var updatedCount = 0
                    val messagesToUpsert = mutableListOf<MessageEntity>()
                    val convMap = LinkedHashMap<String, ConversationEntity>()
                    val participantMap = LinkedHashMap<String, ParticipantEntity>()
                    val refs = mutableListOf<ConversationParticipantCrossRef>()

                    for (record in records) {
                        val incomingEntity = record.toEntity()
                        val existingById = localDataSource.getMessageById(incomingEntity.id)?.message
                        if (existingById != null) {
                            // Never overwrite local QUEUED/SENDING/FAILED messages with stale provider rows
                            if (!isProtectedLocalStatus(existingById.status)) {
                                messagesToUpsert.add(incomingEntity)
                                updatedCount += 1
                            }
                        } else {
                            val dup = localDataSource.findDuplicateByContent(
                                conversationId = incomingEntity.conversationId,
                                body = incomingEntity.body,
                                timestampMillis = incomingEntity.createdAtMillis,
                                windowMillis = SmsConstants.DUPLICATE_WINDOW_MILLIS
                            )
                            if (dup != null) {
                                // Reconcile local outgoing message with provider ID if needed
                                if (!isProtectedLocalStatus(dup.status)) {
                                    messagesToUpsert.add(incomingEntity.copy(localId = dup.localId))
                                    updatedCount += 1
                                }
                            } else {
                                messagesToUpsert.add(incomingEntity)
                                importedCount += 1
                            }
                        }

                        val convId = incomingEntity.conversationId
                        val currentConv = convMap[convId]
                        if (currentConv == null || incomingEntity.createdAtMillis >= currentConv.updatedAtMillis) {
                            val existingConv = localDataSource.getConversationById(convId)?.conversation
                            convMap[convId] = ConversationEntity(
                                id = convId,
                                type = existingConv?.type ?: ConversationType.DIRECT.name,
                                title = existingConv?.title ?: incomingEntity.recipientAddress.ifBlank { convId },
                                unreadCount = if (incomingEntity.isIncoming && !incomingEntity.isRead) {
                                    (existingConv?.unreadCount ?: 0) + 1
                                } else {
                                    existingConv?.unreadCount ?: 0
                                },
                                lastMessageId = incomingEntity.id,
                                updatedAtMillis = maxOf(
                                    existingConv?.updatedAtMillis ?: 0L,
                                    incomingEntity.createdAtMillis
                                ),
                                isArchived = existingConv?.isArchived ?: false,
                                isPinned = existingConv?.isPinned ?: false,
                                isMuted = existingConv?.isMuted ?: false,
                                isTrashed = existingConv?.isTrashed ?: false,
                                trashedAtMillis = existingConv?.trashedAtMillis,
                                isPrivate = existingConv?.isPrivate ?: false,
                                draftText = existingConv?.draftText,
                                draftUpdatedAtMillis = existingConv?.draftUpdatedAtMillis
                            )
                        }

                        val address = incomingEntity.recipientAddress
                        if (address.isNotBlank()) {
                            participantMap[address] = ParticipantEntity(
                                id = address,
                                address = address,
                                displayName = null,
                                avatarUri = null,
                                isSelf = false
                            )
                            refs.add(ConversationParticipantCrossRef(convId, address))
                        }
                    }

                    val resolvedParticipants = contactLookupRepository.resolveParticipants(participantMap.keys.toList())
                    val finalParticipants = participantMap.values.map { p ->
                        val resolved = resolvedParticipants[p.address]
                        if (resolved != null) {
                            p.copy(
                                displayName = resolved.displayName,
                                avatarUri = resolved.avatarUri
                            )
                        } else {
                            p
                        }
                    }
                    val finalConversations = convMap.values.map { conv ->
                        val address = conv.title
                        val resolvedName = resolvedParticipants[address]?.displayName
                        if (!resolvedName.isNullOrBlank() && (conv.title == address || isPhoneLike(conv.title))) {
                            conv.copy(title = resolvedName)
                        } else {
                            conv
                        }
                    }

                    localDataSource.upsertMessages(messagesToUpsert, emptyList())
                    localDataSource.upsertConversations(
                        conversations = finalConversations,
                        participants = finalParticipants,
                        refs = refs.distinct()
                    )

                    val now = timeProvider.nowMillis()
                    val maxTimestamp = records.maxOfOrNull { it.timestampMillis } ?: cursor
                    localDataSource.upsertSyncCursor(
                        SyncCursorEntity(
                            key = SmsConstants.SYNC_CURSOR_KEY,
                            cursorToken = maxTimestamp.toString(),
                            lastSyncedAtMillis = now
                        )
                    )

                    val summary = SyncSummary(
                        importedCount = importedCount,
                        updatedCount = updatedCount,
                        syncedAtMillis = now
                    )
                    _syncState.value = SyncState.Completed(summary)
                    SmsResult.Success(summary)
                }.getOrElse { throwable ->
                    val error = errorMapper.map(throwable)
                    _syncState.value = SyncState.Failed(error)
                    SmsResult.Error(error)
                }
            }
        }

    override suspend fun syncMms(forceFull: Boolean): SmsResult<SyncSummary> =
        withContext(dispatchers.io) {
            syncMutex.withLock {
                _syncState.value = SyncState.Syncing
                runCatching {
                    val mmsCursorKey = "telephony_mms_last_sync"
                    val cursor = if (forceFull) {
                        0L
                    } else {
                        localDataSource.getSyncCursor(mmsCursorKey)?.cursorToken?.toLongOrNull() ?: 0L
                    }

                    val records = telephonyDataSource.fetchMmsSince(cursor)
                    var importedCount = 0
                    val messagesToUpsert = mutableListOf<MessageEntity>()
                    val attachmentsToUpsert = mutableListOf<AttachmentEntity>()

                    for (record in records) {
                        val idStr = "mms_${record.providerId}"
                        if (localDataSource.getMessageById(idStr) != null) continue
                        val bodyText = record.parts
                            .filter { it.contentType == "text/plain" }
                            .mapNotNull { it.text }
                            .joinToString("\n")
                        val mediaParts = record.parts.filter { it.contentType != "text/plain" }
                        val firstMime = mediaParts.firstOrNull()?.contentType.orEmpty()
                        val msgType = when {
                            firstMime.startsWith("image/") -> MessageType.IMAGE
                            firstMime.startsWith("video/") -> MessageType.VIDEO
                            firstMime.startsWith("audio/") -> MessageType.AUDIO
                            mediaParts.isNotEmpty() -> MessageType.FILE
                            else -> MessageType.TEXT
                        }
                        val convId = if (record.threadId > 0L) record.threadId.toString() else record.address
                        val status = if (record.isIncoming) {
                            if (record.isRead) MessageStatus.READ else MessageStatus.DELIVERED
                        } else {
                            MessageStatus.SENT
                        }
                        messagesToUpsert.add(
                            MessageEntity(
                                id = idStr,
                                localId = idStr,
                                conversationId = convId,
                                senderId = if (record.isIncoming) record.address else "self",
                                recipientAddress = record.address,
                                body = bodyText,
                                type = msgType.name,
                                status = status.name,
                                attemptCount = 0,
                                lastAttemptAtMillis = null,
                                failureCode = null,
                                createdAtMillis = record.timestampMillis,
                                updatedAtMillis = record.timestampMillis,
                                isRead = record.isRead,
                                isIncoming = record.isIncoming
                            )
                        )
                        mediaParts.forEach { part ->
                            attachmentsToUpsert.add(
                                AttachmentEntity(
                                    id = "mms_part_${part.partId}",
                                    messageId = idStr,
                                    uri = part.contentUri,
                                    mimeType = part.contentType,
                                    fileName = null,
                                    sizeBytes = 0L,
                                    widthPx = null,
                                    heightPx = null,
                                    durationMs = null
                                )
                            )
                        }
                        importedCount += 1
                    }

                    localDataSource.upsertMessages(messagesToUpsert, attachmentsToUpsert)
                    val now = timeProvider.nowMillis()
                    val maxTimestamp = records.maxOfOrNull { it.timestampMillis } ?: cursor
                    localDataSource.upsertSyncCursor(
                        SyncCursorEntity(mmsCursorKey, maxTimestamp.toString(), now)
                    )
                    val summary = SyncSummary(importedCount, 0, now)
                    _syncState.value = SyncState.Completed(summary)
                    SmsResult.Success(summary)
                }.getOrElse { throwable ->
                    val error = errorMapper.map(throwable)
                    _syncState.value = SyncState.Failed(error)
                    SmsResult.Error(error)
                }
            }
        }

    private fun isProtectedLocalStatus(status: String): Boolean {
        return status == MessageStatus.QUEUED.name ||
            status == MessageStatus.SENDING.name ||
            status == MessageStatus.FAILED.name
    }

    private fun isPhoneLike(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return false
        val digits = trimmed.filter { it.isDigit() }
        return digits.length >= 5 && trimmed.all {
            it.isDigit() || it == '+' || it == '-' || it == ' ' || it == '(' || it == ')' || it == '.'
        }
    }
}
