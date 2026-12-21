package com.jaydippatel.liveweather.domain.repository

import com.jaydippatel.liveweather.domain.model.AddSavedCityResult
import com.jaydippatel.liveweather.domain.model.LocationSearchItem
import com.jaydippatel.liveweather.domain.model.SavedCity
import kotlinx.coroutines.flow.Flow

interface SavedCityRepository {
    suspend fun initializeFromCurrentCity()
    fun observeSavedCities(): Flow<List<SavedCity>>
    fun observeDefaultCity(): Flow<SavedCity?>
    suspend fun addCity(location: LocationSearchItem): AddSavedCityResult
    suspend fun saveAsDefaultCity(location: LocationSearchItem)
    suspend fun removeCity(cityId: String)
    suspend fun setDefaultCity(cityId: String)
    suspend fun reorderCities(cityIds: List<String>)
    suspend fun refreshStaleWeather(staleBeforeMillis: Long): Set<String>
}
