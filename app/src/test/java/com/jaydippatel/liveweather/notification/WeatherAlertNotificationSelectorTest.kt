package com.jaydippatel.liveweather.notification

import com.jaydippatel.liveweather.domain.model.WeatherAlert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WeatherAlertNotificationSelectorTest {

    @Test
    fun prefersSevereAlertWhenBothAlertSettingsAreEnabled() {
        val generalAlert = alert("Rain", "Moderate")
        val severeAlert = alert("Storm", "Extreme")

        assertEquals(
            severeAlert,
            WeatherAlertNotificationSelector.select(
                alerts = listOf(generalAlert, severeAlert),
                allowGeneral = true,
                allowSevere = true
            )
        )
    }

    @Test
    fun severeOnlySettingIgnoresNonSevereAlerts() {
        assertNull(
            WeatherAlertNotificationSelector.select(
                alerts = listOf(alert("Rain", "Moderate")),
                allowGeneral = false,
                allowSevere = true
            )
        )
    }

    private fun alert(title: String, severity: String) = WeatherAlert(
        locationDisplay = "Jalalpore, India",
        title = title,
        startTime = "",
        endTime = "",
        severity = severity
    )
}
