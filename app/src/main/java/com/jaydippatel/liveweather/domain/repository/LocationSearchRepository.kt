package com.jaydippatel.liveweather.domain.repository

import com.jaydippatel.liveweather.domain.model.LocationSearchItem
import kotlinx.coroutines.flow.Flow

interface LocationSearchRepository {
    fun getRecentSearches(): Flow<List<LocationSearchItem>>
    suspend fun searchLocations(query: String): List<LocationSearchItem>
    suspend fun saveRecentSearch(item: LocationSearchItem)
    suspend fun clearRecentSearches()
}

