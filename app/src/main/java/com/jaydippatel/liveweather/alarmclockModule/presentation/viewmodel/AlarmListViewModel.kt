package com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.DeleteAlarmUseCase
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.ObserveAlarmsUseCase
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.SeedDefaultAlarmsUseCase
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.ToggleAlarmUseCase
import com.jaydippatel.liveweather.alarmclockModule.presentation.alarm.AlarmUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AlarmListViewModel @Inject constructor(
    observeAlarms: ObserveAlarmsUseCase,
    seedDefaultAlarms: SeedDefaultAlarmsUseCase,
    private val toggleAlarm: ToggleAlarmUseCase,
    private val deleteAlarm: DeleteAlarmUseCase
) : ViewModel() {

    val uiState: StateFlow<AlarmUiState> = observeAlarms()
        .map { AlarmUiState(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlarmUiState())

    init {
        viewModelScope.launch { seedDefaultAlarms() }
    }

    fun onToggle(alarmId: Int, enabled: Boolean) {
        viewModelScope.launch { toggleAlarm(alarmId, enabled) }
    }

    fun onDelete(alarmId: Int) {
        viewModelScope.launch { deleteAlarm(alarmId) }
    }
}
