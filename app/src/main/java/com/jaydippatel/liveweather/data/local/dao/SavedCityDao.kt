package com.jaydippatel.liveweather.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.jaydippatel.liveweather.data.local.entity.SavedCityEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedCityDao {
    @Query("SELECT * FROM saved_cities ORDER BY orderIndex ASC")
    fun observeSavedCities(): Flow<List<SavedCityEntity>>

    @Query("SELECT * FROM saved_cities WHERE isDefault = 1 LIMIT 1")
    fun observeDefaultCity(): Flow<SavedCityEntity?>

    @Query("SELECT * FROM saved_cities WHERE id = :cityId LIMIT 1")
    suspend fun getCity(cityId: String): SavedCityEntity?

    @Query("SELECT * FROM saved_cities WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefaultCity(): SavedCityEntity?

    @Query("SELECT * FROM saved_cities ORDER BY orderIndex ASC")
    suspend fun getSavedCities(): List<SavedCityEntity>

    @Query("SELECT COUNT(*) FROM saved_cities")
    suspend fun getCityCount(): Int

    @Query("SELECT COALESCE(MAX(orderIndex), -1) FROM saved_cities")
    suspend fun getMaxOrderIndex(): Int

    @Query("SELECT * FROM saved_cities ORDER BY orderIndex ASC LIMIT 1")
    suspend fun getFirstCity(): SavedCityEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCity(city: SavedCityEntity): Long

    @Query("UPDATE saved_cities SET isDefault = 0")
    suspend fun clearDefaultCity()

    @Query("UPDATE saved_cities SET isDefault = 1 WHERE id = :cityId")
    suspend fun markDefaultCity(cityId: String)

    @Query("DELETE FROM saved_cities WHERE id = :cityId")
    suspend fun deleteCity(cityId: String)

    @Query("UPDATE saved_cities SET orderIndex = :orderIndex WHERE id = :cityId")
    suspend fun updateOrder(cityId: String, orderIndex: Int)

    @Query(
        """UPDATE saved_cities SET temperatureC = :temperatureC,
            conditionText = :conditionText, conditionIconUrl = :conditionIconUrl,
            weatherFetchedAt = :fetchedAt WHERE id = :cityId"""
    )
    suspend fun updateWeather(
        cityId: String,
        temperatureC: Int,
        conditionText: String,
        conditionIconUrl: String,
        fetchedAt: Long
    )
}
