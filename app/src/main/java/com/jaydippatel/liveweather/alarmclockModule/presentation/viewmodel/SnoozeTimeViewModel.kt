package com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.presentation.snooze.SnoozeOption
import com.jaydippatel.liveweather.alarmclockModule.presentation.snooze.SnoozeTimeUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class SnoozeTimeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val presets = listOf(
        SnoozeOption(1),
        SnoozeOption(5),
        SnoozeOption(10),
        SnoozeOption(30),
        SnoozeOption(minutes = CUSTOM_MINUTES, isCustom = true)
    )
    private val presetMinutes = presets.filterNot { it.isCustom }.map { it.minutes }.toSet()

    private val initialMinutes = savedStateHandle.get<Int>(EXTRA_CURRENT_MINUTES)
        ?: Alarm.DEFAULT_SNOOZE_MINUTES

    private val _uiState = MutableStateFlow(
        SnoozeTimeUiState(
            options = presets,
            selectedMinutes = initialMinutes,
            isCustomSelected = initialMinutes !in presetMinutes
        )
    )
    val uiState: StateFlow<SnoozeTimeUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 1)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    fun onOptionSelected(option: SnoozeOption) {
        if (option.isCustom) {
            _uiState.update { it.copy(isCustomSelected = true) }
            _events.tryEmit(Event.ShowCustomPicker(_uiState.value.selectedMinutes))
            return
        }
        _uiState.update {
            it.copy(selectedMinutes = option.minutes, isCustomSelected = false)
        }
    }

    fun onCustomMinutesPicked(minutes: Int) {
        _uiState.update {
            it.copy(
                selectedMinutes = minutes,
                isCustomSelected = minutes !in presetMinutes
            )
        }
    }

    fun onCustomPickerCancelled() {
        _uiState.update {
            it.copy(isCustomSelected = it.selectedMinutes !in presetMinutes)
        }
    }

    fun onConfirmClicked() {
        _events.tryEmit(Event.Confirmed(_uiState.value.selectedMinutes))
    }

    sealed interface Event {
        data class ShowCustomPicker(val currentMinutes: Int) : Event
        data class Confirmed(val minutes: Int) : Event
    }

    companion object {
        const val EXTRA_CURRENT_MINUTES = "current_minutes"
        const val EXTRA_SELECTED_MINUTES = "selected_minutes"
        private const val CUSTOM_MINUTES = -1
    }
}
