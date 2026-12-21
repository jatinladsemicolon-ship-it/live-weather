package com.jaydippatel.liveweather.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.notification.WeatherNotificationScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class NotificationsViewModel @Inject constructor(
    private val appPreferences: AppPreferences,
    private val notificationScheduler: WeatherNotificationScheduler
) : ViewModel() {

    private val settings = WeatherSettingsPreferences(appPreferences)

    fun syncSchedules() {
        viewModelScope.launch {
            val current = runCatching {
                settings.observeNotificationSettings().first()
            }.getOrDefault(WeatherNotificationSettings())
            notificationScheduler.syncWithSettings(current)
        }
    }
}
