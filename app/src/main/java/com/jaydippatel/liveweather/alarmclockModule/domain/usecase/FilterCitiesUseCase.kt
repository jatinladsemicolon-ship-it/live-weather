package com.jaydippatel.liveweather.alarmclockModule.domain.usecase

import com.jaydippatel.liveweather.alarmclockModule.domain.model.WorldClock
import javax.inject.Inject

class FilterCitiesUseCase @Inject constructor() {
    operator fun invoke(cities: List<WorldClock>, query: String): List<WorldClock> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return cities
        val lowerQuery = trimmed.lowercase()
        return cities.filter { city ->
            city.cityName.lowercase().contains(lowerQuery) ||
                city.country.lowercase().contains(lowerQuery)
        }
    }
}
