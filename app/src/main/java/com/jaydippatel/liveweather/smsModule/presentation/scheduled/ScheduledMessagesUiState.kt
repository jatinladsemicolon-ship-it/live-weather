package com.jaydippatel.liveweather.smsModule.presentation.scheduled

import androidx.annotation.ColorRes
import androidx.annotation.StringRes

data class ScheduledMessageUiModel(
    val id: String,
    val conversationId: String,
    val recipientAddress: String,
    val body: String,
    val formattedScheduleTime: String,
    @param:ColorRes val avatarColorRes: Int
)

sealed interface ScheduledMessagesUiState {
    data object Loading : ScheduledMessagesUiState
    data object Empty : ScheduledMessagesUiState
    data class Content(
        val items: List<ScheduledMessageUiModel>,
        val selectedIds: Set<String> = emptySet()
    ) : ScheduledMessagesUiState {
        val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    }
}

sealed interface ScheduledMessagesEvent {
    data class ShowMessage(@param:StringRes val messageResId: Int) : ScheduledMessagesEvent
}
