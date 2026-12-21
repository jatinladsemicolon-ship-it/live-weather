package com.jaydippatel.liveweather.alarmclockModule.domain.usecase

import com.jaydippatel.liveweather.alarmclockModule.domain.repository.WorldClockRepository
import javax.inject.Inject

class DeleteWorldClockUseCase @Inject constructor(
    private val repository: WorldClockRepository
) {
    suspend operator fun invoke(clockId: String) {
        val remaining = repository.getSavedClocks().filterNot { it.id == clockId }
        repository.saveClocks(remaining)
    }
}
