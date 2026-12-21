package com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.AlarmRepository
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.SaveAlarmUseCase
import com.jaydippatel.liveweather.alarmclockModule.presentation.editalarm.EditAlarmUiState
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
class EditAlarmViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: AlarmRepository,
    private val saveAlarm: SaveAlarmUseCase
) : ViewModel() {

    private val alarmId: Int = savedStateHandle.get<Int>(EXTRA_ALARM_ID) ?: Alarm.NEW_ALARM_ID

    private val _uiState = MutableStateFlow(EditAlarmUiState(alarmId = alarmId))
    val uiState: StateFlow<EditAlarmUiState> = _uiState.asStateFlow()
    private var baseline: EditAlarmUiState? = null

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 1)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            val defaultSound = repository.defaultSound()
            if (alarmId == Alarm.NEW_ALARM_ID) {
                _uiState.update {
                    it.copy(
                        ringtoneUri = defaultSound.uri,
                        ringtoneName = defaultSound.name
                    )
                }
                applyVoicePrefill(savedStateHandle)
                baseline = _uiState.value
                return@launch
            }
            val existing = repository.getAlarms().firstOrNull { it.id == alarmId } ?: return@launch
            _uiState.update {
                EditAlarmUiState(
                    alarmId = existing.id,
                    title = existing.title,
                    hour = existing.hour,
                    minute = existing.minute,
                    isAm = existing.isAm,
                    days = existing.days,
                    isEnabled = existing.isEnabled,
                    isVibrationEnabled = existing.isVibrationEnabled,
                    snoozeMinutes = existing.snoozeMinutes,
                    ringtoneUri = existing.ringtoneUri,
                    ringtoneName = existing.ringtoneName
                )
            }
            baseline = _uiState.value
        }
    }

    private fun applyVoicePrefill(savedStateHandle: SavedStateHandle) {
        val prefill = savedStateHandle.get<Boolean>(EXTRA_VOICE_PREFILL) == true
        if (!prefill) return
        val hour = savedStateHandle.get<Int>(EXTRA_VOICE_HOUR)?.coerceIn(1, 12) ?: return
        val minute = savedStateHandle.get<Int>(EXTRA_VOICE_MINUTE)?.coerceIn(0, 59) ?: 0
        val isAm = savedStateHandle.get<Boolean>(EXTRA_VOICE_IS_AM) ?: true
        val days = savedStateHandle.get<IntArray>(EXTRA_VOICE_DAYS)?.toSet().orEmpty()
        val title = savedStateHandle.get<String>(EXTRA_VOICE_TITLE).orEmpty()
        _uiState.update { state ->
            state.copy(
                hour = hour,
                minute = minute,
                isAm = isAm,
                days = days.ifEmpty { state.days },
                title = title
            )
        }
    }

    fun onTitleChanged(title: String) = _uiState.update { it.copy(title = title) }

    fun onHourChanged(hour: Int) = _uiState.update { it.copy(hour = hour) }

    fun onMinuteChanged(minute: Int) = _uiState.update { it.copy(minute = minute) }

    fun onAmPmChanged(isAm: Boolean) = _uiState.update { it.copy(isAm = isAm) }

    fun onDayToggled(day: Int) {
        _uiState.update { state ->
            val next = state.days.toMutableSet()
            if (!next.add(day)) next.remove(day)
            state.copy(days = next)
        }
    }

    fun onVibrationChanged(enabled: Boolean) {
        _uiState.update { it.copy(isVibrationEnabled = enabled) }
    }

    fun onSnoozeSelected(minutes: Int) {
        _uiState.update { it.copy(snoozeMinutes = minutes) }
    }

    fun onSoundSelected(uri: String, name: String) {
        _uiState.update { it.copy(ringtoneUri = uri, ringtoneName = name) }
    }

    fun onSoundRowClicked() {
        _events.tryEmit(Event.OpenSoundPicker(_uiState.value.ringtoneUri))
    }

    fun onSnoozeRowClicked() {
        _events.tryEmit(Event.ShowSnoozePicker(_uiState.value.snoozeMinutes))
    }

    fun onAddSoundClicked() {
        _events.tryEmit(Event.ShowAddSoundStub)
    }

    fun hasUnsavedChanges(): Boolean {
        val original = baseline ?: return false
        return original != _uiState.value
    }

    fun onSaveClicked() {
        val state = _uiState.value
        if (state.days.isEmpty()) {
            _events.tryEmit(Event.DaysRequired)
            return
        }
        viewModelScope.launch {
            saveAlarm(
                Alarm(
                    id = state.alarmId,
                    title = state.title.trim(),
                    hour = state.hour,
                    minute = state.minute,
                    isAm = state.isAm,
                    days = state.days,
                    isEnabled = state.isEnabled,
                    isVibrationEnabled = state.isVibrationEnabled,
                    snoozeMinutes = state.snoozeMinutes,
                    ringtoneUri = state.ringtoneUri,
                    ringtoneName = state.ringtoneName
                )
            )
            _events.emit(Event.Saved)
        }
    }

    sealed interface Event {
        data object Saved : Event
        data object DaysRequired : Event
        data object ShowAddSoundStub : Event
        data class OpenSoundPicker(val currentUri: String) : Event
        data class ShowSnoozePicker(val currentMinutes: Int) : Event
    }

    companion object {
        const val EXTRA_ALARM_ID = "alarm_id"
        const val EXTRA_VOICE_PREFILL = "voice_prefill"
        const val EXTRA_VOICE_HOUR = "voice_hour"
        const val EXTRA_VOICE_MINUTE = "voice_minute"
        const val EXTRA_VOICE_IS_AM = "voice_is_am"
        const val EXTRA_VOICE_DAYS = "voice_days"
        const val EXTRA_VOICE_TITLE = "voice_title"
    }
}
