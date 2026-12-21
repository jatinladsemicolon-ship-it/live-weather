package com.jaydippatel.liveweather.data.repository

import com.jaydippatel.liveweather.data.remote.api.WeatherApiService
import com.jaydippatel.liveweather.data.remote.dto.AlertsResponseDto
import com.jaydippatel.liveweather.data.remote.dto.AlertsContainerDto
import com.jaydippatel.liveweather.data.remote.dto.ForecastResponseDto
import com.jaydippatel.liveweather.data.remote.dto.LocationDto
import com.jaydippatel.liveweather.data.remote.dto.RainViewerMapsDto
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test
import java.util.concurrent.atomic.AtomicInteger

class AlertRepositoryImplTest {

    @Test
    fun concurrentAndSubsequentEquivalentQueriesShareCachedAlerts() = runBlocking {
        val requestCount = AtomicInteger()
        val requestStarted = CompletableDeferred<Unit>()
        val finishRequest = CompletableDeferred<Unit>()
        val service = FakeWeatherApiService {
            requestCount.incrementAndGet()
            requestStarted.complete(Unit)
            finishRequest.await()
            AlertsResponseDto(alerts = AlertsContainerDto(emptyList()))
        }
        val repository = AlertRepositoryImpl(service)

        val firstRequest = async(Dispatchers.Unconfined) {
            repository.getWeatherAlerts(" London ")
        }
        requestStarted.await()
        val concurrentRequest = async(Dispatchers.Unconfined) {
            repository.getWeatherAlerts("london")
        }
        finishRequest.complete(Unit)

        val firstResult = firstRequest.await()
        val concurrentResult = concurrentRequest.await()
        val cachedResult = repository.getWeatherAlerts("LONDON")

        assertSame(firstResult, concurrentResult)
        assertSame(firstResult, cachedResult)
        assertEquals(1, requestCount.get())
    }

    @Test
    fun failedAlertRequestsAreNotCached() = runBlocking {
        val requestCount = AtomicInteger()
        val service = FakeWeatherApiService {
            if (requestCount.incrementAndGet() == 1) {
                throw IllegalStateException("Temporary request failure.")
            }
            AlertsResponseDto(alerts = AlertsContainerDto(emptyList()))
        }
        val repository = AlertRepositoryImpl(service)

        try {
            repository.getWeatherAlerts("London")
            fail("Expected the first request to fail.")
        } catch (_: IllegalStateException) {
            // Expected: failed responses must not be cached.
        }

        assertEquals(emptyList<Any>(), repository.getWeatherAlerts("London"))
        assertEquals(2, requestCount.get())
    }

    private class FakeWeatherApiService(
        private val loadAlerts: suspend (String) -> AlertsResponseDto
    ) : WeatherApiService {

        override suspend fun searchLocations(query: String): List<LocationDto> =
            error("Not used by this test.")

        override suspend fun getWeatherForecast(
            query: String,
            days: Int,
            aqi: String,
            alerts: String
        ): ForecastResponseDto = error("Not used by this test.")

        override suspend fun getWeatherAlerts(query: String): AlertsResponseDto =
            loadAlerts(query)

        override suspend fun getRainViewerMaps(url: String): RainViewerMapsDto =
            error("Not used by this test.")
    }
}
