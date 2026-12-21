package com.jaydippatel.liveweather.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "weather_forecast_cache")
data class WeatherForecastCacheEntity(
    @PrimaryKey val query: String,
    val weatherJson: String,
    val cachedAt: Long
)
