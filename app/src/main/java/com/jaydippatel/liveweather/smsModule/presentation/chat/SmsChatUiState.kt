package com.jaydippatel.liveweather.smsModule.presentation.chat

import androidx.annotation.StringRes
import com.jaydippatel.liveweather.smsModule.domain.model.MessageStatus

sealed interface SmsChatItem {
    val id: String

    data class DateHeader(
        override val id: String,
        val dateLabel: String
    ) : SmsChatItem

    data class MessageItem(
        override val id: String,
        val body: String,
        val formattedTime: String,
        val showTimestamp: Boolean,
        val isIncoming: Boolean,
        val status: MessageStatus,
        val isStarred: Boolean,
        val isScheduled: Boolean = false,
        val scheduledTimeLabel: String? = null,
        val createdAtMillis: Long = 0L,
        val otpCode: String? = null
    ) : SmsChatItem
}

data class SmsChatSelectionState(
    val isActive: Boolean = false,
    val selectedIds: Set<String> = emptySet()
) {
    val selectedCount: Int get() = selectedIds.size
}

data class ScheduledDraftUiModel(
    val scheduledAtMillis: Long,
    val formattedDateTime: String
)

sealed interface SmsChatUiState {
    data object Loading : SmsChatUiState
    data object Empty : SmsChatUiState
    data class Content(
        val items: List<SmsChatItem>,
        val isLoadingOlder: Boolean = false
    ) : SmsChatUiState
}

sealed interface SmsChatEvent {
    data object ClearInput : SmsChatEvent
    data object CloseScreen : SmsChatEvent
    data class ShowMessage(@param:StringRes val messageResId: Int) : SmsChatEvent
    data class ShowFormattedMessage(
        @param:StringRes val messageResId: Int,
        val arg: String
    ) : SmsChatEvent
}
