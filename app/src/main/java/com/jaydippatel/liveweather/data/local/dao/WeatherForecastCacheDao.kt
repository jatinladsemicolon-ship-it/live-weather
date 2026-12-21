package com.jaydippatel.liveweather.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jaydippatel.liveweather.data.local.entity.WeatherForecastCacheEntity

@Dao
interface WeatherForecastCacheDao {

    @Query("SELECT * FROM weather_forecast_cache WHERE `query` = :query LIMIT 1")
    suspend fun getForecast(query: String): WeatherForecastCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveForecast(forecast: WeatherForecastCacheEntity)

    @Query(
        """DELETE FROM weather_forecast_cache
            WHERE `query` NOT IN (
                SELECT `query` FROM weather_forecast_cache
                ORDER BY cachedAt DESC LIMIT :maxEntries
            )"""
    )
    suspend fun retainMostRecent(maxEntries: Int)
}
