package com.jaydippatel.liveweather.smsModule.presentation.search

import com.jaydippatel.liveweather.smsModule.presentation.common.SmsListedMessageUiModel

sealed interface SearchMessagesUiState {
    data object Prompt : SearchMessagesUiState
    data object Loading : SearchMessagesUiState
    data object Empty : SearchMessagesUiState
    data object Error : SearchMessagesUiState
    data class Content(
        val messages: List<SmsListedMessageUiModel>,
        val query: String = ""
    ) : SearchMessagesUiState
}

sealed interface SearchMessagesEvent {
    data class OpenPrivateVault(val isPinSet: Boolean) : SearchMessagesEvent
}
