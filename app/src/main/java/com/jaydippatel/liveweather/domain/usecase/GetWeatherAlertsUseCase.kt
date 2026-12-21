package com.jaydippatel.liveweather.domain.usecase

import com.jaydippatel.liveweather.domain.model.WeatherAlert
import com.jaydippatel.liveweather.domain.repository.AlertRepository
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

class GetWeatherAlertsUseCase @Inject constructor(
    private val alertRepository: AlertRepository
) {
    suspend operator fun invoke(query: String): Result<List<WeatherAlert>> =
        try {
            Result.success(alertRepository.getWeatherAlerts(query))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }
}
