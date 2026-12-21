package com.jaydippatel.liveweather.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.core.config.ApiProtectionConfig
import com.jaydippatel.liveweather.domain.model.LocationSearchItem
import com.jaydippatel.liveweather.domain.usecase.ClearRecentSearchesUseCase
import com.jaydippatel.liveweather.domain.usecase.GetRecentSearchesUseCase
import com.jaydippatel.liveweather.domain.usecase.SaveCityAsDefaultUseCase
import com.jaydippatel.liveweather.domain.usecase.SaveRecentSearchUseCase
import com.jaydippatel.liveweather.domain.usecase.SearchLocationsUseCase
import com.jaydippatel.liveweather.presentation.splash.SplashViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

@HiltViewModel
class SearchLocationViewModel @Inject constructor(
    private val getRecentSearchesUseCase: GetRecentSearchesUseCase,
    private val searchLocationsUseCase: SearchLocationsUseCase,
    private val saveRecentSearchUseCase: SaveRecentSearchUseCase,
    private val saveCityAsDefault: SaveCityAsDefaultUseCase,
    private val clearRecentSearchesUseCase: ClearRecentSearchesUseCase,
    private val appPreferences: AppPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchLocationUiState())
    val uiState: StateFlow<SearchLocationUiState> = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<SearchLocationUiEvent>()
    val uiEvent: SharedFlow<SearchLocationUiEvent> = _uiEvent.asSharedFlow()

    private var searchJob: Job? = null

    init {
        observeRecentSearches()
    }

    private fun observeRecentSearches() {
        viewModelScope.launch {
            getRecentSearchesUseCase().collect { recents ->
                _uiState.update { it.copy(recentSearches = recents) }
            }
        }
    }

    fun onQueryChanged(rawQuery: String) {
        val trimmed = rawQuery.trim()
        searchJob?.cancel()

        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(
                    query = rawQuery,
                    searchResults = emptyList(),
                    isSearchMode = false,
                    isLoading = false,
                    isEmptyResults = false
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                query = rawQuery,
                isSearchMode = true,
                isLoading = true,
                isEmptyResults = false
            )
        }

        searchJob = viewModelScope.launch {
            delay(ApiProtectionConfig.SEARCH_DEBOUNCE_MILLIS)
            searchLocationsUseCase(trimmed)
                .onSuccess { results ->
                    _uiState.update {
                        it.copy(
                            searchResults = results,
                            isLoading = false,
                            isEmptyResults = results.isEmpty()
                        )
                    }
                }
                .onFailure { throwable ->
                    if (throwable is CancellationException) throw throwable
                    _uiState.update {
                        it.copy(
                            searchResults = emptyList(),
                            isLoading = false,
                            isEmptyResults = false
                        )
                    }
                    _uiEvent.emit(SearchLocationUiEvent.ShowSearchError)
                }
        }
    }

    fun onLocationSelected(item: LocationSearchItem, saveAsDefault: Boolean) {
        viewModelScope.launch {
            try {
                if (saveAsDefault) {
                    saveCityAsDefault(item)
                }
                saveRecentSearchUseCase(item)
                appPreferences.putBoolean(SplashViewModel.KEY_LOCATION_ONBOARDING_SHOWN, true)
                _uiEvent.emit(SearchLocationUiEvent.NavigateToMain(item))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _uiEvent.emit(SearchLocationUiEvent.ShowCitySaveError)
            }
        }
    }

    fun onClearAllClicked() {
        viewModelScope.launch {
            clearRecentSearchesUseCase()
        }
    }

    fun onLocationChipClicked(hasLocationPermission: Boolean) {
        viewModelScope.launch {
            if (hasLocationPermission) {
                appPreferences.putBoolean(SplashViewModel.KEY_LOCATION_ONBOARDING_SHOWN, true)
                _uiEvent.emit(SearchLocationUiEvent.NavigateToMainWithCurrentLocation)
            } else {
                _uiEvent.emit(SearchLocationUiEvent.RequestLocationPermission)
            }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        if (!granted) return
        viewModelScope.launch {
            appPreferences.putBoolean(SplashViewModel.KEY_LOCATION_ONBOARDING_SHOWN, true)
            _uiEvent.emit(SearchLocationUiEvent.NavigateToMainWithCurrentLocation)
        }
    }

    fun resolveLocationFromCoordinates(lat: Double, lon: Double) {
        viewModelScope.launch {
            try {
                val location = searchLocationsUseCase("$lat,$lon").getOrNull()?.firstOrNull()
                if (location == null) {
                    _uiEvent.emit(SearchLocationUiEvent.GpsResolveFailed)
                    return@launch
                }
                val displayName = listOf(location.name, location.region, location.country)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(", ")
                    .ifBlank { location.name }
                _uiEvent.emit(SearchLocationUiEvent.GpsLocationResolved(location, displayName))
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                _uiEvent.emit(SearchLocationUiEvent.GpsResolveFailed)
            }
        }
    }

}
