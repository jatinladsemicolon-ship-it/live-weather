package com.jaydippatel.liveweather.alarmclockModule.domain.usecase

import com.jaydippatel.liveweather.alarmclockModule.domain.model.WorldClock
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.WorldClockRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveSavedWorldClocksUseCase @Inject constructor(
    private val repository: WorldClockRepository
) {
    operator fun invoke(): Flow<List<WorldClock>> = repository.observeSavedClocks()
}
