package com.jaydippatel.liveweather.smsModule.data.repository

import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.data.datasource.SmsLocalDataSource
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationWithParticipants
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsErrorMapper
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsMappers.toDomain
import com.jaydippatel.liveweather.smsModule.data.telephony.SmsTelephonyDataSource
import com.jaydippatel.liveweather.smsModule.data.local.entity.BlockedNumberEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.ParticipantEntity
import com.jaydippatel.liveweather.smsModule.domain.model.Conversation
import com.jaydippatel.liveweather.smsModule.domain.model.ConversationType
import com.jaydippatel.liveweather.smsModule.domain.model.Participant
import com.jaydippatel.liveweather.smsModule.domain.repository.ContactLookupRepository
import com.jaydippatel.liveweather.smsModule.domain.repository.ConversationRepository
import com.jaydippatel.liveweather.smsModule.domain.validation.SenderReplyabilityChecker
import com.jaydippatel.liveweather.smsModule.domain.validation.SmsPhoneNormalizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ConversationRepositoryImpl @Inject constructor(
    private val localDataSource: SmsLocalDataSource,
    private val telephonyDataSource: SmsTelephonyDataSource,
    private val contactLookupRepository: ContactLookupRepository,
    private val replyabilityChecker: SenderReplyabilityChecker,
    private val timeProvider: TimeProvider,
    private val errorMapper: SmsErrorMapper,
    private val dispatchers: DispatcherProvider
) : ConversationRepository {

    override fun observeConversations(): Flow<List<Conversation>> =
        combine(
            localDataSource.observeConversations(),
            localDataSource.observeBlockedNumbers()
        ) { conversations, blockedNumbers ->
            val blockedSet = toNormalizedBlockedSet(blockedNumbers)
            if (blockedSet.isEmpty()) {
                conversations
            } else {
                conversations.filterNot { isConversationBlocked(it, blockedSet) }
            }
        }
            .map { list -> mapConversationList(list) }
            .flowOn(dispatchers.io)

    override fun observeArchivedConversations(): Flow<List<Conversation>> =
        combine(
            localDataSource.observeArchivedConversations(),
            localDataSource.observeBlockedNumbers()
        ) { conversations, blockedNumbers ->
            val blockedSet = toNormalizedBlockedSet(blockedNumbers)
            if (blockedSet.isEmpty()) {
                conversations
            } else {
                conversations.filterNot { isConversationBlocked(it, blockedSet) }
            }
        }
            .map { list -> mapConversationList(list) }
            .flowOn(dispatchers.io)

    override fun observeTrashedConversations(): Flow<List<Conversation>> =
        mapConversations(localDataSource.observeTrashedConversations())

    override fun observePrivateConversations(): Flow<List<Conversation>> =
        mapConversations(localDataSource.observePrivateConversations())

    override fun observeBlockedConversations(): Flow<List<Conversation>> =
        combine(
            localDataSource.observeConversations(),
            localDataSource.observeArchivedConversations(),
            localDataSource.observeBlockedNumbers()
        ) { inbox, archived, blockedNumbers ->
            val blockedSet = toNormalizedBlockedSet(blockedNumbers)
            if (blockedSet.isEmpty()) {
                emptyList()
            } else {
                (inbox + archived)
                    .distinctBy { it.conversation.id }
                    .filter { isConversationBlocked(it, blockedSet) }
                    .sortedByDescending { it.conversation.updatedAtMillis }
            }
        }
            .map { list -> mapConversationList(list) }
            .flowOn(dispatchers.io)

    private fun mapConversations(
        source: Flow<List<ConversationWithParticipants>>
    ): Flow<List<Conversation>> = source
        .map { list -> mapConversationList(list) }
        .flowOn(dispatchers.io)

    private suspend fun mapConversationList(
        list: List<ConversationWithParticipants>
    ): List<Conversation> {
        return list.map { item ->
            val lastMsg = item.conversation.lastMessageId
                ?.let { localDataSource.getMessageById(it)?.toDomain() }
            var base = item.toDomain(lastMsg)
            val primaryParticipant = base.participants.firstOrNull { !it.isSelf }
            if (primaryParticipant != null && (primaryParticipant.displayName == null || primaryParticipant.avatarUri == null)) {
                val resolved = contactLookupRepository.resolveParticipant(primaryParticipant.address)
                if (resolved.displayName != null || resolved.avatarUri != null) {
                    val updatedParticipants = base.participants.map { p ->
                        if (p.id == primaryParticipant.id) {
                            p.copy(
                                displayName = resolved.displayName ?: p.displayName,
                                avatarUri = resolved.avatarUri ?: p.avatarUri
                            )
                        } else p
                    }
                    val resolvedTitle = resolved.displayName ?: base.title
                    base = base.copy(
                        title = if (base.title == primaryParticipant.address || isPhoneLike(base.title)) resolvedTitle else base.title,
                        participants = updatedParticipants
                    )
                    saveResolvedParticipantBackground(base.id, resolved)
                }
            }
            val targetAddr = base.participants.firstOrNull { !it.isSelf }?.address
                ?: lastMsg?.recipientAddress
                ?: base.title
            base.copy(canReply = replyabilityChecker.canReply(targetAddr))
        }
    }

    private fun toNormalizedBlockedSet(blockedNumbers: List<BlockedNumberEntity>): Set<String> {
        val result = HashSet<String>(blockedNumbers.size)
        for (entry in blockedNumbers) {
            val normalized = SmsPhoneNormalizer.normalize(entry.normalizedNumber)
            if (normalized.isNotEmpty()) {
                result.add(normalized)
            }
        }
        return result
    }

    private suspend fun isConversationBlocked(
        item: ConversationWithParticipants,
        blockedNormalized: Set<String>
    ): Boolean {
        if (item.conversation.type == ConversationType.GROUP.name ||
            item.conversation.id.startsWith(GROUP_CONVERSATION_PREFIX)
        ) {
            return false
        }
        val nonSelfAddresses = item.participants
            .filterNot { it.isSelf }
            .map { it.address }
        if (nonSelfAddresses.isNotEmpty()) {
            return nonSelfAddresses.any { address ->
                val normalized = SmsPhoneNormalizer.normalize(address)
                normalized.isNotEmpty() && normalized in blockedNormalized
            }
        }
        val fallbackAddress = item.conversation.lastMessageId
            ?.let { localDataSource.getMessageById(it)?.message?.recipientAddress }
            ?: return false
        val normalizedFallback = SmsPhoneNormalizer.normalize(fallbackAddress)
        return normalizedFallback.isNotEmpty() && normalizedFallback in blockedNormalized
    }

    override suspend fun getConversation(conversationId: String): SmsResult<Conversation> =
        withContext(dispatchers.io) {
            runCatching {
                val item = localDataSource.getConversationById(conversationId)
                    ?: return@withContext SmsResult.Error(SmsError.NotFound)
                val lastMsg = item.conversation.lastMessageId
                    ?.let { localDataSource.getMessageById(it)?.toDomain() }
                val base = item.toDomain(lastMsg)
                val targetAddr = base.participants.firstOrNull { !it.isSelf }?.address
                    ?: lastMsg?.recipientAddress
                    ?: base.title
                SmsResult.Success(base.copy(canReply = replyabilityChecker.canReply(targetAddr)))
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun markConversationRead(conversationId: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.markConversationRead(conversationId)
                conversationId.toLongOrNull()?.let { threadId ->
                    runCatching { telephonyDataSource.markThreadRead(threadId) }
                }
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun markConversationUnread(conversationId: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.markConversationUnread(conversationId)
                conversationId.toLongOrNull()?.let { threadId ->
                    runCatching { telephonyDataSource.markThreadUnread(threadId) }
                }
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun setArchived(conversationId: String, archived: Boolean): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.setArchived(conversationId, archived)
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun setPinned(conversationId: String, pinned: Boolean): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.setPinned(conversationId, pinned)
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun setMuted(conversationId: String, muted: Boolean): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.setMuted(conversationId, muted)
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun setPrivate(conversationId: String, isPrivate: Boolean): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.setPrivate(conversationId, isPrivate)
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun setDraft(conversationId: String, draftText: String?): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                val cleanDraft = draftText?.trim()?.takeIf { it.isNotEmpty() }
                val updatedAt = if (cleanDraft != null) timeProvider.nowMillis() else null
                localDataSource.setDraft(conversationId, cleanDraft, updatedAt)
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun purgeTrashedOlderThan(cutoffMillis: Long): SmsResult<Int> =
        withContext(dispatchers.io) {
            runCatching {
                val ids = localDataSource.getTrashedIdsOlderThan(cutoffMillis)
                for (id in ids) {
                    localDataSource.deleteConversation(id)
                    id.toLongOrNull()?.let { threadId ->
                        runCatching { telephonyDataSource.deleteThread(threadId) }
                    }
                }
                SmsResult.Success(ids.size)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun moveToTrash(conversationId: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.setTrashed(conversationId, trashed = true, trashedAtMillis = timeProvider.nowMillis())
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun restoreFromTrash(conversationId: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.setTrashed(conversationId, trashed = false, trashedAtMillis = null)
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun deleteConversation(conversationId: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.deleteConversation(conversationId)
                conversationId.toLongOrNull()?.let { threadId ->
                    runCatching { telephonyDataSource.deleteThread(threadId) }
                }
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    private fun saveResolvedParticipantBackground(
        conversationId: String,
        participant: Participant
    ) {
        CoroutineScope(dispatchers.io).launch {
            runCatching {
                val pEntity = ParticipantEntity(
                    id = participant.id,
                    address = participant.address,
                    displayName = participant.displayName,
                    avatarUri = participant.avatarUri,
                    isSelf = false
                )
                val conv = localDataSource.getConversationById(conversationId)?.conversation
                val updatedConvs = if (conv != null && !participant.displayName.isNullOrBlank() && (conv.title == participant.address || isPhoneLike(conv.title))) {
                    listOf(conv.copy(title = participant.displayName))
                } else emptyList()
                localDataSource.upsertConversations(
                    conversations = updatedConvs,
                    participants = listOf(pEntity),
                    refs = emptyList()
                )
            }
        }
    }

    private fun isPhoneLike(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return false
        val digits = trimmed.filter { it.isDigit() }
        return digits.length >= 5 && trimmed.all {
            it.isDigit() || it == '+' || it == '-' || it == ' ' || it == '(' || it == ')' || it == '.'
        }
    }

    private companion object {
        const val GROUP_CONVERSATION_PREFIX = "group_"
    }
}
