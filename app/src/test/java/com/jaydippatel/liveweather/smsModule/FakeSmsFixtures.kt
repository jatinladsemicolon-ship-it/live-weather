package com.jaydippatel.liveweather.smsModule

import com.jaydippatel.liveweather.smsModule.core.ConnectivityObserver
import com.jaydippatel.liveweather.smsModule.core.DispatcherProvider
import com.jaydippatel.liveweather.smsModule.core.IdGenerator
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.domain.model.SmsSettings
import com.jaydippatel.liveweather.smsModule.domain.model.SmsSwipeAction
import com.jaydippatel.liveweather.smsModule.domain.repository.SmsSettingsRepository
import com.jaydippatel.liveweather.smsModule.data.datasource.SmsLocalDataSource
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
import com.jaydippatel.liveweather.smsModule.data.telephony.SmsTelephonyDataSource
import com.jaydippatel.liveweather.smsModule.data.telephony.TelephonyMmsRecord
import com.jaydippatel.liveweather.smsModule.data.telephony.TelephonySmsRecord
import com.jaydippatel.liveweather.smsModule.domain.model.Participant
import com.jaydippatel.liveweather.smsModule.domain.repository.ContactLookupRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlin.math.abs

class FakeDispatcherProvider : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Unconfined
    override val io: CoroutineDispatcher = Dispatchers.Unconfined
    override val default: CoroutineDispatcher = Dispatchers.Unconfined
}

class FakeTimeProvider(var currentTimeMillis: Long = 1_000_000L) : TimeProvider {
    override fun nowMillis(): Long = currentTimeMillis
}

class FakeIdGenerator : IdGenerator {
    private var counter = 0
    override fun generateId(): String = "local_${++counter}"
}

class FakeConnectivityObserver(initialConnected: Boolean = true) : ConnectivityObserver {
    val state = MutableStateFlow(initialConnected)
    override val isConnected: Flow<Boolean> = state
    override fun isCurrentlyConnected(): Boolean = state.value
}

class FakeSmsLocalDataSource : SmsLocalDataSource {
    private val conversations = LinkedHashMap<String, ConversationEntity>()
    private val participants = LinkedHashMap<String, ParticipantEntity>()
    private val refs = mutableListOf<ConversationParticipantCrossRef>()
    private val messages = LinkedHashMap<String, MessageEntity>()
    private val attachments = LinkedHashMap<String, MutableList<AttachmentEntity>>()
    private val cursors = LinkedHashMap<String, SyncCursorEntity>()
    private val blockedNumbers = LinkedHashMap<String, BlockedNumberEntity>()
    private val scheduledMessages = LinkedHashMap<String, ScheduledMessageEntity>()
    private val quickMessages = LinkedHashMap<String, QuickMessageEntity>()
    private val blockedKeywords = LinkedHashMap<String, BlockedKeywordEntity>()
    private val groups = LinkedHashMap<String, GroupEntity>()
    private val groupMembers = LinkedHashMap<String, MutableList<GroupMemberEntity>>()
    private val reminders = LinkedHashMap<String, AfterCallReminderEntity>()
    private var vaultConfig: PrivateVaultConfigEntity? = null

    private val conversationsFlow = MutableStateFlow<List<ConversationWithParticipants>>(emptyList())
    private val archivedFlow = MutableStateFlow<List<ConversationWithParticipants>>(emptyList())
    private val trashedFlow = MutableStateFlow<List<ConversationWithParticipants>>(emptyList())
    private val privateFlow = MutableStateFlow<List<ConversationWithParticipants>>(emptyList())
    private val blockedFlow = MutableStateFlow<List<BlockedNumberEntity>>(emptyList())
    private val blockedKeywordsFlow = MutableStateFlow<List<BlockedKeywordEntity>>(emptyList())
    private val scheduledFlow = MutableStateFlow<List<ScheduledMessageEntity>>(emptyList())
    private val quickFlow = MutableStateFlow<List<QuickMessageEntity>>(emptyList())
    private val groupsFlow = MutableStateFlow<List<GroupWithMembers>>(emptyList())
    private val remindersFlow = MutableStateFlow<List<AfterCallReminderEntity>>(emptyList())
    private val vaultFlow = MutableStateFlow<PrivateVaultConfigEntity?>(null)
    private val messagesVersion = MutableStateFlow(0)

