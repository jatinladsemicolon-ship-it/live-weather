package com.jaydippatel.liveweather.notification

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.jaydippatel.common.AppLogger
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.presentation.settings.WeatherNotificationSettings
import com.jaydippatel.liveweather.presentation.settings.WeatherSettingsPreferences
import com.jaydippatel.liveweather.worker.ScheduledWeatherNotificationWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WeatherNotificationScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appPreferences: AppPreferences,
    private val notificationHelper: WeatherNotificationHelper
) {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun syncOnAppStart() {
        notificationHelper.ensureChannelsCreated()
        appScope.launch {
            val settings = try {
                WeatherSettingsPreferences(appPreferences).observeNotificationSettings().first()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (exception: Exception) {
                AppLogger.e(
                    LOG_TAG,
                    "Could not read notification settings at app startup; using defaults.",
                    exception
                )
                WeatherNotificationSettings()
            }
            syncWithSettings(
                settings = settings,
                configuredTimes = WeatherAlertSchedule.defaultTimes,
                replaceSchedule = false
            )
        }
    }

    internal fun syncWithSettings(settings: WeatherNotificationSettings) {
        syncWithSettings(settings, WeatherAlertSchedule.defaultTimes)
    }

    internal fun syncWithSettings(
        settings: WeatherNotificationSettings,
        configuredTimes: List<String>
    ) {
        syncWithSettings(settings, configuredTimes, replaceSchedule = true)
    }

    private fun syncWithSettings(
        settings: WeatherNotificationSettings,
        configuredTimes: List<String>,
        replaceSchedule: Boolean
    ) {
        val workManager = WorkManager.getInstance(context)
        cancelLegacyNotificationWork(workManager)
        val notificationsEnabled =
            settings.weatherAlerts || settings.severeWeatherAlerts || settings.dailyForecast

        if (notificationsEnabled) {
            AppLogger.d(
                LOG_TAG,
                "Syncing shared weather notification work (weather=${settings.weatherAlerts}, severe=${settings.severeWeatherAlerts}, forecast=${settings.dailyForecast}, replace=$replaceSchedule)."
            )
            if (replaceSchedule) {
                workManager.cancelAllWorkByTag(WEATHER_NOTIFICATION_WORK_TAG)
                scheduleNextWeatherNotification(workManager, configuredTimes)
            } else {
                val hasScheduledNotificationWork = try {
                    workManager.getWorkInfosByTag(WEATHER_NOTIFICATION_WORK_TAG)
                        .get()
                        .any { !it.state.isFinished }
                } catch (exception: Exception) {
                    AppLogger.e(
                        LOG_TAG,
                        "Could not inspect scheduled weather notification work; scheduling the next slot.",
                        exception
                    )
                    false
                }
                if (!hasScheduledNotificationWork) {
                    scheduleNextWeatherNotification(workManager, configuredTimes)
                }
            }
        } else {
            AppLogger.d(LOG_TAG, "All weather notifications are disabled; cancelling scheduled notification work.")
            workManager.cancelAllWorkByTag(WEATHER_NOTIFICATION_WORK_TAG)
        }
    }

    internal fun scheduleNextWeatherNotification(
        workManager: WorkManager = WorkManager.getInstance(context),
        configuredTimes: List<String> = WeatherAlertSchedule.defaultTimes
    ) {
        val nowMillis = System.currentTimeMillis()
        val nextRunAtMillis = WeatherAlertSchedule.nextRunAtMillis(
            nowMillis = nowMillis,
            configuredTimes = configuredTimes
        )
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<ScheduledWeatherNotificationWorker>()
            .setInitialDelay(nextRunAtMillis - nowMillis, TimeUnit.MILLISECONDS)
            .setConstraints(constraints)
            .setInputData(
                workDataOf(WEATHER_NOTIFICATION_TIMES_INPUT to configuredTimes.toTypedArray())
            )
            .addTag(WEATHER_NOTIFICATION_WORK_TAG)
            .build()

        workManager.enqueueUniqueWork(
            "$WORK_WEATHER_NOTIFICATIONS-$nextRunAtMillis",
            ExistingWorkPolicy.KEEP,
            request
        )
        val nextRunLabel = java.text.DateFormat.getDateTimeInstance().format(
            java.util.Date(nextRunAtMillis)
        )
        AppLogger.d(
            LOG_TAG,
            "Scheduled next shared weather notification check for $nextRunLabel local time (workId=${request.id})."
        )
    }

    private fun cancelLegacyNotificationWork(
        workManager: WorkManager = WorkManager.getInstance(context)
    ) {
        workManager.cancelUniqueWork(WORK_WEATHER_ALERTS)
        workManager.cancelAllWorkByTag(WEATHER_ALERT_WORK_TAG)
        workManager.cancelUniqueWork(WORK_DAILY_FORECAST)
    }

    private companion object {
        const val WORK_WEATHER_ALERTS = "work_weather_alerts"
        const val WORK_DAILY_FORECAST = "work_daily_forecast"
        const val WORK_WEATHER_NOTIFICATIONS = "work_weather_notifications"
        const val WEATHER_ALERT_WORK_TAG = "tag_weather_alert_checks"
        const val LOG_TAG = "WeatherNotificationScheduler"
    }
}
