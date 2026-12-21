package com.jaydippatel.liveweather.core.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiProtectionConfigTest {

    @Test
    fun normalizesCoordinateQueriesToTwoLocaleIndependentDecimals() {
        assertEquals(
            "-12.35,100.13",
            ApiProtectionConfig.normalizeWeatherQuery(" -12.3456, 100.1256 ")
        )
    }

    @Test
    fun leavesNonCoordinateQueriesTrimmed() {
        assertEquals("New York", ApiProtectionConfig.normalizeWeatherQuery("  New York  "))
        assertEquals("91,181", ApiProtectionConfig.normalizeWeatherQuery("91,181"))
    }

    @Test
    fun forecastCacheFreshnessHonorsConfiguredTtl() {
        val now = 1_000_000L

        assertTrue(
            ApiProtectionConfig.isForecastCacheFresh(
                now - ApiProtectionConfig.FORECAST_CACHE_TTL_MILLIS,
                now
            )
        )
        assertFalse(
            ApiProtectionConfig.isForecastCacheFresh(
                now - ApiProtectionConfig.FORECAST_CACHE_TTL_MILLIS - 1,
                now
            )
        )
        assertFalse(ApiProtectionConfig.isForecastCacheFresh(now + 1, now))
    }

    @Test
    fun alertCacheFreshnessHonorsConfiguredTtl() {
        val now = 1_000_000L

        assertTrue(
            ApiProtectionConfig.isAlertCacheFresh(
                now - ApiProtectionConfig.ALERT_CACHE_TTL_MILLIS,
                now
            )
        )
        assertFalse(
            ApiProtectionConfig.isAlertCacheFresh(
                now - ApiProtectionConfig.ALERT_CACHE_TTL_MILLIS - 1,
                now
            )
        )
        assertFalse(ApiProtectionConfig.isAlertCacheFresh(now + 1, now))
    }

    @Test
    fun refreshCooldownUsesNormalizedQueryAndConfiguredInterval() {
        val firstTapNanos = 5_000_000_000L
        val detailedCoordinates = "34.05221,-118.24368"
        val roundedCoordinates = "34.05,-118.24"

        assertTrue(ApiProtectionConfig.tryAcquireHomeRefresh(detailedCoordinates, firstTapNanos))
        assertFalse(
            ApiProtectionConfig.tryAcquireHomeRefresh(
                roundedCoordinates,
                firstTapNanos + 60_000_000_000L
            )
        )
        assertTrue(
            ApiProtectionConfig.tryAcquireHomeRefresh(
                roundedCoordinates,
                firstTapNanos + 120_000_000_000L
            )
        )
    }
}