    override fun observeConversations(): Flow<List<ConversationWithParticipants>> = conversationsFlow
    override fun observeArchivedConversations(): Flow<List<ConversationWithParticipants>> = archivedFlow
    override fun observeTrashedConversations(): Flow<List<ConversationWithParticipants>> = trashedFlow
    override fun observePrivateConversations(): Flow<List<ConversationWithParticipants>> = privateFlow

    override suspend fun getConversationById(conversationId: String): ConversationWithParticipants? {
        val conv = conversations[conversationId] ?: return null
        val convParticipants = refs.filter { it.conversationId == conversationId }
            .mapNotNull { participants[it.participantId] }
        return ConversationWithParticipants(conv, convParticipants)
    }

    override suspend fun upsertConversations(
        conversations: List<ConversationEntity>,
        participants: List<ParticipantEntity>,
        refs: List<ConversationParticipantCrossRef>
    ) {
        participants.forEach { this.participants[it.id] = it }
        conversations.forEach { this.conversations[it.id] = it }
        refs.forEach { ref ->
            if (!this.refs.contains(ref)) this.refs.add(ref)
        }
        emitConversations()
    }

    override suspend fun markConversationRead(conversationId: String) {
        conversations[conversationId]?.let {
            conversations[conversationId] = it.copy(unreadCount = 0)
        }
        messages.forEach { (id, msg) ->
            if (msg.conversationId == conversationId && !msg.isRead) {
                messages[id] = msg.copy(isRead = true)
            }
        }
        emitConversations()
        messagesVersion.value += 1
    }

    override suspend fun markConversationUnread(conversationId: String) {
        conversations[conversationId]?.let {
            conversations[conversationId] = it.copy(unreadCount = maxOf(it.unreadCount, 1))
        }
        messages.values
            .filter { it.conversationId == conversationId && it.isIncoming }
            .maxByOrNull { it.createdAtMillis }
            ?.let { latest -> messages[latest.id] = latest.copy(isRead = false) }
        emitConversations()
        messagesVersion.value += 1
    }

    override suspend fun setArchived(conversationId: String, archived: Boolean) {
        conversations[conversationId]?.let { conversations[conversationId] = it.copy(isArchived = archived) }
        emitConversations()
    }

    override suspend fun setPinned(conversationId: String, pinned: Boolean) {
        conversations[conversationId]?.let { conversations[conversationId] = it.copy(isPinned = pinned) }
        emitConversations()
    }

    override suspend fun setMuted(conversationId: String, muted: Boolean) {
        conversations[conversationId]?.let { conversations[conversationId] = it.copy(isMuted = muted) }
        emitConversations()
    }

    override suspend fun setTrashed(conversationId: String, trashed: Boolean, trashedAtMillis: Long?) {
        conversations[conversationId]?.let {
            conversations[conversationId] = it.copy(isTrashed = trashed, trashedAtMillis = trashedAtMillis)
        }
        emitConversations()
    }

    override suspend fun setPrivate(conversationId: String, isPrivate: Boolean) {
        conversations[conversationId]?.let {
            conversations[conversationId] = it.copy(isPrivate = isPrivate)
        }
        emitConversations()
    }

    override suspend fun getTrashedIdsOlderThan(cutoffMillis: Long): List<String> =
        conversations.values
            .filter { it.isTrashed && it.trashedAtMillis != null && it.trashedAtMillis!! < cutoffMillis }
            .map { it.id }

    override suspend fun deleteConversation(conversationId: String) {
        conversations.remove(conversationId)
        refs.removeAll { it.conversationId == conversationId }
        val toRemove = messages.values.filter { it.conversationId == conversationId }.map { it.id }
        toRemove.forEach {
            messages.remove(it)
            attachments.remove(it)
        }
        emitConversations()
        messagesVersion.value += 1
    }

