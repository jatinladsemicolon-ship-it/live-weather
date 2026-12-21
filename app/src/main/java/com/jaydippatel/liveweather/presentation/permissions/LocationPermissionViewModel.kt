package com.jaydippatel.liveweather.presentation.permissions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.presentation.splash.SplashViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LocationPermissionViewModel @Inject constructor(
    private val appPreferences: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(LocationPermissionUiState())
    val uiState: StateFlow<LocationPermissionUiState> = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<LocationPermissionUiEvent>()
    val uiEvent: SharedFlow<LocationPermissionUiEvent> = _uiEvent.asSharedFlow()

    private var lastCheckedGpsState: Boolean = true

    fun onUseMyLocationClicked(
        hasForegroundPermission: Boolean,
        hasBackgroundPermission: Boolean,
        shouldShowPermissionRationale: Boolean,
        isLocationServiceEnabled: Boolean
    ) {
        lastCheckedGpsState = isLocationServiceEnabled
        viewModelScope.launch {
            if (hasForegroundPermission) {
                when {
                    !hasBackgroundPermission -> {
                        _uiState.update { it.copy(showBackgroundLocationDialog = true) }
                    }
                    !isLocationServiceEnabled -> {
                        _uiState.update { it.copy(showLocationServicesDialog = true) }
                    }
                    else -> {
                        markLocationOnboardingShown()
                        _uiEvent.emit(LocationPermissionUiEvent.NavigateToMain)
                    }
                }
            } else {
                val permissionRequestedBefore = appPreferences
                    .getBoolean(KEY_LOCATION_PERMISSION_REQUESTED, false)
                    .first()
                if (permissionRequestedBefore && !shouldShowPermissionRationale) {
                    _uiEvent.emit(LocationPermissionUiEvent.OpenAppSettings)
                } else {
                    appPreferences.putBoolean(KEY_LOCATION_PERMISSION_REQUESTED, true)
                    _uiEvent.emit(LocationPermissionUiEvent.RequestLocationPermissions)
                }
            }
        }
    }

    fun onPermissionResult(
        foregroundGranted: Boolean,
        backgroundGranted: Boolean,
        isLocationServiceEnabled: Boolean
    ) {
        lastCheckedGpsState = isLocationServiceEnabled
        viewModelScope.launch {
            when {
                !foregroundGranted -> {
                    val denialCount = appPreferences
                        .getInt(KEY_LOCATION_PERMISSION_DENIAL_COUNT, 0)
                        .first()
                        .inc()
                        .coerceAtMost(MAX_LOCATION_PERMISSION_DENIALS)
                    appPreferences.putInt(KEY_LOCATION_PERMISSION_DENIAL_COUNT, denialCount)
                    if (denialCount >= MAX_LOCATION_PERMISSION_DENIALS) {
                        markLocationOnboardingShown()
                        _uiEvent.emit(LocationPermissionUiEvent.NavigateToSearch)
                    }
                }
                else -> {
                    appPreferences.putInt(KEY_LOCATION_PERMISSION_DENIAL_COUNT, 0)
                    when {
                        !backgroundGranted -> {
                            _uiState.update { it.copy(showBackgroundLocationDialog = true) }
                        }
                        !isLocationServiceEnabled -> {
                            _uiState.update { it.copy(showLocationServicesDialog = true) }
                        }
                        else -> {
                            markLocationOnboardingShown()
                            _uiEvent.emit(LocationPermissionUiEvent.NavigateToMain)
                        }
                    }
                }
            }
        }
    }

    fun onSearchManuallyClicked() {
        viewModelScope.launch {
            markLocationOnboardingShown()
            _uiEvent.emit(LocationPermissionUiEvent.NavigateToSearch)
        }
    }

    fun onTurnOnGpsFromDialogClicked() {
        viewModelScope.launch {
            _uiState.update { it.copy(showLocationServicesDialog = false) }
            _uiEvent.emit(LocationPermissionUiEvent.OpenLocationSourceSettings)
        }
    }

    fun onSearchManuallyFromGpsDialogClicked() {
        viewModelScope.launch {
            _uiState.update { it.copy(showLocationServicesDialog = false) }
            markLocationOnboardingShown()
            _uiEvent.emit(LocationPermissionUiEvent.NavigateToSearch)
        }
    }

    fun onGrantInSettingsClicked() {
        viewModelScope.launch {
            _uiState.update { it.copy(showBackgroundLocationDialog = false) }
            _uiEvent.emit(LocationPermissionUiEvent.OpenBackgroundLocationSettings)
        }
    }

    fun onContinueToAppClicked(isLocationServiceEnabled: Boolean) {
        lastCheckedGpsState = isLocationServiceEnabled
        viewModelScope.launch {
            _uiState.update { it.copy(showBackgroundLocationDialog = false) }
            if (!isLocationServiceEnabled) {
                // If physical GPS is turned OFF, prompt Location Services Disabled Dialog next
                _uiState.update { it.copy(showLocationServicesDialog = true) }
            } else {
                markLocationOnboardingShown()
                _uiEvent.emit(LocationPermissionUiEvent.NavigateToMain)
            }
        }
    }

    fun onSettingsDialogDismissed() {
        _uiState.update {
            it.copy(
                showSettingsDialog = false,
                showBackgroundLocationDialog = false,
                showLocationServicesDialog = false
            )
        }
    }

    fun onReturnedFromSettings(
        foregroundGranted: Boolean,
        backgroundGranted: Boolean,
        isLocationServiceEnabled: Boolean
    ) {
        viewModelScope.launch {
            if (foregroundGranted) {
                appPreferences.putInt(KEY_LOCATION_PERMISSION_DENIAL_COUNT, 0)
            }
            when {
                !foregroundGranted -> {
                    // Permission not granted in Settings -> stay on LocationPermission screen
                }
                !backgroundGranted && !_uiState.value.showLocationServicesDialog -> {
                    // Return from settings without background permission -> check GPS
                    if (!isLocationServiceEnabled) {
                        _uiState.update { it.copy(showLocationServicesDialog = true) }
                    } else {
                        markLocationOnboardingShown()
                        _uiEvent.emit(LocationPermissionUiEvent.NavigateToMain)
                    }
                }
                !isLocationServiceEnabled -> {
                    _uiState.update { it.copy(showLocationServicesDialog = true) }
                }
                else -> {
                    markLocationOnboardingShown()
                    _uiEvent.emit(LocationPermissionUiEvent.NavigateToMain)
                }
            }
        }
    }

    private suspend fun markLocationOnboardingShown() {
        appPreferences.putBoolean(SplashViewModel.KEY_LOCATION_ONBOARDING_SHOWN, true)
    }

    private companion object {
        const val KEY_LOCATION_PERMISSION_REQUESTED = "location_permission_requested"
        const val KEY_LOCATION_PERMISSION_DENIAL_COUNT = "location_permission_denial_count"
        const val MAX_LOCATION_PERMISSION_DENIALS = 2
    }
}
