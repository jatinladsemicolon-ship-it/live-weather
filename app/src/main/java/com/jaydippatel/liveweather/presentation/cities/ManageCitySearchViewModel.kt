package com.jaydippatel.liveweather.presentation.cities

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.core.config.ApiProtectionConfig
import com.jaydippatel.liveweather.domain.model.AddSavedCityResult
import com.jaydippatel.liveweather.domain.model.LocationSearchItem
import com.jaydippatel.liveweather.domain.usecase.AddSavedCityUseCase
import com.jaydippatel.liveweather.domain.usecase.SearchLocationsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ManageCitySearchUiState(
    val query: String = "",
    val results: List<LocationSearchItem> = emptyList(),
    val isLoading: Boolean = false,
    val isEmpty: Boolean = false
)

sealed interface ManageCitySearchUiEvent {
    data class CityAdded(val cityId: String, val cityName: String) : ManageCitySearchUiEvent
    data object CityAlreadySaved : ManageCitySearchUiEvent
    data object SearchFailed : ManageCitySearchUiEvent
    data object AddFailed : ManageCitySearchUiEvent
}

@HiltViewModel
class ManageCitySearchViewModel @Inject constructor(
    private val searchLocations: SearchLocationsUseCase,
    private val addSavedCity: AddSavedCityUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ManageCitySearchUiState())
    val uiState = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<ManageCitySearchUiEvent>()
    val uiEvent = _uiEvent.asSharedFlow()

    private var searchJob: Job? = null

    fun onQueryChanged(query: String) {
        searchJob?.cancel()
        val trimmed = query.trim()
        _uiState.update {
            it.copy(
                query = query,
                results = emptyList(),
                isLoading = trimmed.isNotEmpty(),
                isEmpty = false
            )
        }
        if (trimmed.isEmpty()) return

        searchJob = viewModelScope.launch {
            delay(ApiProtectionConfig.SEARCH_DEBOUNCE_MILLIS)
            searchLocations(trimmed)
                .onSuccess { results ->
                    _uiState.update {
                        it.copy(results = results, isLoading = false, isEmpty = results.isEmpty())
                    }
                }
                .onFailure { error ->
                    if (error is CancellationException) throw error
                    _uiState.update { it.copy(isLoading = false, isEmpty = false) }
                    _uiEvent.emit(ManageCitySearchUiEvent.SearchFailed)
                }
        }
    }

    fun onCitySelected(city: LocationSearchItem) {
        viewModelScope.launch {
            try {
                when (val result = addSavedCity(city)) {
                    is AddSavedCityResult.Added ->
                        _uiEvent.emit(ManageCitySearchUiEvent.CityAdded(result.cityId, city.name))
                    is AddSavedCityResult.AlreadyExists ->
                        _uiEvent.emit(ManageCitySearchUiEvent.CityAlreadySaved)
                }
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _uiEvent.emit(ManageCitySearchUiEvent.AddFailed)
            }
        }
    }

}