    override fun observeMessages(conversationId: String, limit: Int): Flow<List<MessageWithAttachments>> {
        return messagesVersion.map {
            messages.values
                .filter { it.conversationId == conversationId }
                .sortedByDescending { it.createdAtMillis }
                .take(limit)
                .map { MessageWithAttachments(it, attachments[it.id].orEmpty()) }
        }
    }

    override fun observeStarredMessages(): Flow<List<MessageWithAttachments>> {
        return messagesVersion.map {
            messages.values
                .filter { it.isStarred }
                .sortedByDescending { it.createdAtMillis }
                .map { MessageWithAttachments(it, attachments[it.id].orEmpty()) }
        }
    }

    override suspend fun searchMessages(query: String, limit: Int): List<MessageWithAttachments> {
        return messages.values
            .filter {
                it.body.contains(query, ignoreCase = true) ||
                    it.recipientAddress.contains(query, ignoreCase = true)
            }
            .sortedByDescending { it.createdAtMillis }
            .take(limit)
            .map { MessageWithAttachments(it, attachments[it.id].orEmpty()) }
    }

    override suspend fun setStarred(messageId: String, starred: Boolean) {
        val existing = messages[messageId] ?: messages.values.firstOrNull { it.localId == messageId } ?: return
        messages[existing.id] = existing.copy(isStarred = starred)
        messagesVersion.value += 1
    }

    override suspend fun loadOlderMessages(
        conversationId: String,
        beforeTimestampMillis: Long,
        limit: Int
    ): List<MessageWithAttachments> {
        return messages.values
            .filter { it.conversationId == conversationId && it.createdAtMillis < beforeTimestampMillis }
            .sortedByDescending { it.createdAtMillis }
            .take(limit)
            .map { MessageWithAttachments(it, attachments[it.id].orEmpty()) }
    }

    override suspend fun getMessageById(messageId: String): MessageWithAttachments? {
        val msg = messages[messageId]
            ?: messages.values.firstOrNull { it.localId == messageId }
            ?: return null
        return MessageWithAttachments(msg, attachments[msg.id].orEmpty())
    }

    override suspend fun getMessagesByStatus(statuses: List<String>): List<MessageWithAttachments> {
        return messages.values
            .filter { it.status in statuses }
            .sortedBy { it.createdAtMillis }
            .map { MessageWithAttachments(it, attachments[it.id].orEmpty()) }
    }

    override suspend fun findDuplicateByContent(
        conversationId: String,
        body: String,
        timestampMillis: Long,
        windowMillis: Long
    ): MessageEntity? {
        return messages.values.firstOrNull {
            it.conversationId == conversationId &&
                it.body == body &&
                abs(it.createdAtMillis - timestampMillis) <= windowMillis
        }
    }

    override suspend fun upsertMessages(
        messages: List<MessageEntity>,
        attachments: List<AttachmentEntity>
    ) {
        messages.forEach { this.messages[it.id] = it }
        attachments.forEach { att ->
            val list = this.attachments.getOrPut(att.messageId) { mutableListOf() }
            list.removeAll { it.id == att.id }
            list.add(att)
        }
        messagesVersion.value += 1
    }

    override suspend fun updateDeliveryState(
        messageId: String,
        status: String,
        attemptCount: Int,
        lastAttemptAtMillis: Long?,
        failureCode: String?,
        updatedAtMillis: Long
    ) {
        val existing = messages[messageId]
            ?: messages.values.firstOrNull { it.localId == messageId }
            ?: return
        messages[existing.id] = existing.copy(
            status = status,
            attemptCount = attemptCount,
            lastAttemptAtMillis = lastAttemptAtMillis,
            failureCode = failureCode,
            updatedAtMillis = updatedAtMillis
        )
        messagesVersion.value += 1
    }

    override suspend fun getSyncCursor(key: String): SyncCursorEntity? = cursors[key]

    override suspend fun upsertSyncCursor(cursor: SyncCursorEntity) {
        cursors[cursor.key] = cursor
    }

