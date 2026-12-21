package com.jaydippatel.liveweather.flashlightModule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.domain.usecase.ObserveBatteryLevelUseCase
import com.jaydippatel.liveweather.domain.usecase.ObserveTorchStateUseCase
import com.jaydippatel.liveweather.domain.usecase.RunSosSignalUseCase
import com.jaydippatel.liveweather.domain.usecase.SetTorchUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class FlashlightViewModel @Inject constructor(
    observeTorchState: ObserveTorchStateUseCase,
    observeBatteryLevel: ObserveBatteryLevelUseCase,
    private val setTorch: SetTorchUseCase,
    private val runSosSignal: RunSosSignalUseCase
) : ViewModel() {

    private val sosActive = MutableStateFlow(false)
    private var sosJob: Job? = null

    private val _events = MutableSharedFlow<FlashlightEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<FlashlightEvent> = _events.asSharedFlow()

    val uiState: StateFlow<FlashlightUiState> = combine(
        observeTorchState(),
        observeBatteryLevel().map<Int, Int?> { it }.onStart { emit(null) },
        sosActive
    ) { torch, battery, sos ->
        FlashlightUiState(torchState = torch, isSosActive = sos, batteryPercent = battery)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FlashlightUiState())

    fun onPowerClicked() {
        val state = uiState.value
        when {
            !state.isAvailable -> showMessage(R.string.flashlight_unavailable)
            // Cancelling the SOS job also switches the torch off (see RunSosSignalUseCase).
            sosActive.value -> stopSos()
            else -> setTorchEnabled(enabled = state.torchState != TorchState.ON)
        }
    }

    fun onSosClicked() {
        when {
            !uiState.value.isAvailable -> showMessage(R.string.flashlight_unavailable)
            sosActive.value -> stopSos()
            else -> startSos()
        }
    }

    private fun setTorchEnabled(enabled: Boolean) {
        viewModelScope.launch {
            setTorch(enabled).onFailure { showMessage(R.string.flashlight_error) }
        }
    }

    private fun startSos() {
        sosJob?.cancel()
        sosJob = viewModelScope.launch {
            sosActive.value = true
            try {
                runSosSignal().onFailure { showMessage(R.string.flashlight_error) }
            } finally {
                sosActive.value = false
            }
        }
    }

    private fun stopSos() {
        sosJob?.cancel()
        sosJob = null
    }

    private fun showMessage(messageRes: Int) {
        _events.tryEmit(FlashlightEvent.ShowMessage(messageRes))
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
