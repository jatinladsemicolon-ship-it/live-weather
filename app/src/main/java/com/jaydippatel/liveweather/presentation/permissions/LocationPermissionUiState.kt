package com.jaydippatel.liveweather.presentation.permissions

data class LocationPermissionUiState(
    val showSettingsDialog: Boolean = false,
    val showBackgroundLocationDialog: Boolean = false,
    val showLocationServicesDialog: Boolean = false
)

sealed interface LocationPermissionUiEvent {
    data object RequestLocationPermissions : LocationPermissionUiEvent
    data object NavigateToMain : LocationPermissionUiEvent
    data object NavigateToSearch : LocationPermissionUiEvent
    data object ShowPermissionDeniedMessage : LocationPermissionUiEvent
    data object OpenAppSettings : LocationPermissionUiEvent
    data object OpenBackgroundLocationSettings : LocationPermissionUiEvent
    data object OpenLocationSourceSettings : LocationPermissionUiEvent
}
