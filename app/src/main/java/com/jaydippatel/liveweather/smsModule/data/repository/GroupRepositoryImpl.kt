package com.jaydippatel.liveweather.smsModule.data.repository

import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.IdGenerator
import com.jaydippatel.liveweather.smsModule.core.SmsError
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.core.ValidationFailureReason
import com.jaydippatel.liveweather.smsModule.data.datasource.SmsLocalDataSource
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.GroupEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.GroupMemberEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.GroupWithMembers
import com.jaydippatel.liveweather.smsModule.data.local.entity.MessageEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.MessageWithAttachments
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsErrorMapper
import com.jaydippatel.liveweather.smsModule.data.mapper.SmsMappers.toDomain
import com.jaydippatel.liveweather.smsModule.data.telephony.SmsTelephonyDataSource
import com.jaydippatel.liveweather.smsModule.domain.model.ConversationType
import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.model.MessageStatus
import com.jaydippatel.liveweather.smsModule.domain.model.MessageType
import com.jaydippatel.liveweather.smsModule.domain.model.SmsGroup
import com.jaydippatel.liveweather.smsModule.domain.model.SmsGroupMember
import com.jaydippatel.liveweather.smsModule.domain.repository.GroupRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GroupRepositoryImpl @Inject constructor(
    private val localDataSource: SmsLocalDataSource,
    private val telephonyDataSource: SmsTelephonyDataSource,
    private val idGenerator: IdGenerator,
    private val timeProvider: TimeProvider,
    private val errorMapper: SmsErrorMapper,
    private val dispatchers: DispatcherProvider
) : GroupRepository {

    override fun observeGroups(): Flow<List<SmsGroup>> {
        return localDataSource.observeGroups()
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)
    }

    override suspend fun getGroup(groupId: String): SmsResult<SmsGroup> =
        withContext(dispatchers.io) {
            runCatching {
                val found = localDataSource.getGroupById(groupId)
                    ?: return@withContext SmsResult.Error(SmsError.NotFound)
                SmsResult.Success(found.toDomain())
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun createGroup(
        name: String,
        members: List<SmsGroupMember>
    ): SmsResult<SmsGroup> = withContext(dispatchers.io) {
        runCatching {
            val groupId = idGenerator.generateId()
            val now = timeProvider.nowMillis()
            val groupEntity = GroupEntity(
                id = groupId,
                name = name,
                avatarUri = null,
                createdAtMillis = now
            )
            val memberEntities = members.map { member ->
                GroupMemberEntity(
                    id = member.id.ifBlank { idGenerator.generateId() },
                    groupId = groupId,
                    displayName = member.displayName,
                    phoneNumber = member.phoneNumber,
                    avatarUri = member.avatarUri
                )
            }
            localDataSource.upsertGroup(groupEntity, memberEntities)
            SmsResult.Success(GroupWithMembers(groupEntity, memberEntities).toDomain())
        }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
    }

    override suspend fun renameGroup(groupId: String, newName: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.renameGroup(groupId, newName)
                val conversationId = "group_$groupId"
                val existing = localDataSource.getConversationById(conversationId)?.conversation
                if (existing != null) {
                    localDataSource.upsertConversations(
                        conversations = listOf(existing.copy(title = newName)),
                        participants = emptyList(),
                        refs = emptyList()
                    )
                }
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun addGroupMembers(
        groupId: String,
        members: List<SmsGroupMember>
    ): SmsResult<Unit> = withContext(dispatchers.io) {
        runCatching {
            val existing = localDataSource.getGroupById(groupId)
                ?: return@withContext SmsResult.Error(SmsError.NotFound)
            val fresh = members.filter { member ->
                member.phoneNumber.isNotBlank() &&
                    existing.members.none { samePhone(digits(it.phoneNumber), digits(member.phoneNumber)) }
            }
            if (fresh.isEmpty()) {
                return@withContext SmsResult.Error(
                    SmsError.ValidationError(ValidationFailureReason.DUPLICATE_ENTRY)
                )
            }
            val memberEntities = fresh.map { member ->
                GroupMemberEntity(
                    id = member.id.ifBlank { idGenerator.generateId() },
                    groupId = groupId,
                    displayName = member.displayName,
                    phoneNumber = member.phoneNumber,
                    avatarUri = member.avatarUri
                )
            }
            localDataSource.addGroupMembers(memberEntities)
            SmsResult.Success(Unit)
        }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
    }

    override suspend fun removeGroupMember(groupId: String, memberId: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.removeGroupMember(groupId, memberId)
                val remaining = localDataSource.getGroupById(groupId)?.members.orEmpty()
                if (remaining.isEmpty()) {
                    return@withContext deleteGroup(groupId)
                }
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    override suspend fun deleteGroup(groupId: String): SmsResult<Unit> =
        withContext(dispatchers.io) {
            runCatching {
                localDataSource.deleteConversation("group_$groupId")
                localDataSource.deleteGroup(groupId)
                SmsResult.Success(Unit)
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    private fun digits(raw: String): String = raw.filter { it.isDigit() }

    private fun samePhone(left: String, right: String): Boolean {
        if (left.isEmpty() || right.isEmpty()) return false
        val leftTail = if (left.length > 10) left.takeLast(10) else left
        val rightTail = if (right.length > 10) right.takeLast(10) else right
        return leftTail.isNotEmpty() && leftTail == rightTail
    }

    override suspend fun sendGroupMessage(groupId: String, body: String): SmsResult<Message> =
        withContext(dispatchers.io) {
            runCatching {
                val group = localDataSource.getGroupById(groupId)
                    ?: return@withContext SmsResult.Error(SmsError.NotFound)

                var anySent = false
                var lastFailure: Throwable? = null
                for (member in group.members) {
                    runCatching {
                        telephonyDataSource.sendSms(member.phoneNumber, body, null)
                    }.onSuccess {
                        anySent = true
                    }.onFailure {
                        lastFailure = it
                    }
                }

                if (!anySent && lastFailure != null) {
                    return@withContext SmsResult.Error(errorMapper.map(lastFailure!!))
                }

                val now = timeProvider.nowMillis()
                val msgId = idGenerator.generateId()
                val conversationId = "group_$groupId"
                val messageEntity = MessageEntity(
                    id = msgId,
                    localId = msgId,
                    conversationId = conversationId,
                    senderId = "self",
                    recipientAddress = group.members.joinToString(",") { it.phoneNumber },
                    body = body,
                    type = MessageType.TEXT.name,
                    status = MessageStatus.SENT.name,
                    attemptCount = 1,
                    lastAttemptAtMillis = now,
                    failureCode = null,
                    createdAtMillis = now,
                    updatedAtMillis = now,
                    isRead = true,
                    isIncoming = false
                )
                localDataSource.upsertMessages(listOf(messageEntity), emptyList())
                localDataSource.upsertConversations(
                    conversations = listOf(
                        ConversationEntity(
                            id = conversationId,
                            type = ConversationType.GROUP.name,
                            title = group.group.name,
                            unreadCount = 0,
                            lastMessageId = msgId,
                            updatedAtMillis = now
                        )
                    ),
                    participants = emptyList(),
                    refs = emptyList()
                )
                SmsResult.Success(MessageWithAttachments(messageEntity, emptyList()).toDomain())
            }.getOrElse { SmsResult.Error(errorMapper.map(it)) }
        }

    private fun GroupWithMembers.toDomain(): SmsGroup = SmsGroup(
        id = group.id,
        name = group.name,
        avatarUri = group.avatarUri,
        createdAtMillis = group.createdAtMillis,
        members = members.map {
            SmsGroupMember(
                id = it.id,
                groupId = it.groupId,
                displayName = it.displayName,
                phoneNumber = it.phoneNumber,
                avatarUri = it.avatarUri
            )
        }
    )
}
