package com.jaydippatel.liveweather.presentation.search

import com.jaydippatel.liveweather.domain.model.LocationSearchItem

data class SearchLocationUiState(
    val query: String = "",
    val recentSearches: List<LocationSearchItem> = emptyList(),
    val searchResults: List<LocationSearchItem> = emptyList(),
    val isSearchMode: Boolean = false,
    val isLoading: Boolean = false,
    val isEmptyResults: Boolean = false
)

sealed interface SearchLocationUiEvent {
    data class NavigateToMain(val location: LocationSearchItem) : SearchLocationUiEvent
    data class GpsLocationResolved(
        val location: LocationSearchItem,
        val displayName: String
    ) : SearchLocationUiEvent
    data object GpsResolveFailed : SearchLocationUiEvent
    data object NavigateToMainWithCurrentLocation : SearchLocationUiEvent
    data object RequestLocationPermission : SearchLocationUiEvent
    data object ShowSearchError : SearchLocationUiEvent
    data object ShowCitySaveError : SearchLocationUiEvent
}
