package com.jaydippatel.liveweather.flashlightModule

/** State of the device flashlight (torch) as seen by the app. */
enum class TorchState {
    /** No flash on this device, or the camera is currently in use by another app. */
    UNAVAILABLE,
    OFF,
    ON
}
