package com.jaydippatel.liveweather.data.remote

import com.jaydippatel.liveweather.core.config.ApiProtectionConfig
import com.jaydippatel.liveweather.domain.model.WeatherOverview
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Interceptor
import okhttp3.Request
import java.io.IOException
import java.util.ArrayDeque
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApiRequestPolicy @Inject constructor() {

    private val requestTimesNanos = ArrayDeque<Long>()
    private val rateLimitLock = Any()
    private val inFlightMutex = Mutex()
    private val inFlightForecasts = mutableMapOf<String, CompletableDeferred<WeatherOverview>>()

    fun interceptor(): Interceptor = Interceptor { chain ->
        val request = chain.request()
        if (!request.url.host.isWeatherApiRestHost()) {
            chain.proceed(request)
        } else {
            awaitRateLimit(chain)
            chain.proceed(request.withNormalizedWeatherQuery())
        }
    }

    suspend fun getOrLoadForecast(
        key: String,
        load: suspend () -> WeatherOverview
    ): WeatherOverview {
        val (deferred, isOwner) = inFlightMutex.withLock {
            val existing = inFlightForecasts[key]
            if (existing != null) {
                existing to false
            } else {
                CompletableDeferred<WeatherOverview>().also {
                    inFlightForecasts[key] = it
                } to true
            }
        }

        if (!isOwner) return deferred.await()

        try {
            return load().also(deferred::complete)
        } catch (failure: Throwable) {
            deferred.completeExceptionally(failure)
            throw failure
        } finally {
            withContext(NonCancellable) {
                inFlightMutex.withLock {
                    if (inFlightForecasts[key] === deferred) {
                        inFlightForecasts.remove(key)
                    }
                }
            }
        }
    }

    private fun awaitRateLimit(chain: Interceptor.Chain) {
        val windowNanos = TimeUnit.MILLISECONDS.toNanos(
            ApiProtectionConfig.WEATHER_API_RATE_WINDOW_MILLIS
        )
        while (true) {
            val waitNanos = synchronized(rateLimitLock) {
                val nowNanos = System.nanoTime()
                while (requestTimesNanos.isNotEmpty() &&
                    nowNanos - requestTimesNanos.first() >= windowNanos
                ) {
                    requestTimesNanos.removeFirst()
                }

                if (requestTimesNanos.size < ApiProtectionConfig.WEATHER_API_MAX_REQUESTS_PER_MINUTE) {
                    requestTimesNanos.addLast(nowNanos)
                    0L
                } else {
                    windowNanos - (nowNanos - requestTimesNanos.first())
                }
            }

            if (waitNanos <= 0L) return
            if (chain.call().isCanceled()) {
                throw IOException("WeatherAPI request was cancelled while waiting for the rate limit.")
            }
            try {
                TimeUnit.NANOSECONDS.sleep(
                    minOf(waitNanos, TimeUnit.MILLISECONDS.toNanos(RATE_LIMIT_CANCELLATION_CHECK_MILLIS))
                )
            } catch (interrupted: InterruptedException) {
                Thread.currentThread().interrupt()
                throw IOException("Interrupted while waiting for the WeatherAPI request limit.", interrupted)
            }
        }
    }

    private fun Request.withNormalizedWeatherQuery(): Request {
        val query = url.queryParameter("q") ?: return this
        val normalizedQuery = ApiProtectionConfig.normalizeWeatherQuery(query)
        if (normalizedQuery == query) return this

        return newBuilder()
            .url(url.newBuilder().setQueryParameter("q", normalizedQuery).build())
            .build()
    }

    private fun String.isWeatherApiRestHost(): Boolean =
        this == WEATHER_API_REST_HOST

    private companion object {
        const val WEATHER_API_REST_HOST = "api.weatherapi.com"
        const val RATE_LIMIT_CANCELLATION_CHECK_MILLIS = 100L
    }
}
