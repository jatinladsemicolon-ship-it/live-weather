package com.jaydippatel.liveweather.smsModule.presentation.spam

import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsConversationUiModel

sealed interface BlockedConversationsUiState {
    data object Loading : BlockedConversationsUiState
    data object Empty : BlockedConversationsUiState
    data class Content(
        val conversations: List<SmsConversationUiModel>,
        val isSelectionMode: Boolean = false,
        val selectedIds: Set<String> = emptySet()
    ) : BlockedConversationsUiState {
        val selectedCount: Int get() = selectedIds.size
    }
}

sealed interface BlockedConversationsEvent {
    data object ActionFailed : BlockedConversationsEvent
}