    override fun observeBlockedNumbers(): Flow<List<BlockedNumberEntity>> = blockedFlow

    override suspend fun isBlocked(normalizedNumber: String): Boolean =
        blockedNumbers.containsKey(normalizedNumber)

    override suspend fun upsertBlockedNumber(entity: BlockedNumberEntity) {
        blockedNumbers[entity.normalizedNumber] = entity
        blockedFlow.value = blockedNumbers.values.sortedByDescending { it.blockedAtMillis }
    }

    override suspend fun deleteBlockedNumber(normalizedNumber: String) {
        blockedNumbers.remove(normalizedNumber)
        blockedFlow.value = blockedNumbers.values.sortedByDescending { it.blockedAtMillis }
    }

    override fun observeScheduledMessages(): Flow<List<ScheduledMessageEntity>> = scheduledFlow

    override suspend fun listPendingScheduledMessages(): List<ScheduledMessageEntity> {
        return scheduledMessages.values
            .filter { !it.isDispatched }
            .sortedBy { it.scheduledAtMillis }
    }

    override suspend fun getDueScheduledMessages(nowMillis: Long): List<ScheduledMessageEntity> {
        return scheduledMessages.values
            .filter { !it.isDispatched && it.scheduledAtMillis <= nowMillis }
            .sortedBy { it.scheduledAtMillis }
    }

    override suspend fun getScheduledMessageById(id: String): ScheduledMessageEntity? =
        scheduledMessages[id]

    override suspend fun upsertScheduledMessage(entity: ScheduledMessageEntity) {
        scheduledMessages[entity.id] = entity
        scheduledFlow.value = scheduledMessages.values.filter { !it.isDispatched }.sortedBy { it.scheduledAtMillis }
    }

    override suspend fun markScheduledDispatched(id: String) {
        scheduledMessages[id]?.let { scheduledMessages[id] = it.copy(isDispatched = true) }
        scheduledFlow.value = scheduledMessages.values.filter { !it.isDispatched }.sortedBy { it.scheduledAtMillis }
    }

    override suspend fun deleteScheduledMessage(id: String) {
        scheduledMessages.remove(id)
        scheduledFlow.value = scheduledMessages.values.filter { !it.isDispatched }.sortedBy { it.scheduledAtMillis }
    }

    override fun observeCustomQuickMessages(): Flow<List<QuickMessageEntity>> = quickFlow

    override suspend fun getQuickMessageById(id: String): QuickMessageEntity? = quickMessages[id]

    override suspend fun existsQuickMessage(normalizedText: String): Boolean =
        quickMessages.values.any { it.normalizedText == normalizedText }

    override suspend fun insertQuickMessage(entity: QuickMessageEntity) {
        quickMessages[entity.id] = entity
        quickFlow.value = quickMessages.values.sortedBy { it.text }
    }

    override suspend fun deleteQuickMessage(id: String) {
        quickMessages.remove(id)
        quickFlow.value = quickMessages.values.sortedBy { it.text }
    }

    override fun observeBlockedKeywords(): Flow<List<BlockedKeywordEntity>> = blockedKeywordsFlow

    override suspend fun getAllBlockedKeywords(): List<BlockedKeywordEntity> =
        blockedKeywords.values.toList()

    override suspend fun upsertBlockedKeyword(entity: BlockedKeywordEntity) {
        blockedKeywords[entity.normalizedKeyword] = entity
        blockedKeywordsFlow.value = blockedKeywords.values.sortedByDescending { it.createdAtMillis }
    }

    override suspend fun deleteBlockedKeyword(normalizedKeyword: String) {
        blockedKeywords.remove(normalizedKeyword)
        blockedKeywordsFlow.value = blockedKeywords.values.sortedByDescending { it.createdAtMillis }
    }

    override fun observeGroups(): Flow<List<GroupWithMembers>> = groupsFlow

    override suspend fun getGroupById(groupId: String): GroupWithMembers? {
        val g = groups[groupId] ?: return null
        return GroupWithMembers(g, groupMembers[groupId].orEmpty())
    }

