package com.jaydippatel.liveweather.notification

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.domain.model.WeatherAlert
import com.jaydippatel.liveweather.presentation.alert.WeatherAlertActivity
import com.jaydippatel.liveweather.presentation.home.MainActivity
import com.jaydippatel.liveweather.presentation.settings.SettingsActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WeatherNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun ensureChannelsCreated() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val alertsChannel = NotificationChannel(
            CHANNEL_WEATHER_ALERTS,
            context.getString(R.string.notification_channel_alerts_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_alerts_desc)
        }

        val dailyChannel = NotificationChannel(
            CHANNEL_DAILY_FORECAST,
            context.getString(R.string.notification_channel_daily_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_daily_desc)
        }

        manager.createNotificationChannel(alertsChannel)
        manager.createNotificationChannel(dailyChannel)
    }

    fun canPostNotifications(): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun showAlertNotification(alert: WeatherAlert, cityQuery: String) {
        if (!canPostNotifications()) return
        ensureChannelsCreated()

        val intent = Intent(context, WeatherAlertActivity::class.java).apply {
            putExtra(WeatherAlertActivity.EXTRA_LOCATION_QUERY, cityQuery)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_ALERT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val timeWindow = listOf(alert.startTime, alert.endTime)
            .filter { it.isNotBlank() }
            .joinToString(" - ")
        val body = alert.headline.ifBlank { alert.description }
            .ifBlank { timeWindow }
            .ifBlank { alert.title }
        val isSevere = alert.isSevere
        val title = context.getString(
            if (isSevere) R.string.severe_weather_alert_notif_title
            else R.string.weather_alert_notif_title
        )
        val alertIcon = if (isSevere) R.drawable.ic_warning else R.drawable.ic_notification_bell
        val collapsedView = RemoteViews(context.packageName, R.layout.notification_alert_collapsed).apply {
            setImageViewResource(R.id.iv_notification_type, alertIcon)
            setTextViewText(R.id.tv_notification_title, title)
            setTextViewText(R.id.tv_notification_body, body)
        }
        val expandedView = RemoteViews(context.packageName, R.layout.notification_alert_expanded).apply {
            setImageViewResource(R.id.iv_notification_type, alertIcon)
            setTextViewText(R.id.tv_notification_title, title)
            setTextViewText(R.id.tv_notification_body, body)
            setTextViewText(R.id.tv_notification_location, alert.locationDisplay)
            setViewVisibility(
                R.id.tv_notification_location,
                if (alert.locationDisplay.isBlank()) android.view.View.GONE else android.view.View.VISIBLE
            )
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_WEATHER_ALERTS)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setLargeIcon(if (isSevere) drawableToBitmap(R.drawable.ic_warning) else null)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsedView)
            .setCustomBigContentView(expandedView)
            .setCustomHeadsUpContentView(expandedView)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setSubText(alert.locationDisplay.takeIf { it.isNotBlank() })
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_ALERT, notification)
    }

    fun showDailyForecastNotification(
        condition: String,
        location: String,
        currentTemperature: String,
        temperatureRange: String,
        @DrawableRes conditionIcon: Int
    ) {
        if (!canPostNotifications()) return
        ensureChannelsCreated()

        val collapsedView = RemoteViews(context.packageName, R.layout.notification_forecast_collapsed).apply {
            setTextViewText(R.id.tv_notification_condition, condition)
            setTextViewText(R.id.tv_notification_temperature, currentTemperature)
            setImageViewResource(R.id.iv_notification_weather, conditionIcon)
        }
        val expandedView = RemoteViews(context.packageName, R.layout.notification_forecast_expanded).apply {
            setTextViewText(R.id.tv_notification_condition, condition)
            setTextViewText(R.id.tv_notification_location, location)
            setTextViewText(R.id.tv_notification_temperature, currentTemperature)
            setTextViewText(R.id.tv_notification_range, temperatureRange)
            setImageViewResource(R.id.iv_notification_weather, conditionIcon)
            bindForecastActions(this)
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_DAILY_FORECAST)
            .setSmallIcon(R.drawable.ic_notification_bell)
            .setContentTitle(context.getString(R.string.daily_forecast_notification))
            .setContentText("$condition • $currentTemperature")
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsedView)
            .setCustomBigContentView(expandedView)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(createForecastContentIntent())
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_DAILY, notification)
    }

    private fun bindForecastActions(remoteViews: RemoteViews) {
        check(ForecastNotificationActions.ordered.size == FORECAST_ACTION_SLOTS.size) {
            "Forecast notification action configuration must match the number of action slots."
        }

        ForecastNotificationActions.ordered.zip(FORECAST_ACTION_SLOTS).forEach { (action, slot) ->
            remoteViews.setImageViewResource(slot.iconViewId, action.iconRes)
            remoteViews.setTextViewText(slot.labelViewId, context.getString(action.labelRes))
            remoteViews.setContentDescription(slot.rootViewId, context.getString(action.labelRes))
            remoteViews.setOnClickPendingIntent(
                slot.rootViewId,
                createActionPendingIntent(action)
            )
        }
    }

    private fun createActionPendingIntent(action: ForecastNotificationAction): PendingIntent {
        val intent = when (val destination = action.destination) {
            is ForecastNotificationDestination.MainTab -> Intent(context, MainActivity::class.java).apply {
                putExtra(MainActivity.EXTRA_NOTIFICATION_TAB_ID, destination.tabId)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            ForecastNotificationDestination.Settings -> Intent(context, SettingsActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
        }
        return PendingIntent.getActivity(
            context,
            FORECAST_ACTION_REQUEST_CODE_BASE + action.labelRes,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createForecastContentIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_NOTIFICATION_TAB_ID, R.id.nav_home)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_DAILY,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun drawableToBitmap(@DrawableRes drawableRes: Int): Bitmap? {
        val drawable = ContextCompat.getDrawable(context, drawableRes) ?: return null
        val size = context.resources.getDimensionPixelSize(android.R.dimen.notification_large_icon_width)
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    private companion object {
        const val CHANNEL_WEATHER_ALERTS = "weather_alerts_channel"
        const val CHANNEL_DAILY_FORECAST = "daily_forecast_channel"
        const val NOTIFICATION_ID_ALERT = 1001
        const val NOTIFICATION_ID_DAILY = 1002
        const val FORECAST_ACTION_REQUEST_CODE_BASE = 2000
        val FORECAST_ACTION_SLOTS = listOf(
            ForecastActionSlot(R.id.action_slot_1, R.id.iv_action_icon_1, R.id.tv_action_label_1),
            ForecastActionSlot(R.id.action_slot_2, R.id.iv_action_icon_2, R.id.tv_action_label_2),
            ForecastActionSlot(R.id.action_slot_3, R.id.iv_action_icon_3, R.id.tv_action_label_3),
            ForecastActionSlot(R.id.action_slot_4, R.id.iv_action_icon_4, R.id.tv_action_label_4)
        )
    }

    private data class ForecastActionSlot(
        val rootViewId: Int,
        val iconViewId: Int,
        val labelViewId: Int
    )
}
