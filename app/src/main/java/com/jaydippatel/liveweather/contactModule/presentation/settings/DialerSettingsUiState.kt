package com.jaydippatel.liveweather.contactModule.presentation.settings

data class DialerSettingsUiState(
    val afterCallEnabled: Boolean = true,
    val keypadSoundEnabled: Boolean = true,
    val keypadVibrationEnabled: Boolean = true,
    val blockUnknownNumbers: Boolean = false,
    val flashOnCallEnabled: Boolean = false,
    val autoDeleteRecycleBin: Boolean = false
)
