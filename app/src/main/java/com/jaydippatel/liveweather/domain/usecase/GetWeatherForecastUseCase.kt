package com.jaydippatel.liveweather.domain.usecase

import com.jaydippatel.liveweather.domain.model.WeatherOverview
import com.jaydippatel.liveweather.domain.repository.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class GetWeatherForecastUseCase @Inject constructor(
    private val weatherRepository: WeatherRepository
) {
    suspend operator fun invoke(query: String, days: Int = 7): Result<WeatherOverview> =
        try {
            Result.success(weatherRepository.getWeatherForecast(query, days))
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            Result.failure(exception)
        }

    suspend fun getCachedWeatherForecast(query: String, days: Int = 7): WeatherOverview? =
        weatherRepository.getCachedWeatherForecast(query, days)

    fun getSelectedCityQuery(): Flow<String> =
        weatherRepository.getSelectedCityQuery()

    suspend fun saveSelectedCityQuery(query: String) {
        weatherRepository.saveSelectedCityQuery(query)
    }
}
