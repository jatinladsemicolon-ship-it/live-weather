package com.jaydippatel.liveweather.smsModule.domain.repository

import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.domain.model.AfterCallReminder
import com.jaydippatel.liveweather.smsModule.domain.model.Attachment
import com.jaydippatel.liveweather.smsModule.domain.model.BlockedContact
import com.jaydippatel.liveweather.smsModule.domain.model.BlockedKeyword
import com.jaydippatel.liveweather.smsModule.domain.model.Conversation
import com.jaydippatel.liveweather.smsModule.domain.model.DeliveryState
import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.model.MessageStatus
import com.jaydippatel.liveweather.smsModule.domain.model.MessageType
import com.jaydippatel.liveweather.smsModule.domain.model.Participant
import com.jaydippatel.liveweather.smsModule.domain.model.PrivateVaultStatus
import com.jaydippatel.liveweather.smsModule.domain.model.QuickMessage
import com.jaydippatel.liveweather.smsModule.domain.model.ScheduledMessage
import com.jaydippatel.liveweather.smsModule.domain.model.SmsGroup
import com.jaydippatel.liveweather.smsModule.domain.model.SmsGroupMember
import com.jaydippatel.liveweather.smsModule.domain.model.SmsSettings
import com.jaydippatel.liveweather.smsModule.domain.model.SmsSwipeAction
import com.jaydippatel.liveweather.smsModule.domain.model.SyncState
import com.jaydippatel.liveweather.smsModule.domain.model.SyncSummary
import kotlinx.coroutines.flow.Flow

interface ConversationRepository {
    fun observeConversations(): Flow<List<Conversation>>
    fun observeArchivedConversations(): Flow<List<Conversation>>
    fun observeTrashedConversations(): Flow<List<Conversation>>
    fun observePrivateConversations(): Flow<List<Conversation>>
    fun observeBlockedConversations(): Flow<List<Conversation>>
    suspend fun getConversation(conversationId: String): SmsResult<Conversation>
    suspend fun markConversationRead(conversationId: String): SmsResult<Unit>
    suspend fun markConversationUnread(conversationId: String): SmsResult<Unit>
    suspend fun setArchived(conversationId: String, archived: Boolean): SmsResult<Unit>
    suspend fun setPinned(conversationId: String, pinned: Boolean): SmsResult<Unit>
    suspend fun setMuted(conversationId: String, muted: Boolean): SmsResult<Unit>
    suspend fun setPrivate(conversationId: String, isPrivate: Boolean): SmsResult<Unit>
    suspend fun moveToTrash(conversationId: String): SmsResult<Unit>
    suspend fun restoreFromTrash(conversationId: String): SmsResult<Unit>
    suspend fun purgeTrashedOlderThan(cutoffMillis: Long): SmsResult<Int>
    suspend fun deleteConversation(conversationId: String): SmsResult<Unit>
}

interface MessageRepository {
    fun observeMessages(conversationId: String, limit: Int): Flow<List<Message>>
    fun observeStarredMessages(): Flow<List<Message>>
    suspend fun searchMessages(query: String, limit: Int = 50): SmsResult<List<Message>>
    suspend fun setStarred(messageId: String, starred: Boolean): SmsResult<Unit>
    suspend fun loadOlderMessages(
        conversationId: String,
        beforeTimestampMillis: Long,
        limit: Int
    ): SmsResult<List<Message>>
    suspend fun getMessageById(messageId: String): SmsResult<Message>
    suspend fun createOutgoingMessage(
        conversationId: String,
        recipientAddress: String,
        body: String,
        type: MessageType,
        attachments: List<Attachment>
    ): SmsResult<Message>
    suspend fun saveIncomingMessage(
        conversationId: String,
        senderAddress: String,
        body: String,
        timestampMillis: Long,
        persistToSystemProvider: Boolean
    ): SmsResult<IncomingSmsResult>
    suspend fun updateDeliveryState(
        messageId: String,
        status: MessageStatus,
        deliveryState: DeliveryState
    ): SmsResult<Unit>
}

data class IncomingSmsResult(
    val conversationId: String,
    val message: Message,
    val senderDisplayName: String?,
    val isConversationMuted: Boolean
)

interface MessageSender {
    suspend fun send(message: Message): SmsResult<Message>
    suspend fun retry(messageId: String): SmsResult<Message>
    suspend fun processPendingQueue(): SmsResult<Int>
}

interface MessageSyncRepository {
    fun observeSyncState(): Flow<SyncState>
    suspend fun sync(forceFull: Boolean = false): SmsResult<SyncSummary>
    suspend fun syncMms(forceFull: Boolean = false): SmsResult<SyncSummary>
}

