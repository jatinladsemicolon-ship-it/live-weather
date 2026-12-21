package com.jaydippatel.liveweather.smsModule.domain.model

import com.jaydippatel.liveweather.smsModule.core.SmsError

enum class ConversationType {
    DIRECT,
    GROUP
}

enum class MessageType {
    TEXT,
    IMAGE,
    VIDEO,
    AUDIO,
    FILE,
    SYSTEM
}

enum class MessageStatus {
    QUEUED,
    SENDING,
    SENT,
    DELIVERED,
    READ,
    FAILED
}

data class DeliveryState(
    val status: MessageStatus,
    val attemptCount: Int = 0,
    val lastAttemptAtMillis: Long? = null,
    val failureReason: SmsError? = null
) {
    val isTerminalSuccess: Boolean
        get() = status == MessageStatus.SENT || status == MessageStatus.DELIVERED || status == MessageStatus.READ

    val isRetryable: Boolean
        get() = status == MessageStatus.FAILED || status == MessageStatus.QUEUED
}

data class Participant(
    val id: String,
    val address: String,
    val displayName: String? = null,
    val avatarUri: String? = null,
    val isSelf: Boolean = false
)

data class Attachment(
    val id: String,
    val uri: String,
    val mimeType: String,
    val fileName: String? = null,
    val sizeBytes: Long = 0L,
    val widthPx: Int? = null,
    val heightPx: Int? = null,
    val durationMs: Long? = null
)

data class Message(
    val id: String,
    val localId: String,
    val conversationId: String,
    val senderId: String,
    val recipientAddress: String,
    val body: String,
    val type: MessageType,
    val status: MessageStatus,
    val deliveryState: DeliveryState,
    val attachments: List<Attachment> = emptyList(),
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val isRead: Boolean,
    val isIncoming: Boolean,
    val isStarred: Boolean = false
)

data class Conversation(
    val id: String,
    val type: ConversationType,
    val title: String,
    val participants: List<Participant>,
    val lastMessage: Message? = null,
    val unreadCount: Int = 0,
    val updatedAtMillis: Long = 0L,
    val isArchived: Boolean = false,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAtMillis: Long? = null,
    val isPrivate: Boolean = false,
    val canReply: Boolean = true
)

data class BlockedContact(
    val normalizedNumber: String,
    val displayNumber: String,
    val contactName: String? = null,
    val blockedAtMillis: Long
)

data class ScheduledMessage(
    val id: String,
    val conversationId: String,
    val recipientAddress: String,
    val body: String,
    val scheduledAtMillis: Long,
    val createdAtMillis: Long,
    val isDispatched: Boolean = false
)

data class QuickMessage(
    val id: String,
    val text: String,
    val isCustom: Boolean,
    val createdAtMillis: Long = 0L
) {
    val canDelete: Boolean get() = isCustom
}

data class BlockedKeyword(
    val normalizedKeyword: String,
    val keyword: String,
    val createdAtMillis: Long
)

data class SmsGroupMember(
    val id: String,
    val groupId: String,
    val displayName: String,
    val phoneNumber: String,
    val avatarUri: String? = null
)

data class SmsGroup(
    val id: String,
    val name: String,
    val avatarUri: String? = null,
    val members: List<SmsGroupMember>,
    val createdAtMillis: Long
) {
    val conversationId: String get() = "group_$id"
}

data class PrivateVaultStatus(
    val isPinSet: Boolean,
    val isBiometricEnabled: Boolean,
    val securityQuestion: String?,
    val recoveryEmail: String?
)

enum class SmsSwipeAction {
    NONE,
    ARCHIVE,
    DELETE,
    MARK_READ
}

data class SmsSettings(
    val quickOtpEnabled: Boolean = true,
    val coloredAvatarsEnabled: Boolean = true,
    val afterCallEnabled: Boolean = false,
    val deliveryReportsEnabled: Boolean = false,
    val autoDeleteOtpEnabled: Boolean = false,
    val swipeLeftAction: SmsSwipeAction = SmsSwipeAction.DELETE,
    val swipeRightAction: SmsSwipeAction = SmsSwipeAction.ARCHIVE
)

data class AfterCallReminder(
    val id: String,
    val phoneNumber: String,
    val title: String,
    val remindAtMillis: Long,
    val createdAtMillis: Long,
    val isTriggered: Boolean = false
)

sealed interface SyncState {
    data object Idle : SyncState
    data object Syncing : SyncState
    data class Completed(val summary: SyncSummary) : SyncState
    data class Failed(val error: SmsError) : SyncState
}

data class SyncSummary(
    val importedCount: Int,
    val updatedCount: Int,
    val syncedAtMillis: Long
)
