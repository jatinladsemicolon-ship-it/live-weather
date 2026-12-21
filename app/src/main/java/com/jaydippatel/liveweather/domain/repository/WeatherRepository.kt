package com.jaydippatel.liveweather.domain.repository

import com.jaydippatel.liveweather.domain.model.WeatherOverview
import kotlinx.coroutines.flow.Flow

interface WeatherRepository {
    suspend fun getWeatherForecast(query: String, days: Int = 7): WeatherOverview
    suspend fun getCachedWeatherForecast(query: String, days: Int = 7): WeatherOverview?
    suspend fun getWeatherForNotification(query: String): WeatherOverview
    fun getSelectedCityQuery(): Flow<String>
    suspend fun saveSelectedCityQuery(query: String)
}
