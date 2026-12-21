package com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.alarmclockModule.domain.model.WorldClock
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.DeleteWorldClockUseCase
import com.jaydippatel.liveweather.alarmclockModule.domain.usecase.ObserveSavedWorldClocksUseCase
import com.jaydippatel.liveweather.alarmclockModule.presentation.worldclock.WorldClockTimeFormatter
import com.jaydippatel.liveweather.alarmclockModule.presentation.worldclock.WorldClockUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class WorldClockViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    observeSavedWorldClocks: ObserveSavedWorldClocksUseCase,
    private val deleteWorldClock: DeleteWorldClockUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(WorldClockUiState())
    val uiState: StateFlow<WorldClockUiState> = _uiState.asStateFlow()

    private var savedClocks: List<WorldClock> = emptyList()
    private var tickerJob: Job? = null

    init {
        viewModelScope.launch {
            observeSavedWorldClocks().collect { clocks ->
                savedClocks = clocks
                emitState(System.currentTimeMillis())
            }
        }
    }

    fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = viewModelScope.launch {
            while (isActive) {
                emitState(System.currentTimeMillis())
                delay(1000)
            }
        }
    }

    fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    fun onDeleteClock(clockId: String) {
        viewModelScope.launch {
            deleteWorldClock(clockId)
        }
    }

    private fun emitState(nowMillis: Long) {
        val local = WorldClockTimeFormatter.toLocalUi(nowMillis, appContext)
        _uiState.update {
            local.copy(
                clocks = savedClocks.map { clock ->
                    WorldClockTimeFormatter.toItemUi(clock, nowMillis, appContext)
                }
            )
        }
    }
}
