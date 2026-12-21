package com.jaydippatel.liveweather.smsModule.data.datasource

import com.jaydippatel.liveweather.smsModule.data.local.dao.AfterCallReminderDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.BlockedKeywordDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.BlockedNumberDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.ConversationDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.GroupDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.MessageDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.PrivateVaultDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.QuickMessageDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.ScheduledMessageDao
import com.jaydippatel.liveweather.smsModule.data.local.dao.SyncCursorDao
import com.jaydippatel.liveweather.smsModule.data.local.entity.AfterCallReminderEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.AttachmentEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.BlockedKeywordEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.BlockedNumberEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationParticipantCrossRef
import com.jaydippatel.liveweather.smsModule.data.local.entity.ConversationWithParticipants
import com.jaydippatel.liveweather.smsModule.data.local.entity.GroupEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.GroupMemberEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.GroupWithMembers
import com.jaydippatel.liveweather.smsModule.data.local.entity.MessageEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.MessageWithAttachments
import com.jaydippatel.liveweather.smsModule.data.local.entity.ParticipantEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.PrivateVaultConfigEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.QuickMessageEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.ScheduledMessageEntity
import com.jaydippatel.liveweather.smsModule.data.local.entity.SyncCursorEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

interface SmsLocalDataSource {
    fun observeConversations(): Flow<List<ConversationWithParticipants>>
    fun observeArchivedConversations(): Flow<List<ConversationWithParticipants>>
    fun observeTrashedConversations(): Flow<List<ConversationWithParticipants>>
    fun observePrivateConversations(): Flow<List<ConversationWithParticipants>>
    suspend fun getConversationById(conversationId: String): ConversationWithParticipants?
    suspend fun upsertConversations(
        conversations: List<ConversationEntity>,
        participants: List<ParticipantEntity>,
        refs: List<ConversationParticipantCrossRef>
    )
    suspend fun markConversationRead(conversationId: String)
    suspend fun markConversationUnread(conversationId: String)
    suspend fun setArchived(conversationId: String, archived: Boolean)
    suspend fun setPinned(conversationId: String, pinned: Boolean)
    suspend fun setMuted(conversationId: String, muted: Boolean)
    suspend fun setTrashed(conversationId: String, trashed: Boolean, trashedAtMillis: Long?)
    suspend fun setPrivate(conversationId: String, isPrivate: Boolean)
    suspend fun getTrashedIdsOlderThan(cutoffMillis: Long): List<String>
    suspend fun deleteConversation(conversationId: String)

    fun observeMessages(conversationId: String, limit: Int): Flow<List<MessageWithAttachments>>
    fun observeStarredMessages(): Flow<List<MessageWithAttachments>>
    suspend fun searchMessages(query: String, limit: Int): List<MessageWithAttachments>
    suspend fun setStarred(messageId: String, starred: Boolean)
    suspend fun loadOlderMessages(
        conversationId: String,
        beforeTimestampMillis: Long,
        limit: Int
    ): List<MessageWithAttachments>
    suspend fun getMessageById(messageId: String): MessageWithAttachments?
    suspend fun getMessagesByStatus(statuses: List<String>): List<MessageWithAttachments>
    suspend fun findDuplicateByContent(
        conversationId: String,
        body: String,
        timestampMillis: Long,
        windowMillis: Long
    ): MessageEntity?
    suspend fun upsertMessages(messages: List<MessageEntity>, attachments: List<AttachmentEntity>)
    suspend fun updateDeliveryState(
        messageId: String,
        status: String,
        attemptCount: Int,
        lastAttemptAtMillis: Long?,
        failureCode: String?,
        updatedAtMillis: Long
    )

    suspend fun getSyncCursor(key: String): SyncCursorEntity?
    suspend fun upsertSyncCursor(cursor: SyncCursorEntity)

    fun observeBlockedNumbers(): Flow<List<BlockedNumberEntity>>
    suspend fun isBlocked(normalizedNumber: String): Boolean
    suspend fun upsertBlockedNumber(entity: BlockedNumberEntity)
    suspend fun deleteBlockedNumber(normalizedNumber: String)

