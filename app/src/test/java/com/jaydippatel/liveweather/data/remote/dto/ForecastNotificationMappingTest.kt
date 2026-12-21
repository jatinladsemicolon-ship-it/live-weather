package com.jaydippatel.liveweather.data.remote.dto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastNotificationMappingTest {

    @Test
    fun mapsAllAlertsFromForecastResponseForNotificationChecks() {
        val response = ForecastResponseDto(
            location = LocationDto(name = "Jalalpore", country = "India", tzId = "Asia/Kolkata"),
            alerts = AlertsContainerDto(
                alertList = listOf(
                    AlertItemDto(event = "Heavy rain", severity = "Moderate"),
                    AlertItemDto(event = "Cyclone", severity = "Extreme")
                )
            )
        )

        val forecast = response.toDomain()

        assertEquals(2, forecast.alerts.size)
        assertEquals("Heavy rain", forecast.alerts.first().title)
        assertEquals("Extreme", forecast.alerts.last().severity)
        assertEquals(forecast.alerts.first(), forecast.alert)
        assertTrue(forecast.alerts.all { it.locationDisplay == "Jalalpore, India" })
    }
}
