package com.jaydippatel.liveweather.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "weather")
data class WeatherEntity(
    @PrimaryKey val id: Int = 1,
    val cityName: String,
    val temperature: Double,
    val condition: String
)
