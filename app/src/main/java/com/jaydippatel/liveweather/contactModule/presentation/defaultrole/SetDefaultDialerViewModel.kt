package com.jaydippatel.liveweather.contactModule.presentation.defaultrole

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.contactModule.core.DefaultDialerRoleHelper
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
class SetDefaultDialerViewModel @Inject constructor(
    private val defaultDialerRoleHelper: DefaultDialerRoleHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SetDefaultDialerUiState(isDefaultDialer = defaultDialerRoleHelper.isDefaultDialer())
    )
    val uiState: StateFlow<SetDefaultDialerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SetDefaultDialerEvent>()
    val events: SharedFlow<SetDefaultDialerEvent> = _events.asSharedFlow()

    private var hasOpenedDialer = false

    fun refreshDefaultDialerStatus() {
        val isDefault = defaultDialerRoleHelper.isDefaultDialer()
        _uiState.update { it.copy(isDefaultDialer = isDefault) }
        if (isDefault) {
            openDialerOnce()
        }
    }

    fun onSetDefaultClicked() {
        if (_uiState.value.isRequestInProgress || _uiState.value.isDefaultDialer) return

        if (defaultDialerRoleHelper.isDefaultDialer()) {
            _uiState.update { it.copy(isDefaultDialer = true) }
            openDialerOnce()
            return
        }

        requestDefaultDialer()
    }

    fun onPermissionRequiredContinue() {
        if (_uiState.value.isRequestInProgress || _uiState.value.isDefaultDialer) return
        requestDefaultDialer()
    }

    fun onRolePickerResult() {
        val isDefault = defaultDialerRoleHelper.isDefaultDialer()
        _uiState.update {
            it.copy(
                isRequestInProgress = false,
                isDefaultDialer = isDefault
            )
        }
        if (isDefault) {
            openDialerOnce()
        } else {
            emitEvent(SetDefaultDialerEvent.ShowPermissionRequired)
        }
    }

    private fun requestDefaultDialer() {
        val roleIntent = defaultDialerRoleHelper.createRequestDefaultDialerIntent()
        if (roleIntent == null) {
            emitEvent(SetDefaultDialerEvent.OpenDefaultAppsSettings)
            return
        }

        _uiState.update { it.copy(isRequestInProgress = true) }
        emitEvent(SetDefaultDialerEvent.LaunchRoleIntent(roleIntent))
    }

    private fun openDialerOnce() {
        if (hasOpenedDialer) return
        hasOpenedDialer = true
        emitEvent(SetDefaultDialerEvent.OpenDialerHome)
    }

    fun onRoleLaunchFailed() {
        _uiState.update { it.copy(isRequestInProgress = false) }
        emitEvent(SetDefaultDialerEvent.ShowPermissionRequired)
    }

    private fun emitEvent(event: SetDefaultDialerEvent) {
        viewModelScope.launch {
            _events.emit(event)
        }
    }
}
