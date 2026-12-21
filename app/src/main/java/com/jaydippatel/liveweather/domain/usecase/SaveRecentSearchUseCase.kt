package com.jaydippatel.liveweather.domain.usecase

import com.jaydippatel.liveweather.domain.model.LocationSearchItem
import com.jaydippatel.liveweather.domain.repository.LocationSearchRepository
import javax.inject.Inject

class SaveRecentSearchUseCase @Inject constructor(
    private val repository: LocationSearchRepository
) {
    suspend operator fun invoke(item: LocationSearchItem): Result<Unit> = runCatching {
        repository.saveRecentSearch(item.copy(searchedAt = System.currentTimeMillis()))
    }
}

