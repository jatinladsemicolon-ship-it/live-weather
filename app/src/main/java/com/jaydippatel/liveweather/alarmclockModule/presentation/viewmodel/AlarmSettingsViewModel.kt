package com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.alarmclockModule.domain.model.AlarmSettings
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.ObserveAlarmSettingsUseCase
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.SaveAlarmSettingsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AlarmSettingsViewModel @Inject constructor(
    observeSettings: ObserveAlarmSettingsUseCase,
    private val saveSettings: SaveAlarmSettingsUseCase
) : ViewModel() {

    val uiState: StateFlow<AlarmSettings> = observeSettings().stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        AlarmSettings()
    )

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 1)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    fun on24HourChanged(enabled: Boolean) {
        save { it.copy(use24HourFormat = enabled) }
    }

    fun onGradualVolumeChanged(enabled: Boolean) {
        save { it.copy(increaseVolumeGradually = enabled) }
    }

    fun onVibrationChanged(enabled: Boolean) {
        save { it.copy(isVibrationEnabled = enabled) }
    }

    fun onStartWeekClicked() {
        _events.tryEmit(Event.ShowStartWeekPicker(uiState.value.startWeekDay))
    }

    fun onStartWeekSelected(day: Int) {
        save { it.copy(startWeekDay = day) }
    }

    fun onPlayGameClicked() {
        _events.tryEmit(Event.ShowPlayGameStub)
    }

    private fun save(update: (AlarmSettings) -> AlarmSettings) {
        viewModelScope.launch {
            saveSettings(update(uiState.value))
        }
    }

    sealed interface Event {
        data class ShowStartWeekPicker(val currentDay: Int) : Event
        data object ShowPlayGameStub : Event
    }
}
