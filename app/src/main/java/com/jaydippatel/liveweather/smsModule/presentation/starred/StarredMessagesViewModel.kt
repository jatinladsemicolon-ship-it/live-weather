package com.jaydippatel.liveweather.smsModule.presentation.starred

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.core.TimeProvider
import com.jaydippatel.liveweather.smsModule.domain.model.Message
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveStarredMessagesUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ResolveParticipantUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.StarMessageUseCase
import com.jaydippatel.liveweather.smsModule.presentation.common.SmsListedMessageMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class StarredMessagesViewModel @Inject constructor(
    observeStarredMessagesUseCase: ObserveStarredMessagesUseCase,
    private val starMessageUseCase: StarMessageUseCase,
    private val resolveParticipantUseCase: ResolveParticipantUseCase,
    private val timeProvider: TimeProvider
) : ViewModel() {

    private val _uiState = MutableStateFlow<StarredMessagesUiState>(StarredMessagesUiState.Loading)
    val uiState: StateFlow<StarredMessagesUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<StarredMessagesEvent>()
    val events: SharedFlow<StarredMessagesEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            observeStarredMessagesUseCase().collect { messages ->
                _uiState.value = if (messages.isEmpty()) {
                    StarredMessagesUiState.Empty
                } else {
                    StarredMessagesUiState.Content(messages.map { mapMessage(it) })
                }
            }
        }
    }

    fun unstar(messageId: String) {
        viewModelScope.launch {
            if (starMessageUseCase(messageId, starred = false) is SmsResult.Error) {
                _events.emit(StarredMessagesEvent.UnstarFailed)
            }
        }
    }

    private suspend fun mapMessage(message: Message) =
        SmsListedMessageMapper.map(
            message = message,
            participant = resolveParticipantUseCase(
                if (message.isIncoming) message.senderId else message.recipientAddress
            ),
            nowMillis = timeProvider.nowMillis()
        )
}
