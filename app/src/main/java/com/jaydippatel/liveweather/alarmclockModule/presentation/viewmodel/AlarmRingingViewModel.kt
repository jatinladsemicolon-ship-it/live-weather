package com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.AlarmRepository
import com.jaydippatel.liveweather.alarmclockModule.domain.scheduler.AlarmScheduleKeys
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.SnoozeAlarmUseCase
import com.jaydippatel.liveweather.alarmclockModule.presentation.ringing.AlarmRingingUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class AlarmRingingViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: AlarmRepository,
    private val snoozeAlarm: SnoozeAlarmUseCase
) : ViewModel() {

    private val alarmId: Int =
        savedStateHandle.get<Int>(AlarmScheduleKeys.EXTRA_ALARM_ID) ?: Alarm.NEW_ALARM_ID

    private val _uiState = MutableStateFlow(
        AlarmRingingUiState(
            title = savedStateHandle.get<String>(AlarmScheduleKeys.EXTRA_ALARM_TITLE).orEmpty(),
            hour = savedStateHandle.get<Int>(AlarmScheduleKeys.EXTRA_HOUR) ?: 8,
            minute = savedStateHandle.get<Int>(AlarmScheduleKeys.EXTRA_MINUTE) ?: 0,
            isAm = savedStateHandle.get<Boolean>(AlarmScheduleKeys.EXTRA_ALARM_IS_AM) ?: true,
            dateLabel = formatDate()
        )
    )
    val uiState: StateFlow<AlarmRingingUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<Event>(extraBufferCapacity = 1)
    val events: SharedFlow<Event> = _events.asSharedFlow()

    private var vibrationEnabled: Boolean =
        savedStateHandle.get<Boolean>(AlarmScheduleKeys.EXTRA_ALARM_VIBRATION) ?: true
    private var ringtoneUri: String =
        savedStateHandle.get<String>(AlarmScheduleKeys.EXTRA_ALARM_SOUND_URI).orEmpty()
    private var snoozeMinutes: Int =
        savedStateHandle.get<Int>(AlarmScheduleKeys.EXTRA_ALARM_SNOOZE_DURATION)
            ?: Alarm.DEFAULT_SNOOZE_MINUTES

    init {
        if (alarmId != Alarm.NEW_ALARM_ID) {
            viewModelScope.launch {
                val alarm = repository.getAlarms().firstOrNull { it.id == alarmId } ?: return@launch
                vibrationEnabled = alarm.isVibrationEnabled
                ringtoneUri = alarm.ringtoneUri
                snoozeMinutes = alarm.snoozeMinutes
                _uiState.update {
                    it.copy(
                        title = alarm.title,
                        hour = alarm.hour,
                        minute = alarm.minute,
                        isAm = alarm.isAm
                    )
                }
            }
        }
    }

    fun onStopClicked() {
        _events.tryEmit(Event.Close)
    }

    fun onSnoozeClicked() {
        snoozeAlarm(currentAlarm())
        _events.tryEmit(Event.Close)
    }

    fun onVolumeKeyPressed() {
        onSnoozeClicked()
    }

    private fun currentAlarm(): Alarm {
        val state = _uiState.value
        return Alarm(
            id = alarmId,
            title = state.title,
            hour = state.hour,
            minute = state.minute,
            isAm = state.isAm,
            days = emptySet(),
            isEnabled = true,
            isVibrationEnabled = vibrationEnabled,
            snoozeMinutes = snoozeMinutes,
            ringtoneUri = ringtoneUri,
            ringtoneName = ""
        )
    }

    private fun formatDate(): String {
        return SimpleDateFormat(DATE_PATTERN, Locale.getDefault()).format(Date())
    }

    sealed interface Event {
        data object Close : Event
    }

    private companion object {
        const val DATE_PATTERN = "EEE, dd MMM yyyy"
    }
}
