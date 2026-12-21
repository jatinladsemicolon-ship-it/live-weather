package com.jaydippatel.liveweather.smsModule.presentation.profile

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.jaydippatel.liveweather.R

data class ProfileUiState(
    val displayName: String = "",
    val phoneNumber: String = "",
    val isSavedContact: Boolean = false,
    val avatarUri: String? = null,
    @param:ColorRes val avatarColorRes: Int = R.color.sms_avatar_purple,
    val notificationsEnabled: Boolean = true,
    val isBlocked: Boolean = false,
    val isArchived: Boolean = false,
    val isPrivate: Boolean = false
)

sealed interface ProfileEvent {
    data object CloseConversationFlow : ProfileEvent
    data class ShowMessage(@param:StringRes val messageResId: Int) : ProfileEvent
}
