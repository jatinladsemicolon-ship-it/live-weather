package com.jaydippatel.liveweather.contactModule.presentation.defaultrole

import android.content.Intent

data class SetDefaultDialerUiState(
    val isRequestInProgress: Boolean = false,
    val isDefaultDialer: Boolean = false
)

sealed interface SetDefaultDialerEvent {
    data object ShowPermissionRequired : SetDefaultDialerEvent
    data class LaunchRoleIntent(val intent: Intent) : SetDefaultDialerEvent
    data object OpenDefaultAppsSettings : SetDefaultDialerEvent
    data object OpenDialerHome : SetDefaultDialerEvent
}
