package com.jaydippatel.liveweather.smsModule.presentation.settings

import androidx.annotation.StringRes

data class SmsSettingsUiState(
    val isDefaultSms: Boolean = false,
    val quickOtpEnabled: Boolean = true,
    val afterCallEnabled: Boolean = false
)

sealed interface SmsSettingsEvent {
    data object RequestDefaultSmsRole : SmsSettingsEvent
    data class OpenPrivateVault(val isPinSet: Boolean) : SmsSettingsEvent
    data class ShowMessage(@param:StringRes val messageResId: Int) : SmsSettingsEvent
}
