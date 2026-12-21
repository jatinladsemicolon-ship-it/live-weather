package com.jaydippatel.liveweather.alarmclockModule.domain.usecase

import com.jaydippatel.liveweather.alarmclockModule.domain.model.WorldClock
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.WorldClockRepository
import javax.inject.Inject

class GetAvailableCitiesUseCase @Inject constructor(
    private val repository: WorldClockRepository
) {
    operator fun invoke(): List<WorldClock> = repository.getAvailableCities()
}
