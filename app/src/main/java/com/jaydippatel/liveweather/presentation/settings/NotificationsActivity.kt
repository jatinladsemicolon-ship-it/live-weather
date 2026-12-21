package com.jaydippatel.liveweather.presentation.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityNotificationsBinding
import com.jaydippatel.liveweather.databinding.ItemNotificationSettingBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@AndroidEntryPoint
class NotificationsActivity : BaseActivity<ActivityNotificationsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityNotificationsBinding
        get() = ActivityNotificationsBinding::inflate

    private val viewModel: NotificationsViewModel by viewModels()

    private val settings by lazy { WeatherSettingsPreferences(appPreferences) }
    private val switchBindings = mutableMapOf<NotificationSetting, ItemNotificationSettingBinding>()
    private var renderingState = false

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        syncSchedulerWithCurrentSettings()
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        createRows()
        observeSettings()
    }

    private fun createRows() {
        NotificationSetting.entries.forEachIndexed { index, setting ->
            val row = ItemNotificationSettingBinding.inflate(
                layoutInflater,
                binding.layoutNotificationRows,
                false
            )
            row.ivNotificationIcon.setImageResource(setting.iconRes)
            row.tvNotificationTitle.setText(setting.titleRes)
            row.tvNotificationDescription.setText(setting.descriptionRes)
            row.switchNotification.setOnCheckedChangeListener { _, checked ->
                if (!renderingState) {
                    lifecycleScope.launch {
                        try {
                            setting.save(settings, checked)
                            syncSchedulerWithCurrentSettings()
                            if (checked) {
                                requestNotificationPermissionIfNeeded()
                            }
                        } catch (cancellation: CancellationException) {
                            throw cancellation
                        } catch (_: Exception) {
                            renderingState = true
                            row.switchNotification.isChecked = !checked
                            renderingState = false
                            showSnackbar(getString(R.string.settings_save_error))
                        }
                    }
                }
            }
            binding.layoutNotificationRows.addView(row.root)
            switchBindings[setting] = row
            if (index != NotificationSetting.entries.lastIndex) {
                binding.layoutNotificationRows.addView(View(this).apply {
                    setBackgroundColor(
                        ContextCompat.getColor(
                            this@NotificationsActivity,
                            com.jaydippatel.liveweather.R.color.divider_color
                        )
                    )
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        resources.displayMetrics.density.toInt().coerceAtLeast(1)
                    ).apply {
                        marginStart = (60 * resources.displayMetrics.density).toInt()
                    }
                })
            }
        }
    }

    private fun observeSettings() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                settings.observeNotificationSettings().collect { state ->
                    renderingState = true
                    switchBindings[NotificationSetting.WEATHER_ALERTS]
                        ?.switchNotification?.isChecked = state.weatherAlerts
                    switchBindings[NotificationSetting.SEVERE_ALERTS]
                        ?.switchNotification?.isChecked = state.severeWeatherAlerts
                    switchBindings[NotificationSetting.DAILY_FORECAST]
                        ?.switchNotification?.isChecked = state.dailyForecast
                    renderingState = false
                }
            }
        }
    }

    private fun syncSchedulerWithCurrentSettings() {
        viewModel.syncSchedules()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (NotificationManagerCompat.from(this).areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
            startActivity(intent)
        }
    }

    private enum class NotificationSetting(
        val titleRes: Int,
        val descriptionRes: Int,
        val iconRes: Int,
        val save: suspend (WeatherSettingsPreferences, Boolean) -> Unit
    ) {
        WEATHER_ALERTS(
            R.string.weather_alerts,
            R.string.weather_alerts_description,
            R.drawable.ic_st_notification,
            { store, enabled -> store.setWeatherAlerts(enabled) }
        ),
        SEVERE_ALERTS(
            R.string.severe_weather_alerts,
            R.string.severe_weather_alerts_description,
            R.drawable.ic_st_weather,
            { store, enabled -> store.setSevereWeatherAlerts(enabled) }
        ),
        DAILY_FORECAST(
            R.string.daily_forecast_notification,
            R.string.daily_forecast_notification_description,
            R.drawable.ic_nav_daily,
            { store, enabled -> store.setDailyForecast(enabled) }
        )
    }
}
