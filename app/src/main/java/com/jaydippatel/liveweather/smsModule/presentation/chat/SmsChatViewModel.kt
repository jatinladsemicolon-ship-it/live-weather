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
import com.jaydippatel.liveweather.smsModule.domain.usecase.LoadOlderMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.MarkConversationReadUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObservePrivateVaultStatusUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveScheduledMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.RetryMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ScheduleMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SendMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.StarMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.TrashConversationUseCase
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
    private val blockNumberUseCase: BlockNumberUseCase,
    private val mapper: SmsChatMapper,
    checkCanReplyUseCase: CheckCanReplyUseCase
) : ViewModel() {

    val conversationId: String = savedStateHandle.get<String>(ComposeActivity.EXTRA_CONVERSATION_ID).orEmpty()
    val title: String = savedStateHandle.get<String>(ComposeActivity.EXTRA_TITLE).orEmpty()
    val recipientAddress: String = savedStateHandle.get<String>(ComposeActivity.EXTRA_RECIPIENT_ADDRESS).orEmpty()
    val isPrivateChat: Boolean = savedStateHandle.get<Boolean>(ComposeActivity.EXTRA_IS_PRIVATE) ?: false
    val canReply: Boolean = checkCanReplyUseCase(recipientAddress)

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

    private var currentLimit = SmsConstants.DEFAULT_PAGE_SIZE
    private var oldestTimestampMillis: Long? = null
    private var isLoadingOlder = false
    private var isScreenVisible = false
    private var observeJob: Job? = null

    init {
        if (conversationId.isNotBlank()) {
            markAsRead()
            observeMessages()
        } else {
            _uiState.value = SmsChatUiState.Empty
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
        if (!canReply) return
        val body = rawBody.trim()
        if (body.isEmpty() || conversationId.isBlank() || recipientAddress.isBlank()) return

        val pendingSchedule = _scheduledDraft.value
        if (pendingSchedule != null) {
            emitEvent(SmsChatEvent.ClearInput)
            _scheduledDraft.value = null
            viewModelScope.launch {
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
        viewModelScope.launch {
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

    fun toggleStar(item: SmsChatItem.MessageItem) {
        viewModelScope.launch {
            starMessageUseCase(item.id, !item.isStarred)
        }
    }

    fun blockContact() {
        val targetAddress = recipientAddress.ifBlank { title }
        if (targetAddress.isBlank()) return
        viewModelScope.launch {
            when (blockNumberUseCase(targetAddress, title.takeIf { it.isNotBlank() })) {
                is SmsResult.Success -> emitEvent(SmsChatEvent.ShowMessage(R.string.sms_chat_blocked_success))
                is SmsResult.Error -> Unit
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
}
