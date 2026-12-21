package com.jaydippatel.liveweather.alarmclockModule.data.repository

import android.net.Uri
import com.jaydippatel.liveweather.alarmclockModule.data.AlarmSoundCatalog
import com.jaydippatel.liveweather.alarmclockModule.data.datasource.AlarmCustomSoundDataSource
import com.jaydippatel.liveweather.alarmclockModule.data.datasource.AlarmLocalDataSource
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.domain.model.AlarmSound
import com.jaydippatel.liveweather.alarmclockModule.domain.repository.AlarmRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmRepositoryImpl @Inject constructor(
    private val localDataSource: AlarmLocalDataSource,
    private val soundCatalog: AlarmSoundCatalog,
    private val customSounds: AlarmCustomSoundDataSource
) : AlarmRepository {

    override fun observeAlarms(): Flow<List<Alarm>> = localDataSource.observeAlarms()

    override suspend fun getAlarms(): List<Alarm> = localDataSource.getAlarms()

    override suspend fun saveAlarms(alarms: List<Alarm>) = localDataSource.saveAlarms(alarms)

    override suspend fun seedDefaultsIfEmpty() = localDataSource.seedDefaultsIfEmpty()

    override suspend fun getAvailableSounds(): List<AlarmSound> {
        return soundCatalog.sounds() + customSounds.getCustomSounds()
    }

    override suspend fun addCustomSound(sourceUri: String, displayName: String): AlarmSound {
        return customSounds.import(Uri.parse(sourceUri), displayName)
    }

    override fun defaultSound(): AlarmSound = soundCatalog.defaultSound()
}