interface ContactLookupRepository {
    suspend fun resolveParticipant(address: String): Participant
    suspend fun resolveParticipants(addresses: List<String>): Map<String, Participant>
}

interface BlockedNumberRepository {
    fun observeBlockedNumbers(): Flow<List<BlockedContact>>
    suspend fun isBlocked(address: String): Boolean
    suspend fun blockNumber(address: String, contactName: String? = null): SmsResult<Unit>
    suspend fun unblockNumber(address: String): SmsResult<Unit>

    fun observeBlockedKeywords(): Flow<List<BlockedKeyword>>
    suspend fun isKeywordBlocked(body: String): Boolean
    suspend fun addBlockedKeyword(keyword: String): SmsResult<Unit>
    suspend fun removeBlockedKeyword(keyword: String): SmsResult<Unit>
}

interface ScheduledMessageRepository {
    fun observeScheduledMessages(): Flow<List<ScheduledMessage>>
    suspend fun scheduleMessage(
        conversationId: String,
        recipientAddress: String,
        body: String,
        scheduledAtMillis: Long
    ): SmsResult<ScheduledMessage>
    suspend fun getScheduledMessageById(id: String): ScheduledMessage?
    suspend fun cancelScheduledMessage(id: String): SmsResult<Unit>
    suspend fun getDueScheduledMessages(nowMillis: Long): List<ScheduledMessage>
    suspend fun listPending(): List<ScheduledMessage>
    suspend fun markScheduledDispatched(id: String)
}

interface ScheduledSmsScheduler {
    fun schedule(scheduledId: String, triggerAtMillis: Long)
    fun cancel(scheduledId: String)
}

interface QuickMessageRepository {
    fun observeQuickMessages(): Flow<List<QuickMessage>>
    suspend fun addQuickMessage(text: String): SmsResult<QuickMessage>
    suspend fun deleteQuickMessage(id: String): SmsResult<Unit>
}

interface GroupRepository {
    fun observeGroups(): Flow<List<SmsGroup>>
    suspend fun getGroup(groupId: String): SmsResult<SmsGroup>
    suspend fun createGroup(name: String, members: List<SmsGroupMember>): SmsResult<SmsGroup>
    suspend fun renameGroup(groupId: String, newName: String): SmsResult<Unit>
    suspend fun addGroupMembers(groupId: String, members: List<SmsGroupMember>): SmsResult<Unit>
    suspend fun removeGroupMember(groupId: String, memberId: String): SmsResult<Unit>
    suspend fun deleteGroup(groupId: String): SmsResult<Unit>
    suspend fun sendGroupMessage(groupId: String, body: String): SmsResult<Message>
}

interface PrivateVaultRepository {
    fun observeVaultStatus(): Flow<PrivateVaultStatus>
    suspend fun setPin(pin: String): SmsResult<Unit>
    suspend fun verifyPin(pin: String): SmsResult<Boolean>
    suspend fun setBiometricEnabled(enabled: Boolean): SmsResult<Unit>
    suspend fun setSecurityQuestion(question: String, answer: String): SmsResult<Unit>
    suspend fun verifySecurityAnswer(answer: String): SmsResult<Boolean>
    suspend fun setRecoveryEmail(email: String): SmsResult<Unit>
    suspend fun clearVaultPin(): SmsResult<Unit>
}

interface SmsSettingsRepository {
    fun observeSettings(): Flow<SmsSettings>
    suspend fun setQuickOtpEnabled(enabled: Boolean): SmsResult<Unit>
    suspend fun setColoredAvatarsEnabled(enabled: Boolean): SmsResult<Unit>
    suspend fun setAfterCallEnabled(enabled: Boolean): SmsResult<Unit>
    suspend fun setDeliveryReportsEnabled(enabled: Boolean): SmsResult<Unit>
    suspend fun setAutoDeleteOtpEnabled(enabled: Boolean): SmsResult<Unit>
    suspend fun setSwipeLeftAction(action: SmsSwipeAction): SmsResult<Unit>
    suspend fun setSwipeRightAction(action: SmsSwipeAction): SmsResult<Unit>
    suspend fun resetToDefaults(): SmsResult<Unit>
}

interface AfterCallReminderRepository {
    fun observeReminders(): Flow<List<AfterCallReminder>>
    suspend fun createReminder(
        phoneNumber: String,
        title: String,
        remindAtMillis: Long
    ): SmsResult<AfterCallReminder>
    suspend fun getReminderById(id: String): AfterCallReminder?
    suspend fun markTriggered(id: String)
    suspend fun deleteReminder(id: String): SmsResult<Unit>
}