    fun observeScheduledMessages(): Flow<List<ScheduledMessageEntity>>
    suspend fun listPendingScheduledMessages(): List<ScheduledMessageEntity>
    suspend fun getDueScheduledMessages(nowMillis: Long): List<ScheduledMessageEntity>
    suspend fun getScheduledMessageById(id: String): ScheduledMessageEntity?
    suspend fun upsertScheduledMessage(entity: ScheduledMessageEntity)
    suspend fun markScheduledDispatched(id: String)
    suspend fun deleteScheduledMessage(id: String)

    fun observeCustomQuickMessages(): Flow<List<QuickMessageEntity>>
    suspend fun getQuickMessageById(id: String): QuickMessageEntity?
    suspend fun existsQuickMessage(normalizedText: String): Boolean
    suspend fun insertQuickMessage(entity: QuickMessageEntity)
    suspend fun deleteQuickMessage(id: String)

    fun observeBlockedKeywords(): Flow<List<BlockedKeywordEntity>>
    suspend fun getAllBlockedKeywords(): List<BlockedKeywordEntity>
    suspend fun upsertBlockedKeyword(entity: BlockedKeywordEntity)
    suspend fun deleteBlockedKeyword(normalizedKeyword: String)

    fun observeGroups(): Flow<List<GroupWithMembers>>
    suspend fun getGroupById(groupId: String): GroupWithMembers?
    suspend fun upsertGroup(group: GroupEntity, members: List<GroupMemberEntity>)
    suspend fun renameGroup(groupId: String, newName: String)
    suspend fun addGroupMembers(members: List<GroupMemberEntity>)
    suspend fun removeGroupMember(groupId: String, memberId: String)
    suspend fun deleteGroup(groupId: String)

    fun observeVaultConfig(): Flow<PrivateVaultConfigEntity?>
    suspend fun getVaultConfig(): PrivateVaultConfigEntity?
    suspend fun upsertVaultConfig(config: PrivateVaultConfigEntity)

    fun observeReminders(): Flow<List<AfterCallReminderEntity>>
    suspend fun getReminderById(id: String): AfterCallReminderEntity?
    suspend fun upsertReminder(entity: AfterCallReminderEntity)
    suspend fun markReminderTriggered(id: String)
    suspend fun deleteReminder(id: String)
}

