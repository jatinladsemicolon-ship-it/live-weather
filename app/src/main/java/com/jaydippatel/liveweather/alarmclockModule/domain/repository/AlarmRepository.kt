package com.jaydippatel.liveweather.alarmclockModule.domain.repository

import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.domain.model.AlarmSound
import kotlinx.coroutines.flow.Flow

interface AlarmRepository {
    fun observeAlarms(): Flow<List<Alarm>>
    suspend fun getAlarms(): List<Alarm>
    suspend fun saveAlarms(alarms: List<Alarm>)
    suspend fun seedDefaultsIfEmpty()
    suspend fun getAvailableSounds(): List<AlarmSound>
    suspend fun addCustomSound(sourceUri: String, displayName: String): AlarmSound
    fun defaultSound(): AlarmSound
}
