package com.jaydippatel.liveweather.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jaydippatel.common.AppLogger
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.domain.model.WeatherAlert
import com.jaydippatel.liveweather.domain.repository.WeatherRepository
import com.jaydippatel.liveweather.notification.WEATHER_NOTIFICATION_TIMES_INPUT
import com.jaydippatel.liveweather.notification.WeatherAlertSchedule
import com.jaydippatel.liveweather.notification.WeatherAlertNotificationSelector
import com.jaydippatel.liveweather.notification.WeatherNotificationHelper
import com.jaydippatel.liveweather.notification.WeatherNotificationScheduler
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplayFormatter
import com.jaydippatel.liveweather.presentation.settings.WeatherSettingsPreferences
import com.jaydippatel.liveweather.presentation.weather.WeatherConditionIconMapper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import com.jaydippatel.liveweather.R

@HiltWorker
class ScheduledWeatherNotificationWorker @AssistedInject constructor(
    @Assisted private val appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val weatherRepository: WeatherRepository,
    private val appPreferences: AppPreferences,
    private val notificationHelper: WeatherNotificationHelper,
    private val scheduler: WeatherNotificationScheduler
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        AppLogger.d(TAG, "Shared weather notification check started (workId=$id, attempt=$runAttemptCount).")
        val configuredTimes = inputData.getNullableStringArray(WEATHER_NOTIFICATION_TIMES_INPUT)
            ?.filterNotNull()
            ?: WeatherAlertSchedule.defaultTimes
        val settingsPreferences = WeatherSettingsPreferences(appPreferences)

        val settings = try {
            settingsPreferences.observeNotificationSettings().first()
        } catch (cancellation: CancellationException) {
            AppLogger.d(TAG, "Shared notification check cancelled while reading settings (workId=$id).")
            throw cancellation
        } catch (exception: Exception) {
            AppLogger.e(TAG, "Could not read notification settings; retrying (workId=$id).", exception)
            return Result.retry()
        }

        if (!settings.weatherAlerts && !settings.severeWeatherAlerts && !settings.dailyForecast) {
            AppLogger.d(TAG, "Shared notification check skipped because all settings are disabled (workId=$id).")
            return Result.success()
        }

        scheduler.scheduleNextWeatherNotification(configuredTimes = configuredTimes)
        if (!notificationHelper.canPostNotifications()) {
            AppLogger.d(TAG, "Shared notification check skipped because notifications are not allowed (workId=$id).")
            return Result.success()
        }

        return try {
            val cityQuery = weatherRepository.getSelectedCityQuery().first()
            if (cityQuery.isBlank()) {
                AppLogger.d(TAG, "Shared notification check skipped because no city is selected (workId=$id).")
                return Result.success()
            }

            // forecast.json?alerts=yes provides both the forecast and active alerts in one request.
            val forecast = weatherRepository.getWeatherForNotification(cityQuery)
            AppLogger.d(
                TAG,
                "Weather response received in one request (workId=$id, alertCount=${forecast.alerts.size})."
            )

            if (settings.weatherAlerts || settings.severeWeatherAlerts) {
                notifyForMatchingAlert(forecast.alerts, settings.weatherAlerts, settings.severeWeatherAlerts, cityQuery)
            }
            if (settings.dailyForecast) {
                notifyDailyForecast(forecast, settingsPreferences)
            }
            AppLogger.d(TAG, "Shared weather notification check completed successfully (workId=$id).")
            Result.success()
        } catch (cancellation: CancellationException) {
            AppLogger.d(TAG, "Shared weather notification check cancelled (workId=$id).")
            throw cancellation
        } catch (exception: Exception) {
            AppLogger.e(TAG, "Shared weather notification check failed; retrying (workId=$id).", exception)
            Result.retry()
        }
    }

    private suspend fun notifyForMatchingAlert(
        alerts: List<WeatherAlert>,
        allowGeneral: Boolean,
        allowSevere: Boolean,
        cityQuery: String
    ) {
        val matchingAlert = WeatherAlertNotificationSelector.select(
            alerts = alerts,
            allowGeneral = allowGeneral,
            allowSevere = allowSevere
        ) ?: run {
                AppLogger.d(TAG, "No alert matched the enabled alert settings (workId=$id).")
                return
            }

        val signature =
            "${matchingAlert.title}|${matchingAlert.startTime}|${matchingAlert.endTime}|${matchingAlert.locationDisplay}"
        val lastSignature = appPreferences.getString(KEY_LAST_ALERT_SIGNATURE, "").first()
        if (signature == lastSignature) {
            AppLogger.d(TAG, "Matching alert was already notified; suppressing duplicate (workId=$id).")
            return
        }

        notificationHelper.showAlertNotification(matchingAlert, cityQuery)
        appPreferences.putString(KEY_LAST_ALERT_SIGNATURE, signature)
        AppLogger.d(TAG, "Weather alert notification posted (workId=$id).")
    }

    private suspend fun notifyDailyForecast(
        forecast: com.jaydippatel.liveweather.domain.model.WeatherOverview,
        settingsPreferences: WeatherSettingsPreferences
    ) {
        val displaySettings = try {
            settingsPreferences.observeDisplaySettings().first()
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (exception: Exception) {
            AppLogger.e(
                TAG,
                "Could not read display settings; using default temperature formatting (workId=$id).",
                exception
            )
            null
        }
        val highText = if (displaySettings != null) {
            WeatherDisplayFormatter.formatTemperature(appContext, forecast.highC, displaySettings)
        } else {
            appContext.getString(R.string.temp_degree_format, forecast.highC)
        }
        val lowText = if (displaySettings != null) {
            WeatherDisplayFormatter.formatTemperature(appContext, forecast.lowC, displaySettings)
        } else {
            appContext.getString(R.string.temp_degree_format, forecast.lowC)
        }
        val temperatures = appContext.getString(
            R.string.daily_forecast_notif_temperature_format,
            highText,
            lowText
        )
        val currentTemperature = if (displaySettings != null) {
            WeatherDisplayFormatter.formatTemperature(appContext, forecast.tempC, displaySettings)
        } else {
            appContext.getString(R.string.temp_degree_format, forecast.tempC)
        }
        notificationHelper.showDailyForecastNotification(
            condition = forecast.conditionText,
            location = forecast.cityRegionDisplay,
            currentTemperature = currentTemperature,
            temperatureRange = temperatures,
            conditionIcon = WeatherConditionIconMapper.map(forecast.conditionCode, forecast.isDay)
        )
        AppLogger.d(TAG, "Daily forecast notification posted (workId=$id).")
    }

    private companion object {
        const val TAG = "WeatherNotificationWorker"
        const val KEY_LAST_ALERT_SIGNATURE = "last_notified_alert_signature"
    }
}
