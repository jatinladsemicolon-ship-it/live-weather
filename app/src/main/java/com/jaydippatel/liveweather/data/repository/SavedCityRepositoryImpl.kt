package com.jaydippatel.liveweather.data.repository

import androidx.room.withTransaction
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.core.config.ApiProtectionConfig
import com.jaydippatel.liveweather.data.local.AppDatabase
import com.jaydippatel.liveweather.data.local.dao.SavedCityDao
import com.jaydippatel.liveweather.data.local.entity.SavedCityEntity
import com.jaydippatel.liveweather.data.remote.api.WeatherApiService
import com.jaydippatel.liveweather.domain.model.AddSavedCityResult
import com.jaydippatel.liveweather.domain.model.LocationSearchItem
import com.jaydippatel.liveweather.domain.model.SavedCity
import com.jaydippatel.liveweather.domain.model.SavedCityPolicy
import com.jaydippatel.liveweather.domain.repository.SavedCityRepository
import com.jaydippatel.liveweather.domain.repository.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import kotlin.math.roundToInt

class SavedCityRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val savedCityDao: SavedCityDao,
    private val weatherApiService: WeatherApiService,
    private val weatherRepository: WeatherRepository,
    private val appPreferences: AppPreferences
) : SavedCityRepository {

    private val initializationMutex = Mutex()

    override suspend fun initializeFromCurrentCity() {
        initializationMutex.withLock {
            if (appPreferences.getBoolean(KEY_INITIAL_CITIES_SEEDED, false).first()) return

            if (savedCityDao.getCityCount() > 0) {
                if (savedCityDao.getDefaultCity() == null) {
                    savedCityDao.getFirstCity()?.let { setDefaultCity(it.id) }
                }
                appPreferences.putBoolean(KEY_INITIAL_CITIES_SEEDED, true)
                return
            }

            val currentQuery = weatherRepository.getSelectedCityQuery().first()
            val currentLocation = weatherApiService.searchLocations(currentQuery).firstOrNull()
            if (currentLocation != null) {
                val location = currentLocation.toDomain()
                val result = addCity(location)
                val cityId = when (result) {
                    is AddSavedCityResult.Added -> result.cityId
                    is AddSavedCityResult.AlreadyExists -> result.cityId
                }
                setDefaultCity(cityId)
            }
            appPreferences.putBoolean(KEY_INITIAL_CITIES_SEEDED, true)
        }
    }

    override fun observeSavedCities(): Flow<List<SavedCity>> =
        savedCityDao.observeSavedCities().map { cities -> cities.map(SavedCityEntity::toDomain) }

    override fun observeDefaultCity(): Flow<SavedCity?> =
        savedCityDao.observeDefaultCity().map { it?.toDomain() }

    override suspend fun addCity(location: LocationSearchItem): AddSavedCityResult =
        database.withTransaction {
            val city = SavedCityEntity.fromLocation(
                location = location,
                orderIndex = savedCityDao.getMaxOrderIndex() + 1,
                isDefault = false
            )
            val insertedRowId = savedCityDao.insertCity(city)
            if (insertedRowId == -1L) {
                AddSavedCityResult.AlreadyExists(city.id)
            } else {
                AddSavedCityResult.Added(city.id)
            }
        }

    override suspend fun saveAsDefaultCity(location: LocationSearchItem) {
        val selectedCity = database.withTransaction {
            val cityId = SavedCityEntity.cityId(location.lat, location.lon)
            if (savedCityDao.getCity(cityId) == null) {
                savedCityDao.insertCity(
                    SavedCityEntity.fromLocation(
                        location = location,
                        orderIndex = savedCityDao.getMaxOrderIndex() + 1,
                        isDefault = false
                    )
                )
            }

            val city = savedCityDao.getCity(cityId)
                ?: error("Selected city could not be saved: $cityId")
            savedCityDao.clearDefaultCity()
            savedCityDao.markDefaultCity(cityId)

            SavedCityPolicy.moveToTop(
                existingIds = savedCityDao.getSavedCities().map(SavedCityEntity::id),
                cityId = cityId
            ).forEachIndexed { index, id ->
                savedCityDao.updateOrder(id, index)
            }
            city
        }
        weatherRepository.saveSelectedCityQuery("${selectedCity.lat},${selectedCity.lon}")
    }

    override suspend fun removeCity(cityId: String) {
        val replacementDefault: SavedCityEntity? = database.withTransaction {
            val removedCity = savedCityDao.getCity(cityId) ?: return@withTransaction null
            savedCityDao.deleteCity(cityId)

            val remainingCities = savedCityDao.getSavedCities()
            remainingCities.forEachIndexed { index, city ->
                savedCityDao.updateOrder(city.id, index)
            }
            val nextDefaultId = SavedCityPolicy.defaultIdAfterRemoval(
                removedWasDefault = removedCity.isDefault,
                remainingIdsInOrder = remainingCities.map(SavedCityEntity::id)
            )
            if (removedCity.isDefault) {
                savedCityDao.clearDefaultCity()
                if (nextDefaultId != null) {
                    savedCityDao.markDefaultCity(nextDefaultId)
                }
            }
            if (removedCity.isDefault && nextDefaultId != null) {
                savedCityDao.getCity(nextDefaultId)
            } else {
                null
            }
        }
        if (replacementDefault != null) {
            weatherRepository.saveSelectedCityQuery(
                "${replacementDefault.lat},${replacementDefault.lon}"
            )
        } else if (savedCityDao.getCityCount() == 0) {
            weatherRepository.saveSelectedCityQuery("")
        }
    }

    override suspend fun setDefaultCity(cityId: String) {
        val city = database.withTransaction {
            val selectedCity = savedCityDao.getCity(cityId)
                ?: throw IllegalArgumentException("Saved city does not exist: $cityId")
            savedCityDao.clearDefaultCity()
            savedCityDao.markDefaultCity(cityId)

            val orderedCities = SavedCityPolicy.moveToTop(
                existingIds = savedCityDao.getSavedCities().map(SavedCityEntity::id),
                cityId = cityId
            )
            orderedCities.forEachIndexed { index, id ->
                savedCityDao.updateOrder(id, index)
            }
            selectedCity
        }
        weatherRepository.saveSelectedCityQuery("${city.lat},${city.lon}")
    }

    override suspend fun reorderCities(cityIds: List<String>) {
        database.withTransaction {
            val cities = savedCityDao.getSavedCities()
            val cityById = cities.associateBy(SavedCityEntity::id)
            val orderedIds = SavedCityPolicy.reorder(cities.map(SavedCityEntity::id), cityIds)
            val reordered = orderedIds.mapNotNull(cityById::get)
            reordered.forEachIndexed { index, city ->
                savedCityDao.updateOrder(city.id, index)
            }
        }
    }

    override suspend fun refreshStaleWeather(staleBeforeMillis: Long): Set<String> =
        coroutineScope {
            val staleCities = savedCityDao.getSavedCities().filter { city ->
                city.weatherFetchedAt == null || city.weatherFetchedAt < staleBeforeMillis
            }
            val semaphore = Semaphore(ApiProtectionConfig.MAX_PARALLEL_SAVED_CITY_REFRESHES)
            staleCities.map { city ->
                async {
                    semaphore.withPermit {
                        try {
                            val forecast = weatherApiService.getWeatherForecast(
                                query = "${city.lat},${city.lon}",
                                days = 1
                            )
                            val condition = forecast.current.condition
                            savedCityDao.updateWeather(
                                cityId = city.id,
                                temperatureC = forecast.current.tempC.roundToInt(),
                                conditionText = condition.text,
                                conditionIconUrl = condition.icon.toHttpsUrl(),
                                fetchedAt = System.currentTimeMillis()
                            )
                            null
                        } catch (cancellation: CancellationException) {
                            throw cancellation
                        } catch (_: Exception) {
                            city.id
                        }
                    }
                }
            }.mapNotNull { it.await() }.toSet()
        }

    private fun String.toHttpsUrl(): String =
        if (startsWith("//")) "https:$this" else this

    private companion object {
        const val KEY_INITIAL_CITIES_SEEDED = "saved_cities_initial_seed_completed"
    }
}
