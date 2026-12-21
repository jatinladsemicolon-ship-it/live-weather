package com.jaydippatel.liveweather.alarmclockModule.data.repository

import com.jaydippatel.liveweather.alarmclockModule.data.datasource.AlarmSettingsLocalDataSource
import com.jaydippatel.liveweather.alarmclockModule.domain.model.AlarmSettings
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.AlarmSettingsRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmSettingsRepositoryImpl @Inject constructor(
    private val localDataSource: AlarmSettingsLocalDataSource
) : AlarmSettingsRepository {

    override fun observe(): Flow<AlarmSettings> = localDataSource.observe()

    override suspend fun save(settings: AlarmSettings) {
        localDataSource.save(settings)
    }
}
