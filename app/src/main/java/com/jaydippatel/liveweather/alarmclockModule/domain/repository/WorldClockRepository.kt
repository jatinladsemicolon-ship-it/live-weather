package com.jaydippatel.liveweather.alarmclockModule.domain.repository

import com.jaydippatel.liveweather.alarmclockModule.domain.model.WorldClock
import kotlinx.coroutines.flow.Flow

interface WorldClockRepository {
    fun observeSavedClocks(): Flow<List<WorldClock>>
    suspend fun getSavedClocks(): List<WorldClock>
    suspend fun saveClocks(clocks: List<WorldClock>)
    fun getAvailableCities(): List<WorldClock>
}
