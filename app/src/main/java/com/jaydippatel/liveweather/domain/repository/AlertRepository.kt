package com.jaydippatel.liveweather.domain.repository

import com.jaydippatel.liveweather.domain.model.WeatherAlert

interface AlertRepository {
    suspend fun getWeatherAlerts(query: String): List<WeatherAlert>
}
