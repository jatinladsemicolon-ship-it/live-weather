package com.jaydippatel.liveweather.data.remote

import com.jaydippatel.liveweather.domain.model.WeatherDetails
import com.jaydippatel.liveweather.domain.model.WeatherOverview
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class ApiRequestPolicyTest {

    @Test
    fun concurrentIdenticalForecastRequestsShareTheInFlightResult() = runBlocking {
        val policy = ApiRequestPolicy()
        val loaderStarted = CompletableDeferred<Unit>()
        val finishLoader = CompletableDeferred<Unit>()
        val loadCount = AtomicInteger()
        val expected = sampleWeather()

        val first = async(Dispatchers.Unconfined) {
            policy.getOrLoadForecast("forecast:7:unique-test-query") {
                loadCount.incrementAndGet()
                loaderStarted.complete(Unit)
                finishLoader.await()
                expected
            }
        }
        loaderStarted.await()

        val second = async(Dispatchers.Unconfined) {
            policy.getOrLoadForecast("forecast:7:unique-test-query") {
                loadCount.incrementAndGet()
                sampleWeather()
            }
        }
        finishLoader.complete(Unit)

        assertSame(expected, first.await())
        assertSame(expected, second.await())
        assertEquals(1, loadCount.get())
    }

    private fun sampleWeather() = WeatherOverview(
        cityName = "Test",
        region = "",
        country = "",
        latitude = 0.0,
        longitude = 0.0,
        tempC = 20,
        highC = 20,
        lowC = 20,
        feelsLikeC = 20,
        conditionText = "Clear",
        conditionCode = 1000,
        isDay = true,
        conditionIconUrl = "",
        alert = null,
        hourlyForecast = emptyList(),
        weatherDetails = WeatherDetails(
            precipitationPct = 0,
            uvIndex = 0,
            dewPointC = 0,
            humidityPct = 0,
            cloudCoverPct = 0,
            visibilityKm = 0.0
        ),
        dailyForecast = emptyList(),
        sunriseSunset = null,
        radarPreview = null,
        airQuality = null
    )
}
