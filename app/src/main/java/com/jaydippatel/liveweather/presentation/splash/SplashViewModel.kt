package com.jaydippatel.liveweather.presentation.splash

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.launcher.setup.LauncherHelper
import com.jaydippatel.liveweather.data.repository.LanguageRepositoryImpl
import com.jaydippatel.liveweather.domain.repository.WeatherRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SplashViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appPreferences: AppPreferences,
    private val weatherRepository: WeatherRepository
) : ViewModel() {

    private val _uiEvent = MutableSharedFlow<SplashUiEvent>(replay = 1)
    val uiEvent: SharedFlow<SplashUiEvent> = _uiEvent.asSharedFlow()

    init {
        incrementSessionCount()
        startSplashTimer()
    }

    private fun incrementSessionCount() {
        viewModelScope.launch {
            runCatching {
                val currentSessions = appPreferences.getInt(KEY_APP_SESSION_COUNT, 0).first()
                appPreferences.putInt(KEY_APP_SESSION_COUNT, currentSessions + 1)
            }
        }
    }

    private fun startSplashTimer() {
        viewModelScope.launch {
            delay(SPLASH_DURATION_MS)

            val isDefaultLauncher = LauncherHelper.isDefaultLauncher(context)

            val isLanguageSelected = runCatching {
                appPreferences.getBoolean(LanguageRepositoryImpl.KEY_LANGUAGE_SELECTED, false).first()
            }.getOrDefault(false)

            val selectedCityQuery = runCatching {
                weatherRepository.getSelectedCityQuery().first()
            }.getOrDefault("")

            val isLocationReady = selectedCityQuery.isNotBlank()

            val event = when {
                !isDefaultLauncher -> SplashUiEvent.NavigateToObPermission
                !isLanguageSelected -> SplashUiEvent.NavigateToObPermission
                !isLocationReady -> SplashUiEvent.NavigateToLocationPermission
                else -> SplashUiEvent.NavigateToMain
            }
            _uiEvent.emit(event)
        }
    }

    companion object {
        const val KEY_LOCATION_ONBOARDING_SHOWN = "is_location_onboarding_shown"
        const val KEY_QUICK_SETUP_COMPLETED = "is_quick_setup_completed"
        const val KEY_APP_SESSION_COUNT = "app_session_count"
        const val KEY_RATE_US_SHOWN_SESSIONS = "rate_us_shown_sessions"
        const val KEY_RATE_US_COMPLETED = "rate_us_completed"
        const val KEY_RATE_US_SESSION_CONFIG = "rate_us_session_config"
        const val DEFAULT_RATE_US_SESSION_CONFIG = "[2,3]"
        const val SPLASH_DURATION_MS = 2_000L
    }
}
