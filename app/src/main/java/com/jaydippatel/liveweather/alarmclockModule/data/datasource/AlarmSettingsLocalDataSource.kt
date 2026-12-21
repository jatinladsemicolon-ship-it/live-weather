package com.jaydippatel.liveweather.alarmclockModule.data.datasource

import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.alarmclockModule.domain.model.AlarmSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AlarmSettingsLocalDataSource @Inject constructor(
    private val appPreferences: AppPreferences
) {

    fun observe(): Flow<AlarmSettings> = combine(
        appPreferences.getBoolean(KEY_24_HOUR, false),
        appPreferences.getBoolean(KEY_GRADUAL_VOLUME, true),
        appPreferences.getBoolean(KEY_VIBRATION, true),
        appPreferences.getInt(KEY_START_WEEK, Calendar.SUNDAY)
    ) { use24Hour, gradualVolume, vibration, startWeek ->
        AlarmSettings(
            use24HourFormat = use24Hour,
            increaseVolumeGradually = gradualVolume,
            isVibrationEnabled = vibration,
            startWeekDay = startWeek
        )
    }

    suspend fun save(settings: AlarmSettings) {
        appPreferences.putBoolean(KEY_24_HOUR, settings.use24HourFormat)
        appPreferences.putBoolean(KEY_GRADUAL_VOLUME, settings.increaseVolumeGradually)
        appPreferences.putBoolean(KEY_VIBRATION, settings.isVibrationEnabled)
        appPreferences.putInt(KEY_START_WEEK, settings.startWeekDay)
    }

    private companion object {
        const val KEY_24_HOUR = "alarm_settings_24_hour"
        const val KEY_GRADUAL_VOLUME = "alarm_settings_gradual_volume"
        const val KEY_VIBRATION = "alarm_settings_vibration"
        const val KEY_START_WEEK = "alarm_settings_start_week"
    }
}
