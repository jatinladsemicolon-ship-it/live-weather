package com.jaydippatel.liveweather.smsModule.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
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

@Dao
interface ConversationDao {

    @Transaction
    @Query("SELECT * FROM sms_conversations WHERE isArchived = 0 AND isTrashed = 0 AND isPrivate = 0 ORDER BY isPinned DESC, updatedAtMillis DESC")
    fun observeConversations(): Flow<List<ConversationWithParticipants>>

    @Transaction
    @Query("SELECT * FROM sms_conversations WHERE isArchived = 1 AND isTrashed = 0 AND isPrivate = 0 ORDER BY updatedAtMillis DESC")
    fun observeArchivedConversations(): Flow<List<ConversationWithParticipants>>

    @Transaction
    @Query("SELECT * FROM sms_conversations WHERE isTrashed = 1 AND isPrivate = 0 ORDER BY trashedAtMillis DESC")
    fun observeTrashedConversations(): Flow<List<ConversationWithParticipants>>

    @Transaction
    @Query("SELECT * FROM sms_conversations WHERE isPrivate = 1 AND isTrashed = 0 ORDER BY updatedAtMillis DESC")
    fun observePrivateConversations(): Flow<List<ConversationWithParticipants>>

    @Transaction
    @Query("SELECT * FROM sms_conversations WHERE id = :conversationId LIMIT 1")
    suspend fun getConversationById(conversationId: String): ConversationWithParticipants?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversations(conversations: List<ConversationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertParticipants(participants: List<ParticipantEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun upsertConversationParticipants(refs: List<ConversationParticipantCrossRef>)

    @Query("UPDATE sms_conversations SET unreadCount = 0 WHERE id = :conversationId")
    suspend fun clearUnreadCount(conversationId: String)

    @Query("UPDATE sms_conversations SET unreadCount = CASE WHEN unreadCount > 0 THEN unreadCount ELSE 1 END WHERE id = :conversationId")
    suspend fun markUnread(conversationId: String)

    @Query("UPDATE sms_conversations SET isArchived = :archived WHERE id = :conversationId")
    suspend fun setArchived(conversationId: String, archived: Boolean)

    @Query("UPDATE sms_conversations SET isPinned = :pinned WHERE id = :conversationId")
    suspend fun setPinned(conversationId: String, pinned: Boolean)

    @Query("UPDATE sms_conversations SET isMuted = :muted WHERE id = :conversationId")
    suspend fun setMuted(conversationId: String, muted: Boolean)

    @Query("UPDATE sms_conversations SET isTrashed = :trashed, trashedAtMillis = :trashedAtMillis WHERE id = :conversationId")
    suspend fun setTrashed(conversationId: String, trashed: Boolean, trashedAtMillis: Long?)

    @Query("UPDATE sms_conversations SET isPrivate = :isPrivate WHERE id = :conversationId")
    suspend fun setPrivate(conversationId: String, isPrivate: Boolean)

    @Query("SELECT id FROM sms_conversations WHERE isTrashed = 1 AND trashedAtMillis IS NOT NULL AND trashedAtMillis < :cutoffMillis")
    suspend fun getTrashedIdsOlderThan(cutoffMillis: Long): List<String>

    @Query("DELETE FROM sms_conversations WHERE id = :conversationId")
    suspend fun deleteConversationById(conversationId: String)

    @Query("DELETE FROM sms_conversation_participants WHERE conversationId = :conversationId")
    suspend fun deleteConversationRefs(conversationId: String)

    @Transaction
    @Query(
        """
        SELECT * FROM sms_conversations
        WHERE isPrivate = 0 AND isTrashed = 0
          AND id IN (
            SELECT DISTINCT c.id
            FROM sms_conversations c
            LEFT JOIN sms_conversation_participants r ON r.conversationId = c.id
            LEFT JOIN sms_participants p ON p.id = r.participantId
            WHERE c.isPrivate = 0 AND c.isTrashed = 0
              AND (
                    c.title LIKE '%' || :escapedQuery || '%' ESCAPE '\'
                    OR IFNULL(p.displayName, '') LIKE '%' || :escapedQuery || '%' ESCAPE '\'
                    OR IFNULL(p.address, '') LIKE '%' || :escapedQuery || '%' ESCAPE '\'
                    OR (
                        :digits != '' AND
                        REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(IFNULL(p.address, ''), ' ', ''), '-', ''), '(', ''), ')', ''), '+', ''), '.', ''), '/', '')
                            LIKE '%' || :digits || '%'
                    )
              )
          )
        ORDER BY updatedAtMillis DESC
        LIMIT :candidateLimit
        """
    )
    suspend fun searchConversationsForUnified(
        escapedQuery: String,
        digits: String,
        candidateLimit: Int
    ): List<ConversationWithParticipants>
}

@Dao
interface MessageDao {

    @Transaction
    @Query(
        """
        SELECT * FROM sms_messages
        WHERE conversationId = :conversationId
        ORDER BY createdAtMillis DESC
        LIMIT :limit
        """
    )
    fun observeMessages(conversationId: String, limit: Int): Flow<List<MessageWithAttachments>>

    @Transaction
    @Query(
        """
        SELECT * FROM sms_messages
        WHERE conversationId = :conversationId AND createdAtMillis < :beforeTimestampMillis
        ORDER BY createdAtMillis DESC
        LIMIT :limit
        """
    )
    suspend fun loadOlderMessages(
        conversationId: String,
        beforeTimestampMillis: Long,
        limit: Int
    ): List<MessageWithAttachments>

    @Transaction
    @Query("SELECT * FROM sms_messages WHERE id = :messageId OR localId = :messageId LIMIT 1")
    suspend fun getMessageById(messageId: String): MessageWithAttachments?

    @Transaction
    @Query("SELECT * FROM sms_messages WHERE id = :messageId LIMIT 1")
    suspend fun getLatestForConversation(messageId: String): MessageWithAttachments?

    @Transaction
    @Query(
        """
        SELECT * FROM sms_messages
        WHERE status IN (:statuses)
        ORDER BY createdAtMillis ASC
        """
    )
    suspend fun getMessagesByStatus(statuses: List<String>): List<MessageWithAttachments>

    @Query(
        """
        SELECT * FROM sms_messages
        WHERE conversationId = :conversationId
          AND body = :body
          AND ABS(createdAtMillis - :timestampMillis) <= :windowMillis
        LIMIT 1
        """
    )
    suspend fun findDuplicateByContent(
        conversationId: String,
        body: String,
        timestampMillis: Long,
        windowMillis: Long
    ): MessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(messages: List<MessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAttachments(attachments: List<AttachmentEntity>)

    @Query(
        """
        UPDATE sms_messages
        SET status = :status,
            attemptCount = :attemptCount,
            lastAttemptAtMillis = :lastAttemptAtMillis,
            failureCode = :failureCode,
            updatedAtMillis = :updatedAtMillis
        WHERE id = :messageId OR localId = :messageId
        """
    )
    suspend fun updateDeliveryState(
        messageId: String,
        status: String,
        attemptCount: Int,
        lastAttemptAtMillis: Long?,
        failureCode: String?,
        updatedAtMillis: Long
    )

    @Query("UPDATE sms_messages SET isRead = 1 WHERE conversationId = :conversationId AND isRead = 0")
    suspend fun markConversationMessagesRead(conversationId: String)

    @Query(
        """
        UPDATE sms_messages SET isRead = 0
        WHERE id = (
            SELECT id FROM sms_messages
            WHERE conversationId = :conversationId AND isIncoming = 1
            ORDER BY createdAtMillis DESC
            LIMIT 1
        )
        """
    )
    suspend fun markLatestIncomingMessageUnread(conversationId: String)

    @Transaction
    @Query("SELECT * FROM sms_messages WHERE isStarred = 1 ORDER BY createdAtMillis DESC")
    fun observeStarredMessages(): Flow<List<MessageWithAttachments>>

    @Query("UPDATE sms_messages SET isStarred = :starred WHERE id = :messageId OR localId = :messageId")
    suspend fun setStarred(messageId: String, starred: Boolean)

    @Transaction
    @Query(
        """
        SELECT * FROM sms_messages
        WHERE body LIKE '%' || :query || '%' OR recipientAddress LIKE '%' || :query || '%'
        ORDER BY createdAtMillis DESC
        LIMIT :limit
        """
    )
    suspend fun searchMessages(query: String, limit: Int): List<MessageWithAttachments>

    @Transaction
    @Query(
        """
        SELECT m.* FROM sms_messages m
        INNER JOIN sms_conversations c ON c.id = m.conversationId
        WHERE c.isPrivate = 0 AND c.isTrashed = 0
          AND (
                m.body LIKE '%' || :escapedQuery || '%' ESCAPE '\'
                OR m.recipientAddress LIKE '%' || :escapedQuery || '%' ESCAPE '\'
                OR (
                    :digits != '' AND
                    REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(m.recipientAddress, ' ', ''), '-', ''), '(', ''), ')', ''), '+', ''), '.', ''), '/', '')
                        LIKE '%' || :digits || '%'
                )
          )
        ORDER BY m.createdAtMillis DESC
        LIMIT :candidateLimit
        """
    )
    suspend fun searchMessagesForUnified(
        escapedQuery: String,
        digits: String,
        candidateLimit: Int
    ): List<MessageWithAttachments>

    @Query("DELETE FROM sms_messages WHERE conversationId = :conversationId")
    suspend fun deleteByConversationId(conversationId: String)
}

@Dao
interface SyncCursorDao {
    @Query("SELECT * FROM sms_sync_cursors WHERE `key` = :key LIMIT 1")
    suspend fun getCursor(key: String): SyncCursorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCursor(cursor: SyncCursorEntity)
}

@Dao
interface BlockedNumberDao {
    @Query("SELECT * FROM sms_blocked_numbers ORDER BY blockedAtMillis DESC")
    fun observeBlockedNumbers(): Flow<List<BlockedNumberEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM sms_blocked_numbers WHERE normalizedNumber = :normalizedNumber)")
    suspend fun isBlocked(normalizedNumber: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BlockedNumberEntity)

    @Query("DELETE FROM sms_blocked_numbers WHERE normalizedNumber = :normalizedNumber")
    suspend fun delete(normalizedNumber: String)
}

@Dao
interface ScheduledMessageDao {
    @Query("SELECT * FROM sms_scheduled_messages WHERE isDispatched = 0 ORDER BY scheduledAtMillis ASC")
    fun observeScheduledMessages(): Flow<List<ScheduledMessageEntity>>

    @Query("SELECT * FROM sms_scheduled_messages WHERE isDispatched = 0 ORDER BY scheduledAtMillis ASC")
    suspend fun listPending(): List<ScheduledMessageEntity>

    @Query("SELECT * FROM sms_scheduled_messages WHERE isDispatched = 0 AND scheduledAtMillis <= :nowMillis ORDER BY scheduledAtMillis ASC")
    suspend fun getDueMessages(nowMillis: Long): List<ScheduledMessageEntity>

    @Query("SELECT * FROM sms_scheduled_messages WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ScheduledMessageEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ScheduledMessageEntity)

    @Query("UPDATE sms_scheduled_messages SET isDispatched = 1 WHERE id = :id")
    suspend fun markDispatched(id: String)

    @Query("DELETE FROM sms_scheduled_messages WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface QuickMessageDao {
    @Query("SELECT * FROM sms_quick_messages ORDER BY text ASC")
    fun observeCustomQuickMessages(): Flow<List<QuickMessageEntity>>

    @Query("SELECT * FROM sms_quick_messages WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): QuickMessageEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM sms_quick_messages WHERE normalizedText = :normalizedText)")
    suspend fun existsByNormalizedText(normalizedText: String): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: QuickMessageEntity)

    @Query("DELETE FROM sms_quick_messages WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface BlockedKeywordDao {
    @Query("SELECT * FROM sms_blocked_keywords ORDER BY createdAtMillis DESC")
    fun observeBlockedKeywords(): Flow<List<BlockedKeywordEntity>>

    @Query("SELECT * FROM sms_blocked_keywords")
    suspend fun getAllKeywords(): List<BlockedKeywordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BlockedKeywordEntity)

    @Query("DELETE FROM sms_blocked_keywords WHERE normalizedKeyword = :normalizedKeyword")
    suspend fun delete(normalizedKeyword: String)
}

@Dao
interface GroupDao {
    @Transaction
    @Query("SELECT * FROM sms_groups ORDER BY createdAtMillis DESC")
    fun observeGroups(): Flow<List<GroupWithMembers>>

    @Transaction
    @Query("SELECT * FROM sms_groups WHERE id = :groupId LIMIT 1")
    suspend fun getGroupById(groupId: String): GroupWithMembers?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGroup(group: GroupEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMembers(members: List<GroupMemberEntity>)

    @Query("UPDATE sms_groups SET name = :newName WHERE id = :groupId")
    suspend fun renameGroup(groupId: String, newName: String)

    @Query("DELETE FROM sms_group_members WHERE groupId = :groupId AND id = :memberId")
    suspend fun deleteMember(groupId: String, memberId: String)

    @Query("DELETE FROM sms_groups WHERE id = :groupId")
    suspend fun deleteGroup(groupId: String)
}

@Dao
interface PrivateVaultDao {
    @Query("SELECT * FROM sms_private_vault_config WHERE id = 0 LIMIT 1")
    fun observeConfig(): Flow<PrivateVaultConfigEntity?>

    @Query("SELECT * FROM sms_private_vault_config WHERE id = 0 LIMIT 1")
    suspend fun getConfig(): PrivateVaultConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConfig(config: PrivateVaultConfigEntity)
}

@Dao
interface AfterCallReminderDao {
    @Query("SELECT * FROM sms_after_call_reminders WHERE isTriggered = 0 ORDER BY remindAtMillis ASC")
    fun observeReminders(): Flow<List<AfterCallReminderEntity>>

    @Query("SELECT * FROM sms_after_call_reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AfterCallReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AfterCallReminderEntity)

    @Query("UPDATE sms_after_call_reminders SET isTriggered = 1 WHERE id = :id")
    suspend fun markTriggered(id: String)

    @Query("DELETE FROM sms_after_call_reminders WHERE id = :id")
    suspend fun delete(id: String)
}