    override suspend fun upsertGroup(group: GroupEntity, members: List<GroupMemberEntity>) {
        groups[group.id] = group
        groupMembers[group.id] = members.toMutableList()
        emitGroups()
    }

    override suspend fun renameGroup(groupId: String, newName: String) {
        groups[groupId]?.let { groups[groupId] = it.copy(name = newName) }
        emitGroups()
    }

    override suspend fun addGroupMembers(members: List<GroupMemberEntity>) {
        members.forEach { m ->
            groupMembers.getOrPut(m.groupId) { mutableListOf() }.add(m)
        }
        emitGroups()
    }

    override suspend fun removeGroupMember(groupId: String, memberId: String) {
        groupMembers[groupId]?.removeAll { it.id == memberId }
        emitGroups()
    }

    override suspend fun deleteGroup(groupId: String) {
        groups.remove(groupId)
        groupMembers.remove(groupId)
        emitGroups()
    }

    override fun observeVaultConfig(): Flow<PrivateVaultConfigEntity?> = vaultFlow

    override suspend fun getVaultConfig(): PrivateVaultConfigEntity? = vaultConfig

    override suspend fun upsertVaultConfig(config: PrivateVaultConfigEntity) {
        vaultConfig = config
        vaultFlow.value = config
    }

    override fun observeReminders(): Flow<List<AfterCallReminderEntity>> = remindersFlow

    override suspend fun getReminderById(id: String): AfterCallReminderEntity? = reminders[id]

    override suspend fun upsertReminder(entity: AfterCallReminderEntity) {
        reminders[entity.id] = entity
        emitReminders()
    }

    override suspend fun markReminderTriggered(id: String) {
        reminders[id]?.let { reminders[id] = it.copy(isTriggered = true) }
        emitReminders()
    }

    override suspend fun deleteReminder(id: String) {
        reminders.remove(id)
        emitReminders()
    }

    private fun emitReminders() {
        remindersFlow.value = reminders.values
            .filter { !it.isTriggered }
            .sortedBy { it.remindAtMillis }
    }

    private fun emitGroups() {
        groupsFlow.value = groups.values
            .sortedByDescending { it.createdAtMillis }
            .map { GroupWithMembers(it, groupMembers[it.id].orEmpty()) }
    }

    private fun emitConversations() {
        fun mapItem(conv: ConversationEntity): ConversationWithParticipants {
            val convParticipants = refs.filter { it.conversationId == conv.id }
                .mapNotNull { participants[it.participantId] }
            return ConversationWithParticipants(conv, convParticipants)
        }
        conversationsFlow.value = conversations.values
            .filter { !it.isArchived && !it.isTrashed && !it.isPrivate }
            .sortedWith(
                compareByDescending<ConversationEntity> { it.isPinned }
                    .thenByDescending { it.updatedAtMillis }
            )
            .map(::mapItem)
        archivedFlow.value = conversations.values
            .filter { it.isArchived && !it.isTrashed && !it.isPrivate }
            .sortedByDescending { it.updatedAtMillis }
            .map(::mapItem)
        trashedFlow.value = conversations.values
            .filter { it.isTrashed && !it.isPrivate }
            .sortedByDescending { it.trashedAtMillis ?: 0L }
            .map(::mapItem)
        privateFlow.value = conversations.values
            .filter { it.isPrivate && !it.isTrashed }
            .sortedByDescending { it.updatedAtMillis }
            .map(::mapItem)
    }
}

class FakeSmsTelephonyDataSource : SmsTelephonyDataSource {
    val providerMessages = mutableListOf<TelephonySmsRecord>()
    val providerMms = mutableListOf<TelephonyMmsRecord>()
    val sentCalls = mutableListOf<Triple<String, String, Long?>>()
    val readThreads = mutableListOf<Long>()
    val deletedThreads = mutableListOf<Long>()
    var nextSendFailure: Throwable? = null
    var nextFetchFailure: Throwable? = null

    override suspend fun fetchMessagesSince(sinceTimestampMillis: Long): List<TelephonySmsRecord> {
        nextFetchFailure?.let { throw it }
        return providerMessages.filter { it.timestampMillis > sinceTimestampMillis }
            .sortedBy { it.timestampMillis }
    }

