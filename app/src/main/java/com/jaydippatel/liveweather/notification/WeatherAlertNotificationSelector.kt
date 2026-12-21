package com.jaydippatel.liveweather.notification

import com.jaydippatel.liveweather.domain.model.WeatherAlert

internal object WeatherAlertNotificationSelector {

    fun select(
        alerts: List<WeatherAlert>,
        allowGeneral: Boolean,
        allowSevere: Boolean
    ): WeatherAlert? =
        alerts.firstOrNull { allowSevere && it.isSevere }
            ?: alerts.firstOrNull { allowGeneral }
}
