package com.jaydippatel.liveweather.smsModule.presentation.inbox

import androidx.annotation.ColorRes
import androidx.annotation.StringRes

data class SmsConversationUiModel(
    val id: String,
    val title: String,
    val recipientAddress: String,
    val snippet: String,
    val formattedTime: String,
    val avatarUri: String?,
    @param:ColorRes val avatarColorRes: Int,
    val isUnread: Boolean,
    val isPinned: Boolean,
    val isMuted: Boolean,
    val useColoredAvatar: Boolean = true,
    val hasDraft: Boolean = false
)

sealed interface SmsInboxUiState {
    data object Loading : SmsInboxUiState
    data class Content(
        val conversations: List<SmsConversationUiModel>,
        val isSyncing: Boolean = false,
        val isSelectionMode: Boolean = false,
        val selectedIds: Set<String> = emptySet()
    ) : SmsInboxUiState {
        val selectedCount: Int get() = selectedIds.size
    }
    data class Empty(val isSyncing: Boolean = false) : SmsInboxUiState
    data object PermissionRequired : SmsInboxUiState
    data class Error(@param:StringRes val messageResId: Int) : SmsInboxUiState
}

sealed interface SmsInboxEvent {
    data object NavigateToDefaultRole : SmsInboxEvent
    data class OpenPrivateVault(val isPinSet: Boolean) : SmsInboxEvent
    data class ShowMessage(@param:StringRes val messageResId: Int) : SmsInboxEvent
}
