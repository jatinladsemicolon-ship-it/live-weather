package com.jaydippatel.liveweather.smsModule.presentation.defaultrole

import android.content.Intent
import androidx.annotation.StringRes

data class SetDefaultSmsUiState(
    val isRequestInProgress: Boolean = false,
    val isDefaultSmsApp: Boolean = false
)

sealed interface SetDefaultSmsEvent {
    data object ShowPermissionRequired : SetDefaultSmsEvent
    data class LaunchRoleIntent(val intent: Intent) : SetDefaultSmsEvent
    data object OpenDefaultAppsSettings : SetDefaultSmsEvent
    data object CompleteRoleGrant : SetDefaultSmsEvent
    data class ShowMessage(@param:StringRes val messageResId: Int) : SetDefaultSmsEvent
}
