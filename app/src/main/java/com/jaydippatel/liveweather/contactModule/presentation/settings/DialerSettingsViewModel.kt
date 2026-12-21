package com.jaydippatel.liveweather.contactModule.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.contactModule.domain.model.DialerSettings
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveDialerSettingsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.UpdateDialerSettingsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class DialerSettingsViewModel @Inject constructor(
    observeDialerSettingsUseCase: ObserveDialerSettingsUseCase,
    private val updateDialerSettingsUseCase: UpdateDialerSettingsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(DialerSettingsUiState())
    val uiState: StateFlow<DialerSettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeDialerSettingsUseCase().collect { settings ->
                _uiState.value = settings.toUiState()
            }
        }
    }

    fun setAfterCallEnabled(enabled: Boolean) {
        viewModelScope.launch { updateDialerSettingsUseCase.setAfterCallEnabled(enabled) }
    }

    fun setKeypadSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { updateDialerSettingsUseCase.setKeypadSoundEnabled(enabled) }
    }

    fun setKeypadVibrationEnabled(enabled: Boolean) {
        viewModelScope.launch { updateDialerSettingsUseCase.setKeypadVibrationEnabled(enabled) }
    }

    fun setBlockUnknownNumbers(enabled: Boolean) {
        viewModelScope.launch { updateDialerSettingsUseCase.setBlockUnknownNumbers(enabled) }
    }

    fun setFlashOnCallEnabled(enabled: Boolean) {
        viewModelScope.launch { updateDialerSettingsUseCase.setFlashOnCallEnabled(enabled) }
    }

    fun setAutoDeleteRecycleBin(enabled: Boolean) {
        viewModelScope.launch { updateDialerSettingsUseCase.setAutoDeleteRecycleBin(enabled) }
    }

    private fun DialerSettings.toUiState(): DialerSettingsUiState = DialerSettingsUiState(
        afterCallEnabled = afterCallEnabled,
        keypadSoundEnabled = keypadSoundEnabled,
        keypadVibrationEnabled = keypadVibrationEnabled,
        blockUnknownNumbers = blockUnknownNumbers,
        flashOnCallEnabled = flashOnCallEnabled,
        autoDeleteRecycleBin = autoDeleteRecycleBin
    )
}
