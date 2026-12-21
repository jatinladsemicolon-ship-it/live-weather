package com.jaydippatel.liveweather.flashlightModule

import kotlinx.coroutines.flow.Flow

interface BatteryRepository {

    /** Battery level in percent (0..100). */
    val batteryPercent: Flow<Int>
}
