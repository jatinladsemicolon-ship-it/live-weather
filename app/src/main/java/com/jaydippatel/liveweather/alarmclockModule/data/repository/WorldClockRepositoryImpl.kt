package com.jaydippatel.liveweather.alarmclockModule.data.repository

import com.jaydippatel.liveweather.alarmclockModule.data.datasource.WorldClockLocalDataSource
import com.jaydippatel.liveweather.alarmclockModule.domain.model.WorldClock
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.WorldClockRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WorldClockRepositoryImpl @Inject constructor(
    private val localDataSource: WorldClockLocalDataSource
) : WorldClockRepository {

    override fun observeSavedClocks(): Flow<List<WorldClock>> {
        return localDataSource.observeSavedClocks()
    }

    override suspend fun getSavedClocks(): List<WorldClock> {
        return localDataSource.observeSavedClocks().first()
    }

    override suspend fun saveClocks(clocks: List<WorldClock>) {
        localDataSource.saveClocks(clocks)
    }

    override fun getAvailableCities(): List<WorldClock> {
        return localDataSource.getAvailableCities()
    }
}
