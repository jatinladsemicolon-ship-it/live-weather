package com.jaydippatel.liveweather.smsModule.presentation.group

data class GroupChatMessageUi(
    val id: String,
    val body: String,
    val time: String,
    val isIncoming: Boolean
)

data class GroupChatUiState(
    val title: String,
    val messages: List<GroupChatMessageUi> = emptyList(),
    val isSending: Boolean = false
)

sealed interface GroupChatEvent {
    data object MessageSent : GroupChatEvent
    data object SendFailed : GroupChatEvent
    data object GroupClosed : GroupChatEvent
}
