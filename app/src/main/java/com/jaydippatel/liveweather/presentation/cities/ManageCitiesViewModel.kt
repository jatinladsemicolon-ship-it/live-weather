package com.jaydippatel.liveweather.presentation.cities

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.core.config.ApiProtectionConfig
import com.jaydippatel.liveweather.domain.model.AddSavedCityResult
import com.jaydippatel.liveweather.domain.model.SavedCity
import com.jaydippatel.liveweather.domain.usecase.AddSavedCityUseCase
import com.jaydippatel.liveweather.domain.usecase.InitializeSavedCitiesUseCase
import com.jaydippatel.liveweather.domain.usecase.ObserveSavedCitiesUseCase
import com.jaydippatel.liveweather.domain.usecase.RefreshStaleCityWeatherUseCase
import com.jaydippatel.liveweather.domain.usecase.RemoveSavedCityUseCase
import com.jaydippatel.liveweather.domain.usecase.ReorderSavedCitiesUseCase
import com.jaydippatel.liveweather.domain.usecase.SearchLocationsUseCase
import com.jaydippatel.liveweather.domain.usecase.SetDefaultCityUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ManageCitiesViewModel @Inject constructor(
    observeSavedCities: ObserveSavedCitiesUseCase,
    private val initializeSavedCities: InitializeSavedCitiesUseCase,
    private val refreshStaleCityWeather: RefreshStaleCityWeatherUseCase,
    private val removeSavedCity: RemoveSavedCityUseCase,
    private val setDefaultCityUseCase: SetDefaultCityUseCase,
    private val reorderSavedCities: ReorderSavedCitiesUseCase,
    private val searchLocations: SearchLocationsUseCase,
    private val addSavedCity: AddSavedCityUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ManageCitiesUiState())
    val uiState: StateFlow<ManageCitiesUiState> = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<ManageCitiesUiEvent>()
    val uiEvent: SharedFlow<ManageCitiesUiEvent> = _uiEvent.asSharedFlow()

    private var refreshJob: Job? = null

    init {
        viewModelScope.launch {
            observeSavedCities().collect { cities ->
                _uiState.update { it.copy(cities = cities, isLoading = false) }
            }
        }
        viewModelScope.launch {
            try {
                initializeSavedCities()
            } catch (cancellation: kotlinx.coroutines.CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _uiEvent.emit(ManageCitiesUiEvent.ShowActionError)
            }
            refreshWeatherIfStale()
        }
    }

    fun setEditing(isEditing: Boolean) {
        _uiState.update { it.copy(isEditing = isEditing) }
    }

    fun removeCity(cityId: String) {
        if (_uiState.value.cities.size <= 1) return
        viewModelScope.launch {
            try {
                removeSavedCity(cityId)
            } catch (cancellation: kotlinx.coroutines.CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _uiEvent.emit(ManageCitiesUiEvent.ShowActionError)
            }
        }
    }

    fun setDefaultCity(cityId: String) {
        viewModelScope.launch {
            try {
                setDefaultCityUseCase(cityId)
            } catch (cancellation: kotlinx.coroutines.CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _uiEvent.emit(ManageCitiesUiEvent.ShowActionError)
            }
        }
    }

    fun saveOrder(cities: List<SavedCity>) {
        viewModelScope.launch {
            try {
                reorderSavedCities(cities.map(SavedCity::id))
            } catch (cancellation: kotlinx.coroutines.CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _uiEvent.emit(ManageCitiesUiEvent.ShowActionError)
            }
        }
    }

    fun refreshWeatherIfStale() {
        if (refreshJob?.isActive == true) return
        refreshJob = viewModelScope.launch {
            val failedIds = try {
                refreshStaleCityWeather(
                    System.currentTimeMillis() -
                        ApiProtectionConfig.SAVED_CITY_WEATHER_CACHE_TTL_MILLIS
                )
            } catch (cancellation: kotlinx.coroutines.CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _uiEvent.emit(ManageCitiesUiEvent.ShowWeatherRefreshError)
                emptySet()
            }
            _uiState.update { it.copy(failedWeatherCityIds = failedIds) }
            if (failedIds.isNotEmpty()) {
                _uiEvent.emit(ManageCitiesUiEvent.ShowWeatherRefreshError)
            }
        }
    }

    fun addCityFromCoordinates(lat: Double, lon: Double) {
        viewModelScope.launch {
            try {
                val location = searchLocations("$lat,$lon").getOrNull()?.firstOrNull()
                if (location == null) {
                    _uiEvent.emit(ManageCitiesUiEvent.GpsResolveFailed)
                    return@launch
                }
                val displayName = listOf(location.name, location.region, location.country)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(", ")
                    .ifBlank { location.name }
                when (val result = addSavedCity(location)) {
                    is AddSavedCityResult.Added -> _uiEvent.emit(
                        ManageCitiesUiEvent.GpsCityResolved(
                            displayName = displayName,
                            added = true,
                            cityId = result.cityId,
                            cityName = location.name
                        )
                    )
                    is AddSavedCityResult.AlreadyExists -> _uiEvent.emit(
                        ManageCitiesUiEvent.GpsCityResolved(
                            displayName = displayName,
                            added = false,
                            cityId = null,
                            cityName = location.name
                        )
                    )
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _uiEvent.emit(ManageCitiesUiEvent.GpsResolveFailed)
            }
        }
    }

}
