package com.jaydippatel.liveweather.notification

import androidx.annotation.DrawableRes
import androidx.annotation.IdRes
import androidx.annotation.StringRes
import com.jaydippatel.liveweather.R

internal sealed interface ForecastNotificationDestination {
    data class MainTab(@param:IdRes @field:IdRes val tabId: Int) : ForecastNotificationDestination
    data object Settings : ForecastNotificationDestination
}

internal data class ForecastNotificationAction(
    @param:StringRes @field:StringRes val labelRes: Int,
    @param:DrawableRes @field:DrawableRes val iconRes: Int,
    val destination: ForecastNotificationDestination
)

internal object ForecastNotificationActions {
    val ordered = listOf(
        ForecastNotificationAction(
            labelRes = R.string.nav_hourly,
            iconRes = R.drawable.ic_notification_action_hourly,
            destination = ForecastNotificationDestination.MainTab(R.id.nav_hourly)
        ),
        ForecastNotificationAction(
            labelRes = R.string.nav_daily,
            iconRes = R.drawable.ic_notification_action_daily,
            destination = ForecastNotificationDestination.MainTab(R.id.nav_daily)
        ),
        ForecastNotificationAction(
            labelRes = R.string.notification_action_settings,
            iconRes = R.drawable.ic_notification_action_settings,
            destination = ForecastNotificationDestination.Settings
        ),
        ForecastNotificationAction(
            labelRes = R.string.nav_radar,
            iconRes = R.drawable.ic_notification_action_radar,
            destination = ForecastNotificationDestination.MainTab(R.id.nav_radar)
        )
    )
}
