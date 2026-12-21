package com.jaydippatel.liveweather.smsModule.presentation.recycle

import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsConversationUiModel

sealed interface RecycleBinUiState {
    data object Loading : RecycleBinUiState
    data object Empty : RecycleBinUiState
    data class Content(
        val conversations: List<SmsConversationUiModel>,
        val selectedIds: Set<String> = emptySet()
    ) : RecycleBinUiState {
        val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    }
}