    override suspend fun fetchMmsSince(sinceTimestampMillis: Long): List<TelephonyMmsRecord> {
        nextFetchFailure?.let { throw it }
        return providerMms.filter { it.timestampMillis > sinceTimestampMillis }
            .sortedBy { it.timestampMillis }
    }

    override suspend fun fetchOlderMessages(
        threadId: Long,
        beforeTimestampMillis: Long,
        limit: Int
    ): List<TelephonySmsRecord> {
        nextFetchFailure?.let { throw it }
        return providerMessages
            .filter { it.threadId == threadId && it.timestampMillis < beforeTimestampMillis }
            .sortedByDescending { it.timestampMillis }
            .take(limit)
    }

    override suspend fun sendSms(
        address: String,
        body: String,
        threadId: Long?,
        messageId: String?,
        attemptCount: Int
    ): Long {
        nextSendFailure?.let { throw it }
        sentCalls.add(Triple(address, body, threadId))
        return threadId ?: 101L
    }

    override suspend fun markThreadRead(threadId: Long) {
        readThreads.add(threadId)
    }

    override suspend fun markThreadUnread(threadId: Long) {
        readThreads.remove(threadId)
    }

    override suspend fun deleteThread(threadId: Long) {
        deletedThreads.add(threadId)
    }

    override suspend fun insertInboxSms(
        address: String,
        body: String,
        timestampMillis: Long,
        threadId: Long?
    ): Long = 9001L
}

class FakeContactLookupRepository : ContactLookupRepository {
    val contacts = LinkedHashMap<String, Participant>()

    override suspend fun resolveParticipant(address: String): Participant =
        contacts[address] ?: Participant(id = address, address = address)

    override suspend fun resolveParticipants(addresses: List<String>): Map<String, Participant> =
        addresses.associateWith { resolveParticipant(it) }
}

class FakeSmsSettingsRepository : SmsSettingsRepository {
    private val settingsFlow = MutableStateFlow(SmsSettings())

    override fun observeSettings(): Flow<SmsSettings> = settingsFlow

    override suspend fun setQuickOtpEnabled(enabled: Boolean): SmsResult<Unit> {
        settingsFlow.value = settingsFlow.value.copy(quickOtpEnabled = enabled)
        return SmsResult.Success(Unit)
    }

    override suspend fun setColoredAvatarsEnabled(enabled: Boolean): SmsResult<Unit> {
        settingsFlow.value = settingsFlow.value.copy(coloredAvatarsEnabled = enabled)
        return SmsResult.Success(Unit)
    }

    override suspend fun setAfterCallEnabled(enabled: Boolean): SmsResult<Unit> {
        settingsFlow.value = settingsFlow.value.copy(afterCallEnabled = enabled)
        return SmsResult.Success(Unit)
    }

    override suspend fun setDeliveryReportsEnabled(enabled: Boolean): SmsResult<Unit> {
        settingsFlow.value = settingsFlow.value.copy(deliveryReportsEnabled = enabled)
        return SmsResult.Success(Unit)
    }

    override suspend fun setAutoDeleteOtpEnabled(enabled: Boolean): SmsResult<Unit> {
        settingsFlow.value = settingsFlow.value.copy(autoDeleteOtpEnabled = enabled)
        return SmsResult.Success(Unit)
    }

    override suspend fun setSwipeLeftAction(action: SmsSwipeAction): SmsResult<Unit> {
        settingsFlow.value = settingsFlow.value.copy(swipeLeftAction = action)
        return SmsResult.Success(Unit)
    }

    override suspend fun setSwipeRightAction(action: SmsSwipeAction): SmsResult<Unit> {
        settingsFlow.value = settingsFlow.value.copy(swipeRightAction = action)
        return SmsResult.Success(Unit)
    }

    override suspend fun resetToDefaults(): SmsResult<Unit> {
        settingsFlow.value = SmsSettings()
        return SmsResult.Success(Unit)
    }
}
