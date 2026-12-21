package com.jaydippatel.liveweather.smsModule.presentation.aftercall

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.domain.usecase.BlockNumberUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.CreateAfterCallReminderUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.DeleteAfterCallReminderUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveAfterCallRemindersUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveConversationsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveQuickMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveScheduledMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ResolveParticipantUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SendMessageUseCase
import com.jaydippatel.liveweather.smsModule.presentation.chat.SmsChatMapper
import com.jaydippatel.liveweather.smsModule.presentation.quickreply.QuickReplyOptionUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SmsAfterCallViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val resolveParticipantUseCase: ResolveParticipantUseCase,
    private val observeConversationsUseCase: ObserveConversationsUseCase,
    private val observeMessagesUseCase: ObserveMessagesUseCase,
    private val observeScheduledMessagesUseCase: ObserveScheduledMessagesUseCase,
    private val observeQuickMessagesUseCase: ObserveQuickMessagesUseCase,
    private val observeAfterCallRemindersUseCase: ObserveAfterCallRemindersUseCase,
    private val createAfterCallReminderUseCase: CreateAfterCallReminderUseCase,
    private val deleteAfterCallReminderUseCase: DeleteAfterCallReminderUseCase,
    private val sendMessageUseCase: SendMessageUseCase,
    private val blockNumberUseCase: BlockNumberUseCase,
    private val chatMapper: SmsChatMapper
) : ViewModel() {

    private val rawNumber: String =
        savedStateHandle.get<String>(SmsAfterCallActivity.EXTRA_PHONE_NUMBER).orEmpty().trim()
    private val initialName: String =
        savedStateHandle.get<String>(SmsAfterCallActivity.EXTRA_CALLER_NAME).orEmpty().trim()

    private val _uiState = MutableStateFlow(
        SmsAfterCallUiState(
            phoneNumber = rawNumber,
            displayName = initialName.ifBlank { rawNumber }
        )
    )
    val uiState: StateFlow<SmsAfterCallUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SmsAfterCallEvent>()
    val events: SharedFlow<SmsAfterCallEvent> = _events.asSharedFlow()

    private var messagesJob: Job? = null

    init {
        loadCallerContext()
        observeQuickReplies()
        observeReminders()
    }

    fun selectTab(tab: AfterCallTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun sendMessage(rawBody: String) {
        val body = rawBody.trim()
        val state = _uiState.value
        if (body.isEmpty() || state.phoneNumber.isBlank() || state.isSending) return
        val convId = state.conversationId.ifBlank { sanitizedId(state.phoneNumber) }

        _uiState.update { it.copy(isSending = true) }
        viewModelScope.launch {
            when (
                sendMessageUseCase(
                    conversationId = convId,
                    recipientAddress = state.phoneNumber,
                    body = body
                )
            ) {
                is SmsResult.Success -> {
                    _events.emit(SmsAfterCallEvent.ClearInput)
                    _events.emit(SmsAfterCallEvent.ShowMessage(R.string.sms_chat_send_success))
                }
                is SmsResult.Error -> {
                    _events.emit(SmsAfterCallEvent.ShowMessage(R.string.sms_chat_send_failed))
                }
            }
            _uiState.update { it.copy(isSending = false) }
        }
    }

    fun createReminder(rawTitle: String, remindAtMillis: Long) {
        val state = _uiState.value
        val title = rawTitle.trim()
        if (title.isEmpty() || state.phoneNumber.isBlank()) return
        viewModelScope.launch {
            when (createAfterCallReminderUseCase(state.phoneNumber, title, remindAtMillis)) {
                is SmsResult.Success -> _events.emit(SmsAfterCallEvent.ShowMessage(R.string.sms_after_call_reminder_created))
                is SmsResult.Error -> _events.emit(SmsAfterCallEvent.ShowMessage(R.string.sms_after_call_reminder_failed))
            }
        }
    }

    fun deleteReminder(id: String) {
        viewModelScope.launch {
            when (deleteAfterCallReminderUseCase(id)) {
                is SmsResult.Success -> _events.emit(SmsAfterCallEvent.ShowMessage(R.string.sms_after_call_reminder_deleted))
                is SmsResult.Error -> Unit
            }
        }
    }

    fun blockContact() {
        val state = _uiState.value
        if (state.phoneNumber.isBlank()) return
        viewModelScope.launch {
            when (
                blockNumberUseCase(
                    address = state.phoneNumber,
                    contactName = state.displayName.takeIf { it != state.phoneNumber }
                )
            ) {
                is SmsResult.Success -> {
                    _events.emit(SmsAfterCallEvent.ShowMessage(R.string.sms_chat_blocked_success))
                    _events.emit(SmsAfterCallEvent.CloseScreen)
                }
                is SmsResult.Error -> Unit
            }
        }
    }

    private fun loadCallerContext() {
        if (rawNumber.isBlank()) return
        viewModelScope.launch {
            val participant = resolveParticipantUseCase(rawNumber)
            val conversations = observeConversationsUseCase().firstOrNull().orEmpty()
            val matchedConversation = conversations.firstOrNull { conv ->
                conv.participants.any { numbersMatch(it.address, rawNumber) }
            }
            val convId = matchedConversation?.id ?: sanitizedId(rawNumber)
            val resolvedName = participant.displayName
                ?.takeIf { it.isNotBlank() }
                ?: matchedConversation?.title?.takeIf { it.isNotBlank() }
                ?: initialName.ifBlank { rawNumber }
            val matchedAvatar = matchedConversation?.participants
                ?.firstOrNull { !it.isSelf }
                ?.avatarUri

            _uiState.update {
                it.copy(
                    conversationId = convId,
                    displayName = resolvedName,
                    avatarUri = participant.avatarUri ?: matchedAvatar
                )
            }
            observeMessages(convId)
        }
    }

    private fun observeMessages(conversationId: String) {
        messagesJob?.cancel()
        messagesJob = viewModelScope.launch {
            combine(
                observeMessagesUseCase(conversationId, MESSAGE_LIMIT),
                observeScheduledMessagesUseCase()
            ) { messages, scheduled ->
                val activeScheduled = scheduled.filter {
                    it.conversationId == conversationId && !it.isDispatched
                }
                chatMapper.map(messages, activeScheduled)
            }.collect { items ->
                _uiState.update { it.copy(messages = items) }
            }
        }
    }

    private fun observeQuickReplies() {
        viewModelScope.launch {
            observeQuickMessagesUseCase().collect { items ->
                val mapped = items.map {
                    QuickReplyOptionUiModel(id = it.id, text = it.text, isSelected = false)
                }
                _uiState.update { it.copy(quickReplies = mapped) }
            }
        }
    }

    private fun observeReminders() {
        viewModelScope.launch {
            val formatter = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
            observeAfterCallRemindersUseCase().collect { items ->
                val filtered = items.filter {
                    rawNumber.isBlank() || numbersMatch(it.phoneNumber, rawNumber)
                }.map {
                    AfterCallReminderUiItem(
                        id = it.id,
                        title = it.title,
                        formattedTime = formatter.format(Date(it.remindAtMillis))
                    )
                }
                _uiState.update { it.copy(reminders = filtered) }
            }
        }
    }

    private fun sanitizedId(number: String): String =
        number.filter { it.isDigit() || it == '+' }.ifBlank { number }

    private fun numbersMatch(left: String, right: String): Boolean {
        val leftDigits = left.filter { it.isDigit() }.let { if (it.length > 10) it.takeLast(10) else it }
        val rightDigits = right.filter { it.isDigit() }.let { if (it.length > 10) it.takeLast(10) else it }
        return leftDigits.isNotEmpty() && leftDigits == rightDigits
    }

    private companion object {
        const val MESSAGE_LIMIT = 20
    }
}
