package com.jaydippatel.liveweather.data.remote.api

import com.jaydippatel.liveweather.data.remote.dto.AlertsResponseDto
import com.jaydippatel.liveweather.data.remote.dto.ForecastResponseDto
import com.jaydippatel.liveweather.data.remote.dto.LocationDto
import com.jaydippatel.liveweather.data.remote.dto.RainViewerMapsDto
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

interface WeatherApiService {

    @GET("search.json")
    suspend fun searchLocations(
        @Query("q") query: String
    ): List<LocationDto>

    @GET("forecast.json")
    suspend fun getWeatherForecast(
        @Query("q") query: String,
        @Query("days") days: Int = 7,
        @Query("aqi") aqi: String = "yes",
        @Query("alerts") alerts: String = "yes"
    ): ForecastResponseDto

    @GET("alerts.json")
    suspend fun getWeatherAlerts(
        @Query("q") query: String
    ): AlertsResponseDto

    @GET
    suspend fun getRainViewerMaps(
        @Url url: String = "https://api.rainviewer.com/public/weather-maps.json"
    ): RainViewerMapsDto
}
