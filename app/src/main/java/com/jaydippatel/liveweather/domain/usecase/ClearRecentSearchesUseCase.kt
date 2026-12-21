package com.jaydippatel.liveweather.domain.usecase

import com.jaydippatel.liveweather.domain.repository.LocationSearchRepository
import javax.inject.Inject

class ClearRecentSearchesUseCase @Inject constructor(
    private val repository: LocationSearchRepository
) {
    suspend operator fun invoke(): Result<Unit> = runCatching {
        repository.clearRecentSearches()
    }
}

