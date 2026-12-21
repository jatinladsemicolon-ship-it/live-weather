package com.jaydippatel.liveweather.domain.usecase

import com.jaydippatel.liveweather.domain.model.LocationSearchItem
import com.jaydippatel.liveweather.domain.repository.LocationSearchRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetRecentSearchesUseCase @Inject constructor(
    private val repository: LocationSearchRepository
) {
    operator fun invoke(): Flow<List<LocationSearchItem>> =
        repository.getRecentSearches()
}

