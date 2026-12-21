package com.jaydippatel.liveweather.domain.model

data class SavedCity(
    val id: String,
    val name: String,
    val region: String,
    val country: String,
    val lat: Double,
    val lon: Double,
    val tzId: String,
    val orderIndex: Int,
    val isDefault: Boolean,
    val temperatureC: Int?,
    val conditionText: String?,
    val conditionIconUrl: String?,
    val weatherFetchedAt: Long?
) {
    val subtitle: String
        get() = listOf(region, country)
            .filter(String::isNotBlank)
            .joinToString(", ")
}

sealed interface AddSavedCityResult {
    data class Added(val cityId: String) : AddSavedCityResult
    data class AlreadyExists(val cityId: String) : AddSavedCityResult
}
