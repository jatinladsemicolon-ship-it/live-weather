package com.jaydippatel.liveweather.domain.usecase

import com.jaydippatel.liveweather.domain.model.AddSavedCityResult
import com.jaydippatel.liveweather.domain.model.LocationSearchItem
import com.jaydippatel.liveweather.domain.repository.SavedCityRepository
import javax.inject.Inject

class InitializeSavedCitiesUseCase @Inject constructor(
    private val repository: SavedCityRepository
) {
    suspend operator fun invoke() = repository.initializeFromCurrentCity()
}

class ObserveSavedCitiesUseCase @Inject constructor(
    private val repository: SavedCityRepository
) {
    operator fun invoke() = repository.observeSavedCities()
}

class ObserveDefaultCityUseCase @Inject constructor(
    private val repository: SavedCityRepository
) {
    operator fun invoke() = repository.observeDefaultCity()
}

class AddSavedCityUseCase @Inject constructor(
    private val repository: SavedCityRepository
) {
    suspend operator fun invoke(location: LocationSearchItem): AddSavedCityResult =
        repository.addCity(location)
}

class SaveCityAsDefaultUseCase @Inject constructor(
    private val repository: SavedCityRepository
) {
    suspend operator fun invoke(location: LocationSearchItem) =
        repository.saveAsDefaultCity(location)
}

class RemoveSavedCityUseCase @Inject constructor(
    private val repository: SavedCityRepository
) {
    suspend operator fun invoke(cityId: String) = repository.removeCity(cityId)
}

class SetDefaultCityUseCase @Inject constructor(
    private val repository: SavedCityRepository
) {
    suspend operator fun invoke(cityId: String) = repository.setDefaultCity(cityId)
}

class ReorderSavedCitiesUseCase @Inject constructor(
    private val repository: SavedCityRepository
) {
    suspend operator fun invoke(cityIds: List<String>) = repository.reorderCities(cityIds)
}

class RefreshStaleCityWeatherUseCase @Inject constructor(
    private val repository: SavedCityRepository
) {
    suspend operator fun invoke(staleBeforeMillis: Long): Set<String> =
        repository.refreshStaleWeather(staleBeforeMillis)
}
