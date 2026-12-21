package com.jaydippatel.liveweather.smsModule.presentation.aftercall

import androidx.annotation.StringRes
import com.jaydippatel.liveweather.smsModule.presentation.chat.SmsChatItem
import com.jaydippatel.liveweather.smsModule.presentation.quickreply.QuickReplyOptionUiModel

enum class AfterCallTab {
    MESSAGES,
    QUICK_REPLY,
    REMINDER,
    MORE
}

data class AfterCallReminderUiItem(
    val id: String,
    val title: String,
    val formattedTime: String
)

data class SmsAfterCallUiState(
    val conversationId: String = "",
    val phoneNumber: String = "",
    val displayName: String = "",
    val avatarUri: String? = null,
    val selectedTab: AfterCallTab = AfterCallTab.MESSAGES,
    val messages: List<SmsChatItem> = emptyList(),
    val quickReplies: List<QuickReplyOptionUiModel> = emptyList(),
    val reminders: List<AfterCallReminderUiItem> = emptyList(),
    val isSending: Boolean = false
)

sealed interface SmsAfterCallEvent {
    data object ClearInput : SmsAfterCallEvent
    data object CloseScreen : SmsAfterCallEvent
    data class ShowMessage(@param:StringRes val messageResId: Int) : SmsAfterCallEvent
}
