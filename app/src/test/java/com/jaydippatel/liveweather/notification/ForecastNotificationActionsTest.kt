package com.jaydippatel.liveweather.notification

import com.jaydippatel.liveweather.R
import org.junit.Assert.assertEquals
import org.junit.Test

class ForecastNotificationActionsTest {

    @Test
    fun orderedActionsContainTheFourDistinctNotificationDestinations() {
        val actions = ForecastNotificationActions.ordered

        assertEquals(4, actions.size)
        assertEquals(
            setOf(
                R.string.nav_hourly,
                R.string.nav_daily,
                R.string.notification_action_settings,
                R.string.nav_radar
            ),
            actions.map { it.labelRes }.toSet()
        )
        assertEquals(4, actions.map { it.iconRes }.toSet().size)
        assertEquals(
            setOf(
                ForecastNotificationDestination.MainTab(R.id.nav_hourly),
                ForecastNotificationDestination.MainTab(R.id.nav_daily),
                ForecastNotificationDestination.Settings,
                ForecastNotificationDestination.MainTab(R.id.nav_radar)
            ),
            actions.map { it.destination }.toSet()
        )
    }
}
