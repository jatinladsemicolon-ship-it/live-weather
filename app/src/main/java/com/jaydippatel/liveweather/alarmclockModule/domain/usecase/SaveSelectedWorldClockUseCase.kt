package com.jaydippatel.liveweather.alarmclockModule.domain.usecase

import com.jaydippatel.liveweather.alarmclockModule.domain.model.WorldClock
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.WorldClockRepository
import javax.inject.Inject

class SaveSelectedWorldClockUseCase @Inject constructor(
    private val repository: WorldClockRepository
) {
    suspend operator fun invoke(clock: WorldClock) {
        val current = repository.getSavedClocks()
        if (current.any { it.timezoneId == clock.timezoneId }) return
        val saved = clock.copy(id = clock.timezoneId)
        repository.saveClocks(current + saved)
    }
}
