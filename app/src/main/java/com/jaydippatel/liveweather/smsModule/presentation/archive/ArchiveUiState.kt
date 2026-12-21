package com.jaydippatel.liveweather.smsModule.presentation.archive

import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsConversationUiModel

sealed interface ArchiveUiState {
    data object Loading : ArchiveUiState
    data object Empty : ArchiveUiState
    data class Content(
        val conversations: List<SmsConversationUiModel>,
        val selectedIds: Set<String> = emptySet()
    ) : ArchiveUiState {
        val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    }
}
