package com.jaydippatel.liveweather.smsModule.presentation.scheduled

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.domain.model.ScheduledMessage
import com.jaydippatel.liveweather.smsModule.domain.usecase.CancelScheduledMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveScheduledMessagesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ScheduledMessagesViewModel @Inject constructor(
    observeScheduledMessagesUseCase: ObserveScheduledMessagesUseCase,
    private val cancelScheduledMessageUseCase: CancelScheduledMessageUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow<ScheduledMessagesUiState>(ScheduledMessagesUiState.Loading)
    val uiState: StateFlow<ScheduledMessagesUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ScheduledMessagesEvent>()
    val events: SharedFlow<ScheduledMessagesEvent> = _events.asSharedFlow()

    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())

    init {
        viewModelScope.launch {
            combine(
                observeScheduledMessagesUseCase(),
                _selectedIds
            ) { messages, selectedIds ->
                val activeMessages = messages.filter { !it.isDispatched }
                val validIds = activeMessages.mapTo(mutableSetOf()) { it.id }
                val activeSelected = selectedIds.intersect(validIds)
                val mapped = activeMessages.map(::mapToUiModel)
                mapped to activeSelected
            }.collect { (items, activeSelected) ->
                _uiState.value = if (items.isEmpty()) {
                    ScheduledMessagesUiState.Empty
                } else {
                    ScheduledMessagesUiState.Content(
                        items = items,
                        selectedIds = activeSelected
                    )
                }
            }
        }
    }

    fun enterSelectionMode(id: String) {
        _selectedIds.update { it + id }
    }

    fun toggleSelection(id: String) {
        _selectedIds.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun cancelScheduledMessage(id: String) {
        viewModelScope.launch {
            when (cancelScheduledMessageUseCase(id)) {
                is SmsResult.Success -> _events.emit(ScheduledMessagesEvent.ShowMessage(R.string.sms_scheduled_cancelled))
                is SmsResult.Error -> _events.emit(ScheduledMessagesEvent.ShowMessage(R.string.sms_scheduled_cancel_failed))
            }
        }
    }

    fun cancelSelected() {
        val ids = _selectedIds.value
        if (ids.isEmpty()) return
        viewModelScope.launch {
            var hadFailure = false
            ids.forEach { id ->
                if (cancelScheduledMessageUseCase(id) is SmsResult.Error) {
                    hadFailure = true
                }
            }
            clearSelection()
            val messageRes = if (hadFailure) {
                R.string.sms_scheduled_cancel_failed
            } else {
                R.string.sms_scheduled_cancelled
            }
            _events.emit(ScheduledMessagesEvent.ShowMessage(messageRes))
        }
    }

    private fun mapToUiModel(message: ScheduledMessage): ScheduledMessageUiModel {
        val formattedTime = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
            .format(Date(message.scheduledAtMillis))
        val avatarColor = AVATAR_COLORS[abs(message.recipientAddress.hashCode()) % AVATAR_COLORS.size]
        return ScheduledMessageUiModel(
            id = message.id,
            conversationId = message.conversationId,
            recipientAddress = message.recipientAddress,
            body = message.body,
            formattedScheduleTime = formattedTime,
            avatarColorRes = avatarColor
        )
    }

    private companion object {
        val AVATAR_COLORS = listOf(
            R.color.sms_avatar_purple,
            R.color.sms_avatar_pink,
            R.color.sms_avatar_blue,
            R.color.sms_avatar_orange,
            R.color.sms_avatar_red,
            R.color.sms_avatar_cyan
        )
    }
}
