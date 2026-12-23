package com.jaydippatel.liveweather.smsModule.presentation.chat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.smsModule.core.SmsConstants
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.domain.usecase.ArchiveConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.BlockNumberUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.CancelScheduledMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.CheckCanReplyUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.DeleteMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.GetConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.LoadOlderMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.MarkConversationReadUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveBlockedNumbersUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObservePrivateVaultStatusUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveScheduledMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.RetryMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SaveDraftUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ScheduleMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SendMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.StarMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.TrashConversationUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.UnblockNumberUseCase
import com.jaydippatel.liveweather.smsModule.domain.validation.SmsPhoneNormalizer
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SmsChatViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val observeMessagesUseCase: ObserveMessagesUseCase,
    private val observeScheduledMessagesUseCase: ObserveScheduledMessagesUseCase,
    observePrivateVaultStatusUseCase: ObservePrivateVaultStatusUseCase,
    private val cancelScheduledMessageUseCase: CancelScheduledMessageUseCase,
    private val loadOlderMessagesUseCase: LoadOlderMessagesUseCase,
    private val sendMessageUseCase: SendMessageUseCase,
    private val scheduleMessageUseCase: ScheduleMessageUseCase,
    private val retryMessageUseCase: RetryMessageUseCase,
    private val markConversationReadUseCase: MarkConversationReadUseCase,
    private val starMessageUseCase: StarMessageUseCase,
    private val archiveConversationUseCase: ArchiveConversationUseCase,
    private val trashConversationUseCase: TrashConversationUseCase,
    private val deleteMessagesUseCase: DeleteMessagesUseCase,
    private val getConversationUseCase: GetConversationUseCase,
    private val saveDraftUseCase: SaveDraftUseCase,
    private val blockNumberUseCase: BlockNumberUseCase,
    private val unblockNumberUseCase: UnblockNumberUseCase,
    observeBlockedNumbersUseCase: ObserveBlockedNumbersUseCase,
    private val mapper: SmsChatMapper,
    checkCanReplyUseCase: CheckCanReplyUseCase
) : ViewModel() {

    val conversationId: String = savedStateHandle.get<String>(ComposeActivity.EXTRA_CONVERSATION_ID).orEmpty()
    val title: String = savedStateHandle.get<String>(ComposeActivity.EXTRA_TITLE).orEmpty()
    val recipientAddress: String = savedStateHandle.get<String>(ComposeActivity.EXTRA_RECIPIENT_ADDRESS).orEmpty()
    val isPrivateChat: Boolean = savedStateHandle.get<Boolean>(ComposeActivity.EXTRA_IS_PRIVATE) ?: false
    val canReply: Boolean = checkCanReplyUseCase(recipientAddress)
    val dialTargetNumber: String = resolveDialTargetNumber(recipientAddress, title)
    val isDialable: Boolean get() = dialTargetNumber.isNotEmpty()

    private val blockTargetAddress: String = recipientAddress.ifBlank { title }
    private val normalizedBlockTarget: String = SmsPhoneNormalizer.normalize(blockTargetAddress)

    val isBlocked: StateFlow<Boolean> = observeBlockedNumbersUseCase()
        .map { blockedList ->
            if (normalizedBlockTarget.isEmpty()) {
                false
            } else {
                blockedList.any {
                    it.displayNumber == blockTargetAddress ||
                        SmsPhoneNormalizer.normalize(it.normalizedNumber) == normalizedBlockTarget
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = false
        )

    val isVaultPinSet: StateFlow<Boolean?> = observePrivateVaultStatusUseCase()
        .map { it.isPinSet }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null
        )

    private val _uiState = MutableStateFlow<SmsChatUiState>(SmsChatUiState.Loading)
    val uiState: StateFlow<SmsChatUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SmsChatEvent>()
    val events: SharedFlow<SmsChatEvent> = _events.asSharedFlow()

    private val _scheduledDraft = MutableStateFlow<ScheduledDraftUiModel?>(null)
    val scheduledDraft: StateFlow<ScheduledDraftUiModel?> = _scheduledDraft.asStateFlow()

    private val _selectionState = MutableStateFlow(SmsChatSelectionState())
    val selectionState: StateFlow<SmsChatSelectionState> = _selectionState.asStateFlow()

    private val _initialDraftText = MutableStateFlow<String?>(null)
    val initialDraftText: StateFlow<String?> = _initialDraftText.asStateFlow()

    private var lastPersistedDraft: String? = null
    private var draftLoaded = false
    private var currentLimit = SmsConstants.DEFAULT_PAGE_SIZE
    private var oldestTimestampMillis: Long? = null
    private var isLoadingOlder = false
    private var isScreenVisible = false
    private var observeJob: Job? = null

    init {
        if (conversationId.isNotBlank()) {
            markAsRead()
            observeMessages()
            loadSavedDraft()
        } else {
            _uiState.value = SmsChatUiState.Empty
        }
    }

    private fun loadSavedDraft() {
        viewModelScope.launch {
            val conversation = (getConversationUseCase(conversationId) as? SmsResult.Success)?.data
            val draft = conversation?.draftText?.trim()?.takeIf { it.isNotEmpty() }
            lastPersistedDraft = draft
            draftLoaded = true
            _initialDraftText.value = draft
        }
    }

    fun saveDraft(rawText: String?) {
        if (conversationId.isBlank() || !canReply || isBlocked.value) return
        val clean = rawText?.trim()?.takeIf { it.isNotEmpty() }
        if (draftLoaded && clean == lastPersistedDraft) return
        if (!draftLoaded && clean == null) return
        lastPersistedDraft = clean
        viewModelScope.launch {
            saveDraftUseCase(conversationId, clean)
        }
    }

    fun setScheduledTime(scheduledAtMillis: Long) {
        if (scheduledAtMillis <= System.currentTimeMillis()) {
            emitEvent(SmsChatEvent.ShowMessage(R.string.sms_chat_schedule_must_be_future))
            return
        }
        val formatted = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
            .format(Date(scheduledAtMillis))
        _scheduledDraft.value = ScheduledDraftUiModel(
            scheduledAtMillis = scheduledAtMillis,
            formattedDateTime = formatted
        )
    }

    fun clearScheduledTime() {
        _scheduledDraft.value = null
    }

    fun sendMessage(rawBody: String) {
        if (!canReply || isBlocked.value) return
        val body = rawBody.trim()
        if (body.isEmpty() || conversationId.isBlank() || recipientAddress.isBlank()) return

        val pendingSchedule = _scheduledDraft.value
        if (pendingSchedule != null) {
            emitEvent(SmsChatEvent.ClearInput)
            _scheduledDraft.value = null
            lastPersistedDraft = null
            viewModelScope.launch {
                saveDraftUseCase(conversationId, null)
                when (
                    scheduleMessageUseCase(
                        conversationId = conversationId,
                        recipientAddress = recipientAddress,
                        body = body,
                        scheduledAtMillis = pendingSchedule.scheduledAtMillis
                    )
                ) {
                    is SmsResult.Success -> {
                        emitEvent(
                            SmsChatEvent.ShowFormattedMessage(
                                R.string.sms_chat_scheduled_success_fmt,
                                pendingSchedule.formattedDateTime
                            )
                        )
                    }
                    is SmsResult.Error -> {
                        emitEvent(SmsChatEvent.ShowMessage(R.string.sms_chat_schedule_failed))
                    }
                }
            }
            return
        }

        emitEvent(SmsChatEvent.ClearInput)
        lastPersistedDraft = null
        viewModelScope.launch {
            saveDraftUseCase(conversationId, null)
            when (
                sendMessageUseCase(
                    conversationId = conversationId,
                    recipientAddress = recipientAddress,
                    body = body
                )
            ) {
                is SmsResult.Success -> Unit
                is SmsResult.Error -> emitEvent(SmsChatEvent.ShowMessage(R.string.sms_chat_send_failed))
            }
        }
    }

    fun retryMessage(messageId: String) {
        viewModelScope.launch {
            when (retryMessageUseCase(messageId)) {
                is SmsResult.Success -> Unit
                is SmsResult.Error -> emitEvent(SmsChatEvent.ShowMessage(R.string.sms_chat_send_failed))
            }
        }
    }

    fun loadOlderMessages() {
        val beforeMillis = oldestTimestampMillis ?: return
        if (isLoadingOlder || conversationId.isBlank()) return

        isLoadingOlder = true
        viewModelScope.launch {
            when (val result = loadOlderMessagesUseCase(conversationId, beforeMillis)) {
                is SmsResult.Success -> {
                    if (result.data.isNotEmpty()) {
                        currentLimit += result.data.size
                        observeMessages()
                    }
                }
                is SmsResult.Error -> Unit
            }
            isLoadingOlder = false
        }
    }

    fun enterSelectionMode(messageId: String) {
        if (messageId.isBlank()) return
        _selectionState.value = SmsChatSelectionState(
            isActive = true,
            selectedIds = setOf(messageId)
        )
    }

    fun toggleSelection(messageId: String) {
        val current = _selectionState.value.selectedIds
        val updated = if (messageId in current) current - messageId else current + messageId
        _selectionState.value = if (updated.isEmpty()) {
            SmsChatSelectionState()
        } else {
            SmsChatSelectionState(isActive = true, selectedIds = updated)
        }
    }

    fun selectAll() {
        val content = _uiState.value as? SmsChatUiState.Content ?: return
        val allIds = content.items
            .filterIsInstance<SmsChatItem.MessageItem>()
            .map { it.id }
            .toSet()
        if (allIds.isEmpty()) return
        _selectionState.value = SmsChatSelectionState(isActive = true, selectedIds = allIds)
    }

    fun areAllMessagesSelected(): Boolean {
        val content = _uiState.value as? SmsChatUiState.Content ?: return false
        val allIds = content.items
            .filterIsInstance<SmsChatItem.MessageItem>()
            .map { it.id }
            .toSet()
        return allIds.isNotEmpty() && _selectionState.value.selectedIds.containsAll(allIds)
    }

    fun toggleSelectAll() {
        if (areAllMessagesSelected()) {
            clearSelection()
        } else {
            selectAll()
        }
    }

    fun clearSelection() {
        _selectionState.value = SmsChatSelectionState()
    }

    fun getSelectedMessages(): List<SmsChatItem.MessageItem> {
        val content = _uiState.value as? SmsChatUiState.Content ?: return emptyList()
        val ids = _selectionState.value.selectedIds
        if (ids.isEmpty()) return emptyList()
        return content.items
            .filterIsInstance<SmsChatItem.MessageItem>()
            .filter { it.id in ids }
            .sortedBy { it.createdAtMillis }
    }

    fun starSelectedMessages() {
        val selected = getSelectedMessages().filter { !it.isScheduled }
        if (selected.isEmpty()) return
        val targetStarred = selected.any { !it.isStarred }
        clearSelection()
        viewModelScope.launch {
            selected.forEach { message ->
                if (message.isStarred != targetStarred) {
                    starMessageUseCase(message.id, targetStarred)
                }
            }
            emitEvent(
                SmsChatEvent.ShowMessage(
                    if (targetStarred) R.string.sms_chat_action_star else R.string.sms_chat_action_unstar
                )
            )
        }
    }

    fun deleteSelectedMessages() {
        val ids = _selectionState.value.selectedIds
        if (ids.isEmpty()) return
        val scheduledRawIds = ids.filter { it.startsWith("sched_") }.map { it.removePrefix("sched_") }
        val messageIds = ids.filterNot { it.startsWith("sched_") }
        clearSelection()
        viewModelScope.launch {
            var hadError = false
            scheduledRawIds.forEach { rawId ->
                if (cancelScheduledMessageUseCase(rawId) is SmsResult.Error) {
                    hadError = true
                }
            }
            if (messageIds.isNotEmpty() && deleteMessagesUseCase(messageIds) is SmsResult.Error) {
                hadError = true
            }
            emitEvent(
                SmsChatEvent.ShowMessage(
                    if (hadError) R.string.sms_chat_delete_failed else R.string.sms_chat_deleted_success
                )
            )
        }
    }

    fun deleteMessage(messageId: String) {
        if (messageId.isBlank()) return
        viewModelScope.launch {
            val result = deleteMessagesUseCase(listOf(messageId))
            emitEvent(
                SmsChatEvent.ShowMessage(
                    if (result is SmsResult.Error) R.string.sms_chat_delete_failed else R.string.sms_chat_deleted_success
                )
            )
        }
    }

    fun forwardTextTo(targetAddress: String, body: String) {
        val cleanAddress = targetAddress.trim()
        val cleanBody = body.trim()
        if (cleanAddress.isBlank() || cleanBody.isBlank()) return
        val targetConversationId = cleanAddress.filter { it.isDigit() || it == '+' }.ifBlank { cleanAddress }
        viewModelScope.launch {
            when (
                sendMessageUseCase(
                    conversationId = targetConversationId,
                    recipientAddress = cleanAddress,
                    body = cleanBody
                )
            ) {
                is SmsResult.Success -> emitEvent(SmsChatEvent.ShowMessage(R.string.sms_chat_forwarded_success))
                is SmsResult.Error -> emitEvent(SmsChatEvent.ShowMessage(R.string.sms_chat_send_failed))
            }
        }
    }

    fun toggleStar(item: SmsChatItem.MessageItem) {
        viewModelScope.launch {
            starMessageUseCase(item.id, !item.isStarred)
        }
    }

    fun blockContact() {
        val targetAddress = blockTargetAddress
        if (targetAddress.isBlank()) return
        viewModelScope.launch {
            when (blockNumberUseCase(targetAddress, title.takeIf { it.isNotBlank() })) {
                is SmsResult.Success -> emitEvent(SmsChatEvent.ShowMessage(R.string.sms_chat_blocked_success))
                is SmsResult.Error -> emitEvent(SmsChatEvent.ShowMessage(R.string.sms_profile_action_failed))
            }
        }
    }

    fun unblockContact() {
        val targetAddress = blockTargetAddress
        if (targetAddress.isBlank()) return
        viewModelScope.launch {
            when (unblockNumberUseCase(targetAddress)) {
                is SmsResult.Success -> emitEvent(SmsChatEvent.ShowMessage(R.string.sms_profile_unblocked_success))
                is SmsResult.Error -> emitEvent(SmsChatEvent.ShowMessage(R.string.sms_profile_action_failed))
            }
        }
    }

    fun archiveConversation() {
        if (conversationId.isBlank()) return
        viewModelScope.launch {
            archiveConversationUseCase(conversationId, archived = true)
            emitEvent(SmsChatEvent.CloseScreen)
        }
    }

    fun trashConversation() {
        if (conversationId.isBlank()) return
        viewModelScope.launch {
            trashConversationUseCase(conversationId)
            emitEvent(SmsChatEvent.CloseScreen)
        }
    }

    fun onScreenResumed() {
        isScreenVisible = true
        if (conversationId.isNotBlank()) {
            markAsRead()
        }
    }

    fun onScreenPaused() {
        isScreenVisible = false
    }

    private fun markAsRead() {
        viewModelScope.launch {
            markConversationReadUseCase(conversationId)
        }
    }

    fun cancelScheduledMessage(scheduledItemId: String) {
        val rawId = scheduledItemId.removePrefix("sched_")
        if (rawId.isBlank()) return
        viewModelScope.launch {
            when (cancelScheduledMessageUseCase(rawId)) {
                is SmsResult.Success -> emitEvent(SmsChatEvent.ShowMessage(R.string.sms_scheduled_cancelled))
                is SmsResult.Error -> emitEvent(SmsChatEvent.ShowMessage(R.string.sms_scheduled_cancel_failed))
            }
        }
    }

    fun sendScheduledMessageNow(item: SmsChatItem.MessageItem) {
        if (!item.isScheduled) return
        val rawId = item.id.removePrefix("sched_")
        if (rawId.isBlank() || conversationId.isBlank() || recipientAddress.isBlank()) return
        viewModelScope.launch {
            when (cancelScheduledMessageUseCase(rawId)) {
                is SmsResult.Success -> {
                    when (
                        sendMessageUseCase(
                            conversationId = conversationId,
                            recipientAddress = recipientAddress,
                            body = item.body
                        )
                    ) {
                        is SmsResult.Success -> Unit
                        is SmsResult.Error -> emitEvent(SmsChatEvent.ShowMessage(R.string.sms_chat_send_failed))
                    }
                }
                is SmsResult.Error -> emitEvent(SmsChatEvent.ShowMessage(R.string.sms_chat_send_failed))
            }
        }
    }

    private fun observeMessages() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            combine(
                observeMessagesUseCase(conversationId, currentLimit),
                observeScheduledMessagesUseCase()
            ) { messages, scheduled ->
                oldestTimestampMillis = messages.minOfOrNull { it.createdAtMillis }
                if (isScreenVisible && messages.any { !it.isRead }) {
                    markAsRead()
                }
                val conversationScheduled = scheduled.filter {
                    it.conversationId == conversationId && !it.isDispatched
                }
                mapper.map(messages, conversationScheduled)
            }.collect { items ->
                _uiState.value = if (items.isEmpty()) {
                    SmsChatUiState.Empty
                } else {
                    SmsChatUiState.Content(items = items)
                }
            }
        }
    }

    private fun emitEvent(event: SmsChatEvent) {
        viewModelScope.launch {
            _events.emit(event)
        }
    }

    private companion object {
        val NON_DIAL_CHARS = Regex("[^0-9+*#]")
        const val MIN_DIAL_DIGITS = 3

        fun resolveDialTargetNumber(recipientAddress: String, title: String): String {
            val parts = recipientAddress
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
            val candidate = when {
                parts.size == 1 -> parts.first()
                parts.isEmpty() -> title.trim()
                else -> return ""
            }
            if (candidate.isBlank() || candidate.any { it.isLetter() }) return ""
            val sanitized = candidate.replace(NON_DIAL_CHARS, "")
            return if (sanitized.count { it.isDigit() } >= MIN_DIAL_DIGITS) sanitized else ""
        }
    }
}
