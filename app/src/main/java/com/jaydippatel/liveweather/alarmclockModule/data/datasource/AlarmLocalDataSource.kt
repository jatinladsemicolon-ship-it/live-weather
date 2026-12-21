package com.jaydippatel.liveweather.alarmclockModule.data.datasource

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.alarmclockModule.data.AlarmSoundCatalog
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmLocalDataSource @Inject constructor(
    private val appPreferences: AppPreferences,
    private val gson: Gson,
    private val soundCatalog: AlarmSoundCatalog
) {
    private val listType = object : TypeToken<List<Alarm>>() {}.type

    fun observeAlarms(): Flow<List<Alarm>> {
        return appPreferences.getString(KEY_ALARMS, "").map(::parseAlarms)
    }

    suspend fun getAlarms(): List<Alarm> = observeAlarms().first()

    suspend fun saveAlarms(alarms: List<Alarm>) {
        appPreferences.putString(KEY_ALARMS, gson.toJson(alarms))
    }

    suspend fun seedDefaultsIfEmpty() {
        val existing = getAlarms()
        when {
            existing.isEmpty() || isLegacySeed(existing) -> saveAlarms(defaultPresets())
            isUntitledPresetSeed(existing) -> saveAlarms(
                existing.map { alarm ->
                    alarm.copy(title = PRESET_TITLES[alarm.id].orEmpty())
                }
            )
        }
    }

    private fun defaultPresets(): List<Alarm> {
        val defaultSound = soundCatalog.defaultSound()
        fun preset(
            id: Int,
            hour: Int,
            minute: Int,
            days: Set<Int>,
            enabled: Boolean
        ) = Alarm(
            id = id,
            title = PRESET_TITLES.getValue(id),
            hour = hour,
            minute = minute,
            isAm = true,
            days = days,
            isEnabled = enabled,
            isVibrationEnabled = false,
            snoozeMinutes = Alarm.DEFAULT_SNOOZE_MINUTES,
            ringtoneUri = defaultSound.uri,
            ringtoneName = defaultSound.name
        )
        return listOf(
            preset(id = 9101, hour = 8, minute = 50, days = Alarm.MON_SAT, enabled = true),
            preset(id = 9102, hour = 9, minute = 0, days = Alarm.EVERY_DAY, enabled = true),
            preset(id = 9103, hour = 8, minute = 55, days = Alarm.MON_WED, enabled = true),
            preset(id = 9104, hour = 12, minute = 0, days = emptySet(), enabled = false)
        )
    }

    private fun isLegacySeed(alarms: List<Alarm>): Boolean {
        if (alarms.size != 3) return false
        val ids = alarms.map { it.id }.toSet()
        val titles = alarms.map { it.title }.toSet()
        return ids == setOf(1, 2, 3) &&
            titles == setOf("Morning Alarm", "Workout Time", "Client Meeting")
    }

    private fun isUntitledPresetSeed(alarms: List<Alarm>): Boolean {
        if (alarms.size != 4) return false
        val ids = alarms.map { it.id }.toSet()
        return ids == PRESET_TITLES.keys && alarms.all { it.title.isBlank() }
    }

    private fun parseAlarms(json: String): List<Alarm> {
        if (json.isBlank()) return emptyList()
        return runCatching {
            gson.fromJson<List<Alarm>>(json, listType).orEmpty()
        }.getOrElse { emptyList() }
    }

    private companion object {
        const val KEY_ALARMS = "alarms_list"
        val PRESET_TITLES = mapOf(
            9101 to "Morning Alarm",
            9102 to "Workout Time",
            9103 to "Client Meeting",
            9104 to "Lunch Break"
        )
    }
}
