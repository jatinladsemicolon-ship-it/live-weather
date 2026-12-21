package com.jaydippatel.liveweather.smsModule.presentation.defaultrole

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.smsModule.core.DefaultSmsRoleHelper
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SetDefaultSmsViewModel @Inject constructor(
    private val defaultSmsRoleHelper: DefaultSmsRoleHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SetDefaultSmsUiState(isDefaultSmsApp = defaultSmsRoleHelper.isDefaultSmsApp())
    )
    val uiState: StateFlow<SetDefaultSmsUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SetDefaultSmsEvent>()
    val events: SharedFlow<SetDefaultSmsEvent> = _events.asSharedFlow()

    private var hasCompleted = false

    fun refreshDefaultSmsStatus() {
        val isDefault = defaultSmsRoleHelper.isDefaultSmsApp()
        _uiState.update { it.copy(isDefaultSmsApp = isDefault) }
        if (isDefault) {
            completeOnce()
        }
    }

    fun onSetDefaultClicked() {
        if (_uiState.value.isRequestInProgress || _uiState.value.isDefaultSmsApp) return

        if (defaultSmsRoleHelper.isDefaultSmsApp()) {
            _uiState.update { it.copy(isDefaultSmsApp = true) }
            completeOnce()
            return
        }

        requestDefaultSms()
    }

    fun onPermissionRequiredContinue() {
        if (_uiState.value.isRequestInProgress || _uiState.value.isDefaultSmsApp) return
        requestDefaultSms()
    }

    fun onRolePickerResult() {
        val isDefault = defaultSmsRoleHelper.isDefaultSmsApp()
        _uiState.update {
            it.copy(
                isRequestInProgress = false,
                isDefaultSmsApp = isDefault
            )
        }
        if (isDefault) {
            completeOnce()
        } else {
            emitEvent(SetDefaultSmsEvent.ShowPermissionRequired)
        }
    }

    private fun requestDefaultSms() {
        val roleIntent = defaultSmsRoleHelper.createRequestDefaultSmsIntent()
        if (roleIntent == null) {
            emitEvent(SetDefaultSmsEvent.OpenDefaultAppsSettings)
            return
        }

        _uiState.update { it.copy(isRequestInProgress = true) }
        emitEvent(SetDefaultSmsEvent.LaunchRoleIntent(roleIntent))
    }

    fun onRoleLaunchFailed() {
        _uiState.update { it.copy(isRequestInProgress = false) }
        emitEvent(SetDefaultSmsEvent.ShowPermissionRequired)
    }

    private fun completeOnce() {
        if (hasCompleted) return
        hasCompleted = true
        emitEvent(SetDefaultSmsEvent.CompleteRoleGrant)
    }

    private fun emitEvent(event: SetDefaultSmsEvent) {
        viewModelScope.launch {
            _events.emit(event)
        }
    }
}
