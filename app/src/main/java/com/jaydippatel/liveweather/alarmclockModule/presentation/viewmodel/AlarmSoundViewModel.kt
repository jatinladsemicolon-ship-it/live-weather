package com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.AddCustomAlarmSoundUseCase
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.GetAlarmSoundsUseCase
import com.jaydippatel.liveweather.alarmclockModule.presentation.alarmsound.AlarmSoundUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AlarmSoundViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val getAlarmSounds: GetAlarmSoundsUseCase,
    private val addCustomAlarmSound: AddCustomAlarmSoundUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AlarmSoundUiState(
            selectedUri = savedStateHandle.get<String>(EXTRA_CURRENT_URI).orEmpty()
        )
    )
    val uiState: StateFlow<AlarmSoundUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 1)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    init {
        viewModelScope.launch { loadSounds() }
    }

    fun onSoundSelected(uri: String) {
        _uiState.update { it.copy(selectedUri = uri) }
    }

    fun onCustomSoundPicked(sourceUri: String, displayName: String) {
        viewModelScope.launch {
            runCatching { addCustomAlarmSound(sourceUri, displayName) }
                .onSuccess { sound ->
                    loadSounds(sound.uri)
                    _events.tryEmit(Event.Preview(sound.uri))
                }
                .onFailure {
                    _events.tryEmit(Event.CustomSoundFailed)
                }
        }
    }

    fun onConfirmClicked() {
        val state = _uiState.value
        val selected = state.sounds.firstOrNull { it.uri == state.selectedUri } ?: return
        _events.tryEmit(Event.Confirmed(selected.uri, selected.name))
    }

    private suspend fun loadSounds(selectUri: String? = null) {
        val sounds = getAlarmSounds()
        val requested = selectUri ?: _uiState.value.selectedUri
        val selected = when {
            sounds.any { it.uri == requested } -> requested
            else -> sounds.firstOrNull { !it.isSilent }?.uri.orEmpty()
        }
        _uiState.update { it.copy(sounds = sounds, selectedUri = selected) }
    }

    sealed interface Event {
        data class Preview(val uri: String) : Event
        data object CustomSoundFailed : Event
        data class Confirmed(val uri: String, val name: String) : Event
    }

    companion object {
        const val EXTRA_CURRENT_URI = "current_uri"
        const val EXTRA_SELECTED_URI = "selected_uri"
        const val EXTRA_SELECTED_NAME = "selected_name"
    }
}
