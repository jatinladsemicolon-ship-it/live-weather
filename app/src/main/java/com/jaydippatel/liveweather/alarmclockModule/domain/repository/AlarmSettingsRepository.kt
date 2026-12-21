package com.jaydippatel.liveweather.alarmclockModule.domain.repository

import com.jaydippatel.liveweather.alarmclockModule.domain.model.AlarmSettings
import kotlinx.coroutines.flow.Flow

interface AlarmSettingsRepository {
    fun observe(): Flow<AlarmSettings>
    suspend fun save(settings: AlarmSettings)
}
