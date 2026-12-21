package com.jaydippatel.liveweather.domain.usecase

import com.jaydippatel.liveweather.domain.model.LocationSearchItem
import com.jaydippatel.liveweather.domain.repository.LocationSearchRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

class SearchLocationsUseCase @Inject constructor(
    private val repository: LocationSearchRepository
) {
    suspend operator fun invoke(query: String): Result<List<LocationSearchItem>> =
        try {
            Result.success(repository.searchLocations(query))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
