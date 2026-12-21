package com.jaydippatel.liveweather.smsModule.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "sms_conversations",
    indices = [
        Index(value = ["updatedAtMillis"]),
        Index(value = ["isPinned"])
    ]
)
data class ConversationEntity(
    @PrimaryKey val id: String,
    val type: String,
    val title: String,
    val unreadCount: Int,
    val lastMessageId: String?,
    val updatedAtMillis: Long,
    val isArchived: Boolean = false,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAtMillis: Long? = null,
    val isPrivate: Boolean = false
)

@Entity(
    tableName = "sms_participants",
    indices = [Index(value = ["address"])]
)
data class ParticipantEntity(
    @PrimaryKey val id: String,
    val address: String,
    val displayName: String?,
    val avatarUri: String?,
    val isSelf: Boolean = false
)

@Entity(
    tableName = "sms_conversation_participants",
    primaryKeys = ["conversationId", "participantId"],
    indices = [
        Index(value = ["conversationId"]),
        Index(value = ["participantId"])
    ]
)
data class ConversationParticipantCrossRef(
    val conversationId: String,
    val participantId: String
)

@Entity(
    tableName = "sms_messages",
    indices = [
        Index(value = ["conversationId", "createdAtMillis"]),
        Index(value = ["localId"], unique = true),
        Index(value = ["status"])
    ]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val localId: String,
    val conversationId: String,
    val senderId: String,
    val recipientAddress: String,
    val body: String,
    val type: String,
    val status: String,
    val attemptCount: Int,
    val lastAttemptAtMillis: Long?,
    val failureCode: String?,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val isRead: Boolean,
    val isIncoming: Boolean,
    val isStarred: Boolean = false
)

@Entity(
    tableName = "sms_attachments",
    foreignKeys = [
        ForeignKey(
            entity = MessageEntity::class,
            parentColumns = ["id"],
            childColumns = ["messageId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["messageId"])]
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val messageId: String,
    val uri: String,
    val mimeType: String,
    val fileName: String?,
    val sizeBytes: Long,
    val widthPx: Int?,
    val heightPx: Int?,
    val durationMs: Long?
)

@Entity(tableName = "sms_sync_cursors")
data class SyncCursorEntity(
    @PrimaryKey val key: String,
    val cursorToken: String,
    val lastSyncedAtMillis: Long
)

@Entity(tableName = "sms_blocked_numbers")
data class BlockedNumberEntity(
    @PrimaryKey val normalizedNumber: String,
    val displayNumber: String,
    val contactName: String?,
    val blockedAtMillis: Long
)

@Entity(
    tableName = "sms_scheduled_messages",
    indices = [Index(value = ["scheduledAtMillis"])]
)
data class ScheduledMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val recipientAddress: String,
    val body: String,
    val scheduledAtMillis: Long,
    val createdAtMillis: Long,
    val isDispatched: Boolean = false
)

@Entity(
    tableName = "sms_quick_messages",
    indices = [Index(value = ["normalizedText"], unique = true)]
)
data class QuickMessageEntity(
    @PrimaryKey val id: String,
    val text: String,
    val normalizedText: String,
    val createdAtMillis: Long
)

@Entity(tableName = "sms_blocked_keywords")
data class BlockedKeywordEntity(
    @PrimaryKey val normalizedKeyword: String,
    val keyword: String,
    val createdAtMillis: Long
)

@Entity(tableName = "sms_groups")
data class GroupEntity(
    @PrimaryKey val id: String,
    val name: String,
    val avatarUri: String? = null,
    val createdAtMillis: Long
)

@Entity(
    tableName = "sms_group_members",
    foreignKeys = [
        ForeignKey(
            entity = GroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["groupId"])]
)
data class GroupMemberEntity(
    @PrimaryKey val id: String,
    val groupId: String,
    val displayName: String,
    val phoneNumber: String,
    val avatarUri: String? = null
)

data class GroupWithMembers(
    @Embedded val group: GroupEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "groupId"
    )
    val members: List<GroupMemberEntity>
)

@Entity(tableName = "sms_private_vault_config")
data class PrivateVaultConfigEntity(
    @PrimaryKey val id: Int = 0,
    val pinHash: String? = null,
    val isBiometricEnabled: Boolean = false,
    val securityQuestion: String? = null,
    val securityAnswerHash: String? = null,
    val recoveryEmail: String? = null
)

@Entity(
    tableName = "sms_after_call_reminders",
    indices = [Index(value = ["remindAtMillis"])]
)
data class AfterCallReminderEntity(
    @PrimaryKey val id: String,
    val phoneNumber: String,
    val title: String,
    val remindAtMillis: Long,
    val createdAtMillis: Long,
    val isTriggered: Boolean = false
)

data class MessageWithAttachments(
    @Embedded val message: MessageEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "messageId"
    )
    val attachments: List<AttachmentEntity>
)

data class ConversationWithParticipants(
    @Embedded val conversation: ConversationEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = ConversationParticipantCrossRef::class,
            parentColumn = "conversationId",
            entityColumn = "participantId"
        )
    )
    val participants: List<ParticipantEntity>
)
