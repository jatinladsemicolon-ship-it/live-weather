package com.jaydippatel.liveweather.flashlightModule

import androidx.annotation.StringRes

data class FlashlightUiState(
    val torchState: TorchState = TorchState.OFF,
    val isSosActive: Boolean = false,
    val batteryPercent: Int? = null
) {
    val isAvailable: Boolean get() = torchState != TorchState.UNAVAILABLE

    /** The big button shows "lit" while the torch is on or the SOS signal is running. */
    val isLit: Boolean get() = torchState == TorchState.ON || isSosActive
}

/** One-off side effects (collected from a SharedFlow). */
sealed interface FlashlightEvent {
    data class ShowMessage(@StringRes val messageRes: Int) : FlashlightEvent
}