@Singleton
class RoomSmsLocalDataSource @Inject constructor(
    private val conversationDao: ConversationDao,
    private val messageDao: MessageDao,
    private val syncCursorDao: SyncCursorDao,
    private val blockedNumberDao: BlockedNumberDao,
    private val scheduledMessageDao: ScheduledMessageDao,
    private val quickMessageDao: QuickMessageDao,
    private val blockedKeywordDao: BlockedKeywordDao,
    private val groupDao: GroupDao,
    private val privateVaultDao: PrivateVaultDao,
    private val afterCallReminderDao: AfterCallReminderDao
) : SmsLocalDataSource {

    override fun observeConversations(): Flow<List<ConversationWithParticipants>> =
        conversationDao.observeConversations()

    override fun observeArchivedConversations(): Flow<List<ConversationWithParticipants>> =
        conversationDao.observeArchivedConversations()

    override fun observeTrashedConversations(): Flow<List<ConversationWithParticipants>> =
        conversationDao.observeTrashedConversations()

    override fun observePrivateConversations(): Flow<List<ConversationWithParticipants>> =
        conversationDao.observePrivateConversations()

    override suspend fun getConversationById(conversationId: String): ConversationWithParticipants? =
        conversationDao.getConversationById(conversationId)

    override suspend fun upsertConversations(
        conversations: List<ConversationEntity>,
        participants: List<ParticipantEntity>,
        refs: List<ConversationParticipantCrossRef>
    ) {
        if (participants.isNotEmpty()) conversationDao.upsertParticipants(participants)
        if (conversations.isNotEmpty()) conversationDao.upsertConversations(conversations)
        if (refs.isNotEmpty()) conversationDao.upsertConversationParticipants(refs)
    }

    override suspend fun markConversationRead(conversationId: String) {
        conversationDao.clearUnreadCount(conversationId)
        messageDao.markConversationMessagesRead(conversationId)
    }

    override suspend fun markConversationUnread(conversationId: String) {
        conversationDao.markUnread(conversationId)
        messageDao.markLatestIncomingMessageUnread(conversationId)
    }

    override suspend fun setArchived(conversationId: String, archived: Boolean) =
        conversationDao.setArchived(conversationId, archived)

    override suspend fun setPinned(conversationId: String, pinned: Boolean) =
        conversationDao.setPinned(conversationId, pinned)

    override suspend fun setMuted(conversationId: String, muted: Boolean) =
        conversationDao.setMuted(conversationId, muted)

    override suspend fun setTrashed(conversationId: String, trashed: Boolean, trashedAtMillis: Long?) =
        conversationDao.setTrashed(conversationId, trashed, trashedAtMillis)

    override suspend fun setPrivate(conversationId: String, isPrivate: Boolean) =
        conversationDao.setPrivate(conversationId, isPrivate)

    override suspend fun getTrashedIdsOlderThan(cutoffMillis: Long): List<String> =
        conversationDao.getTrashedIdsOlderThan(cutoffMillis)

    override suspend fun deleteConversation(conversationId: String) {
        messageDao.deleteByConversationId(conversationId)
        conversationDao.deleteConversationRefs(conversationId)
        conversationDao.deleteConversationById(conversationId)
    }

    override fun observeMessages(conversationId: String, limit: Int): Flow<List<MessageWithAttachments>> =
        messageDao.observeMessages(conversationId, limit)

    override fun observeStarredMessages(): Flow<List<MessageWithAttachments>> =
        messageDao.observeStarredMessages()

    override suspend fun searchMessages(query: String, limit: Int): List<MessageWithAttachments> =
        messageDao.searchMessages(query, limit)

    override suspend fun setStarred(messageId: String, starred: Boolean) =
        messageDao.setStarred(messageId, starred)

    override suspend fun loadOlderMessages(
        conversationId: String,
        beforeTimestampMillis: Long,
        limit: Int
    ): List<MessageWithAttachments> =
        messageDao.loadOlderMessages(conversationId, beforeTimestampMillis, limit)

    override suspend fun getMessageById(messageId: String): MessageWithAttachments? =
        messageDao.getMessageById(messageId)

    override suspend fun getMessagesByStatus(statuses: List<String>): List<MessageWithAttachments> =
        messageDao.getMessagesByStatus(statuses)

    override suspend fun findDuplicateByContent(
        conversationId: String,
        body: String,
        timestampMillis: Long,
        windowMillis: Long
    ): MessageEntity? =
        messageDao.findDuplicateByContent(conversationId, body, timestampMillis, windowMillis)

    override suspend fun upsertMessages(
        messages: List<MessageEntity>,
        attachments: List<AttachmentEntity>
    ) {
        if (messages.isNotEmpty()) messageDao.upsertMessages(messages)
        if (attachments.isNotEmpty()) messageDao.upsertAttachments(attachments)
    }

    override suspend fun updateDeliveryState(
        messageId: String,
        status: String,
        attemptCount: Int,
        lastAttemptAtMillis: Long?,
        failureCode: String?,
        updatedAtMillis: Long
    ) {
        messageDao.updateDeliveryState(
            messageId = messageId,
            status = status,
            attemptCount = attemptCount,
            lastAttemptAtMillis = lastAttemptAtMillis,
            failureCode = failureCode,
            updatedAtMillis = updatedAtMillis
        )
    }

    override suspend fun getSyncCursor(key: String): SyncCursorEntity? =
        syncCursorDao.getCursor(key)

    override suspend fun upsertSyncCursor(cursor: SyncCursorEntity) {
        syncCursorDao.upsertCursor(cursor)
    }

    override fun observeBlockedNumbers(): Flow<List<BlockedNumberEntity>> =
        blockedNumberDao.observeBlockedNumbers()

    override suspend fun isBlocked(normalizedNumber: String): Boolean =
        blockedNumberDao.isBlocked(normalizedNumber)

    override suspend fun upsertBlockedNumber(entity: BlockedNumberEntity) =
        blockedNumberDao.upsert(entity)

    override suspend fun deleteBlockedNumber(normalizedNumber: String) =
        blockedNumberDao.delete(normalizedNumber)

    override fun observeScheduledMessages(): Flow<List<ScheduledMessageEntity>> =
        scheduledMessageDao.observeScheduledMessages()

    override suspend fun listPendingScheduledMessages(): List<ScheduledMessageEntity> =
        scheduledMessageDao.listPending()

    override suspend fun getDueScheduledMessages(nowMillis: Long): List<ScheduledMessageEntity> =
        scheduledMessageDao.getDueMessages(nowMillis)

    override suspend fun getScheduledMessageById(id: String): ScheduledMessageEntity? =
        scheduledMessageDao.getById(id)

    override suspend fun upsertScheduledMessage(entity: ScheduledMessageEntity) =
        scheduledMessageDao.upsert(entity)

    override suspend fun markScheduledDispatched(id: String) =
        scheduledMessageDao.markDispatched(id)

    override suspend fun deleteScheduledMessage(id: String) =
        scheduledMessageDao.delete(id)

    override fun observeCustomQuickMessages(): Flow<List<QuickMessageEntity>> =
        quickMessageDao.observeCustomQuickMessages()

    override suspend fun getQuickMessageById(id: String): QuickMessageEntity? =
        quickMessageDao.getById(id)

    override suspend fun existsQuickMessage(normalizedText: String): Boolean =
        quickMessageDao.existsByNormalizedText(normalizedText)

    override suspend fun insertQuickMessage(entity: QuickMessageEntity) =
        quickMessageDao.insert(entity)

    override suspend fun deleteQuickMessage(id: String) =
        quickMessageDao.deleteById(id)

    override fun observeBlockedKeywords(): Flow<List<BlockedKeywordEntity>> =
        blockedKeywordDao.observeBlockedKeywords()

    override suspend fun getAllBlockedKeywords(): List<BlockedKeywordEntity> =
        blockedKeywordDao.getAllKeywords()

    override suspend fun upsertBlockedKeyword(entity: BlockedKeywordEntity) =
        blockedKeywordDao.upsert(entity)

    override suspend fun deleteBlockedKeyword(normalizedKeyword: String) =
        blockedKeywordDao.delete(normalizedKeyword)

    override fun observeGroups(): Flow<List<GroupWithMembers>> =
        groupDao.observeGroups()

    override suspend fun getGroupById(groupId: String): GroupWithMembers? =
        groupDao.getGroupById(groupId)

    override suspend fun upsertGroup(group: GroupEntity, members: List<GroupMemberEntity>) {
        groupDao.upsertGroup(group)
        if (members.isNotEmpty()) groupDao.upsertMembers(members)
    }

    override suspend fun renameGroup(groupId: String, newName: String) =
        groupDao.renameGroup(groupId, newName)

    override suspend fun addGroupMembers(members: List<GroupMemberEntity>) {
        if (members.isNotEmpty()) groupDao.upsertMembers(members)
    }

    override suspend fun removeGroupMember(groupId: String, memberId: String) =
        groupDao.deleteMember(groupId, memberId)

    override suspend fun deleteGroup(groupId: String) =
        groupDao.deleteGroup(groupId)

    override fun observeVaultConfig(): Flow<PrivateVaultConfigEntity?> =
        privateVaultDao.observeConfig()

    override suspend fun getVaultConfig(): PrivateVaultConfigEntity? =
        privateVaultDao.getConfig()

    override suspend fun upsertVaultConfig(config: PrivateVaultConfigEntity) =
        privateVaultDao.upsertConfig(config)

    override fun observeReminders(): Flow<List<AfterCallReminderEntity>> =
        afterCallReminderDao.observeReminders()

    override suspend fun getReminderById(id: String): AfterCallReminderEntity? =
        afterCallReminderDao.getById(id)

    override suspend fun upsertReminder(entity: AfterCallReminderEntity) =
        afterCallReminderDao.upsert(entity)

    override suspend fun markReminderTriggered(id: String) =
        afterCallReminderDao.markTriggered(id)

    override suspend fun deleteReminder(id: String) =
        afterCallReminderDao.delete(id)
}
