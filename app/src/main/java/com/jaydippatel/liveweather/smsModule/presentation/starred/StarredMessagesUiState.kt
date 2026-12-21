package com.jaydippatel.liveweather.smsModule.presentation.starred

import com.jaydippatel.liveweather.smsModule.presentation.common.SmsListedMessageUiModel

sealed interface StarredMessagesUiState {
    data object Loading : StarredMessagesUiState
    data object Empty : StarredMessagesUiState
    data class Content(val messages: List<SmsListedMessageUiModel>) : StarredMessagesUiState
}

sealed interface StarredMessagesEvent {
    data object UnstarFailed : StarredMessagesEvent
}
