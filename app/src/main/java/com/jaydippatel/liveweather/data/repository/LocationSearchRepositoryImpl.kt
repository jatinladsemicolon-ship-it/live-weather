package com.jaydippatel.liveweather.data.repository

import com.jaydippatel.liveweather.data.local.dao.RecentSearchDao
import com.jaydippatel.liveweather.data.local.entity.RecentSearchEntity
import com.jaydippatel.liveweather.data.remote.api.WeatherApiService
import com.jaydippatel.liveweather.domain.model.LocationSearchItem
import com.jaydippatel.liveweather.domain.repository.LocationSearchRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import retrofit2.HttpException
import java.net.HttpURLConnection
import javax.inject.Inject

class LocationSearchRepositoryImpl @Inject constructor(
    private val weatherApiService: WeatherApiService,
    private val recentSearchDao: RecentSearchDao
) : LocationSearchRepository {

    override fun getRecentSearches(): Flow<List<LocationSearchItem>> =
        recentSearchDao.getRecentSearches().map { entities ->
            entities.map { it.toDomain() }
        }

    override suspend fun searchLocations(query: String): List<LocationSearchItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()

        return try {
            weatherApiService.searchLocations(trimmed).map { it.toDomain() }
        } catch (e: HttpException) {
            if (e.code() == HttpURLConnection.HTTP_BAD_REQUEST) {
                emptyList()
            } else {
                throw e
            }
        }
    }

    override suspend fun saveRecentSearch(item: LocationSearchItem) {
        recentSearchDao.insertRecentSearch(RecentSearchEntity.fromDomain(item))
    }

    override suspend fun clearRecentSearches() {
        recentSearchDao.clearRecentSearches()
    }
}
