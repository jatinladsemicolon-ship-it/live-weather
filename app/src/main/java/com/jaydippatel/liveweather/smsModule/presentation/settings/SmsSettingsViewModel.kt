package com.jaydippatel.liveweather.smsModule.presentation.settings

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.smsModule.core.DefaultSmsRoleHelper
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObservePrivateVaultStatusUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveSmsSettingsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.UpdateSmsSettingsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SmsSettingsViewModel @Inject constructor(
    private val defaultSmsRoleHelper: DefaultSmsRoleHelper,
    private val observeSmsSettingsUseCase: ObserveSmsSettingsUseCase,
    private val updateSmsSettingsUseCase: UpdateSmsSettingsUseCase,
    private val observePrivateVaultStatusUseCase: ObservePrivateVaultStatusUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SmsSettingsUiState())
    val uiState: StateFlow<SmsSettingsUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SmsSettingsEvent>()
    val events: SharedFlow<SmsSettingsEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            observeSmsSettingsUseCase().collect { settings ->
                _uiState.update {
                    it.copy(
                        quickOtpEnabled = settings.quickOtpEnabled,
                        afterCallEnabled = settings.afterCallEnabled
                    )
                }
            }
        }
    }

    fun refreshDefaultSms() {
        _uiState.update { it.copy(isDefaultSms = defaultSmsRoleHelper.isDefaultSmsApp()) }
    }

    fun onDefaultSmsClicked() {
        refreshDefaultSms()
        if (defaultSmsRoleHelper.isDefaultSmsApp()) {
            emitEvent(SmsSettingsEvent.ShowMessage(R.string.sms_settings_already_default))
            return
        }
        emitEvent(SmsSettingsEvent.RequestDefaultSmsRole)
    }

    fun createDefaultSmsIntent(): Intent? = defaultSmsRoleHelper.createRequestDefaultSmsIntent()

    fun setColoredAvatarsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            updateSmsSettingsUseCase.setColoredAvatarsEnabled(enabled)
        }
    }

    fun setQuickOtpEnabled(enabled: Boolean) {
        viewModelScope.launch {
            updateSmsSettingsUseCase.setQuickOtpEnabled(enabled)
        }
    }

    fun setAfterCallEnabled(enabled: Boolean) {
        viewModelScope.launch {
            updateSmsSettingsUseCase.setAfterCallEnabled(enabled)
        }
    }

    fun onPrivateVaultClicked() {
        viewModelScope.launch {
            val isPinSet = observePrivateVaultStatusUseCase().firstOrNull()?.isPinSet ?: false
            emitEvent(SmsSettingsEvent.OpenPrivateVault(isPinSet))
        }
    }

    private fun emitEvent(event: SmsSettingsEvent) {
        viewModelScope.launch { _events.emit(event) }
    }
}
