package com.jaydippatel.liveweather.presentation.cities

import com.jaydippatel.liveweather.domain.model.SavedCity

data class ManageCitiesUiState(
    val cities: List<SavedCity> = emptyList(),
    val isEditing: Boolean = false,
    val isLoading: Boolean = true,
    val failedWeatherCityIds: Set<String> = emptySet()
)

sealed interface ManageCitiesUiEvent {
    data object ShowActionError : ManageCitiesUiEvent
    data object ShowWeatherRefreshError : ManageCitiesUiEvent
    data class GpsCityResolved(
        val displayName: String,
        val added: Boolean,
        val cityId: String?,
        val cityName: String
    ) : ManageCitiesUiEvent
    data object GpsResolveFailed : ManageCitiesUiEvent
}
