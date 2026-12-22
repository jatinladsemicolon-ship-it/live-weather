package com.jaydippatel.liveweather.presentation.home

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.os.Bundle
import android.widget.Toast
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.IdRes
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import com.google.android.material.snackbar.Snackbar
import com.jaydippatel.common.extension.applyExpanded
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseFragment
import com.jaydippatel.common.presentation.dialog.NoInternetDialog
import com.jaydippatel.common.presentation.shimmer.LoadStateController
import com.jaydippatel.common.presentation.shimmer.LoadUiState
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.FragmentHomeBinding
import com.jaydippatel.liveweather.domain.model.AirQualityInfo
import com.jaydippatel.liveweather.domain.model.AirQualityLevel
import com.jaydippatel.liveweather.domain.model.WeatherOverview
import com.jaydippatel.liveweather.presentation.airquality.AirQualityActivity
import com.jaydippatel.liveweather.presentation.airquality.AirQualityCategories
import com.jaydippatel.liveweather.presentation.dialog.NotificationPermissionDialogFragment
import com.jaydippatel.liveweather.presentation.dialog.QuickSetupDialogFragment
import com.jaydippatel.liveweather.presentation.dialog.RateUsDialogFragment
import com.jaydippatel.liveweather.presentation.dialog.RateUsSessionHelper
import com.jaydippatel.liveweather.presentation.splash.SplashViewModel
import com.jaydippatel.liveweather.presentation.alert.WeatherAlertActivity
import com.jaydippatel.liveweather.presentation.cities.ManageCitiesActivity
import com.jaydippatel.liveweather.presentation.settings.SettingsActivity
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplayFormatter
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplaySettings
import com.jaydippatel.liveweather.presentation.settings.WeatherSettingsPreferences
import com.jaydippatel.liveweather.presentation.weather.WeatherConditionIconMapper
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import java.util.Locale
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

interface MainTabNavigator {
    fun selectTab(@IdRes tabId: Int)
}

@AndroidEntryPoint
class HomeFragment : BaseFragment<FragmentHomeBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentHomeBinding
        get() = FragmentHomeBinding::inflate

    private val viewModel: HomeViewModel by activityViewModels()
    private var liveDotAnimator: ObjectAnimator? = null
    private val weatherSettings by lazy { WeatherSettingsPreferences(appPreferences) }
    private var displaySettings = WeatherDisplaySettings()
    private var latestWeather: WeatherOverview? = null
    private var isQuickSetupShowing = false
    private var isQuickSetupCheckComplete = false
    private var notificationPromptCheckComplete = false
    private var notificationPromptShowing = false
    private var rateUsCheckStarted = false
    private var hourlyRelayoutRunnable: Runnable? = null
    private var loadStateController: LoadStateController? = null
    private var presentedLoadPhase: HomeLoadPhase? = null

    private val hourlyAdapter: HourlyForecastAdapter by lazy { HourlyForecastAdapter() }
    private val dailyAdapter: DailyForecastAdapter by lazy {
        DailyForecastAdapter {
            navigateToTab(R.id.nav_daily)
        }
    }

    private fun navigateToTab(@IdRes tabId: Int) {
        val navigator = (parentFragment as? MainTabNavigator)
            ?: (activity as? MainTabNavigator)
        navigator?.selectTab(tabId)
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeUiState()
        observeDisplaySettings()

        childFragmentManager.setFragmentResultListener(
            QuickSetupDialogFragment.RESULT_DISMISSED,
            viewLifecycleOwner
        ) { _, _ ->
            isQuickSetupShowing = false
            showNotificationDialogIfNeeded()
        }

        childFragmentManager.setFragmentResultListener(
            NotificationPermissionDialogFragment.RESULT_DISMISSED,
            viewLifecycleOwner
        ) { _, _ ->
            notificationPromptShowing = false
            showRateUsDialogIfNeeded()
        }

        parentFragmentManager.setFragmentResultListener(
            NoInternetDialog.REQUEST_KEY,
            viewLifecycleOwner
        ) { _, result ->
            if (result.getString(NoInternetDialog.RESULT_ACTION) == NoInternetDialog.ACTION_REFRESH) {
                viewModel.retryLoadWeather()
            }
        }

        isQuickSetupShowing =
            childFragmentManager.findFragmentByTag(QuickSetupDialogFragment.TAG) != null
        notificationPromptShowing =
            childFragmentManager.findFragmentByTag(NotificationPermissionDialogFragment.TAG) != null

        viewModel.loadInitialWeatherIfNeeded()
        showQuickSetupDialogIfNeeded()
    }

    private fun observeDisplaySettings() {
        viewLifecycleOwner.lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                weatherSettings.observeDisplaySettings().collect { settings ->
                    displaySettings = settings
                    latestWeather?.let(::bindWeather)
                }
            }
        }
    }

    private fun showQuickSetupDialogIfNeeded() {
        if (isQuickSetupShowing) return

        viewLifecycleOwner.lifecycleScope.launch {
            val quickSetupCompleted = runCatching {
                appPreferences.getBoolean(
                    SplashViewModel.KEY_QUICK_SETUP_COMPLETED,
                    false
                ).first()
            }.getOrDefault(false)

            if (!quickSetupCompleted &&
                childFragmentManager.findFragmentByTag(QuickSetupDialogFragment.TAG) == null
            ) {
                isQuickSetupShowing = true
                kotlinx.coroutines.delay(500L.milliseconds)
                if (isAdded && !isStateSaved) {
                    QuickSetupDialogFragment().show(
                        childFragmentManager,
                        QuickSetupDialogFragment.TAG
                    )
                }
            } else {
                isQuickSetupCheckComplete = true
                showNotificationDialogIfNeeded()
            }
        }
    }

    private fun showNotificationDialogIfNeeded() {
        if (isQuickSetupShowing) return

        val areNotificationsEnabled =
            NotificationManagerCompat.from(requireContext()).areNotificationsEnabled()
        if (areNotificationsEnabled) {
            notificationPromptCheckComplete = true
            latestWeather?.let { showRateUsDialogIfNeeded() }
            return
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val promptShown = runCatching {
                appPreferences.getBoolean(
                    NotificationPermissionDialogFragment.KEY_NOTIFICATION_PROMPT_SHOWN,
                    false
                ).first()
            }.getOrDefault(false)

            if (!promptShown &&
                childFragmentManager.findFragmentByTag(NotificationPermissionDialogFragment.TAG) == null
            ) {
                notificationPromptShowing = true
                NotificationPermissionDialogFragment().show(
                    childFragmentManager,
                    NotificationPermissionDialogFragment.TAG
                )
            }
            notificationPromptCheckComplete = true
            if (!notificationPromptShowing) {
                latestWeather?.let { showRateUsDialogIfNeeded() }
            }
        }
    }

    private fun showRateUsDialogIfNeeded() {
        if (latestWeather == null) return
        if (isQuickSetupShowing || notificationPromptShowing || rateUsCheckStarted) return
        if (childFragmentManager.findFragmentByTag(RateUsDialogFragment.TAG) != null) return

        rateUsCheckStarted = true
        viewLifecycleOwner.lifecycleScope.launch {
            val isCompleted = runCatching {
                appPreferences.getBoolean(SplashViewModel.KEY_RATE_US_COMPLETED, false).first()
            }.getOrDefault(false)

            if (isCompleted) return@launch

            val currentSession = runCatching {
                appPreferences.getInt(SplashViewModel.KEY_APP_SESSION_COUNT, 0).first()
            }.getOrDefault(0)

            val sessionConfig = runCatching {
                appPreferences.getString(
                    SplashViewModel.KEY_RATE_US_SESSION_CONFIG,
                    SplashViewModel.DEFAULT_RATE_US_SESSION_CONFIG
                ).first()
            }.getOrDefault(SplashViewModel.DEFAULT_RATE_US_SESSION_CONFIG)

            val isMatched = RateUsSessionHelper.isSessionMatched(currentSession, sessionConfig)
            if (!isMatched) return@launch

            val shownSessionsString = runCatching {
                appPreferences.getString(SplashViewModel.KEY_RATE_US_SHOWN_SESSIONS, "").first()
            }.getOrDefault("")

            val shownSessionsSet = shownSessionsString.split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()

            if (shownSessionsSet.contains(currentSession.toString())) return@launch

            // Record current session as prompted
            val updatedSessionsString = (shownSessionsSet + currentSession.toString()).joinToString(",")
            appPreferences.putString(SplashViewModel.KEY_RATE_US_SHOWN_SESSIONS, updatedSessionsString)

            // Prompt Rate Us Dialog
            RateUsDialogFragment().show(childFragmentManager, RateUsDialogFragment.TAG)
        }
    }

    private fun setupViews() {
        loadStateController = LoadStateController(
            host = binding.root,
            skeleton = binding.shimmerHome,
            content = binding.refreshHome
        )
        if (viewModel.uiState.value.weather == null) {
            binding.refreshHome.isVisible = false
        }
        binding.refreshHome.setColorSchemeResources(com.jaydippatel.liveweather.R.color.primary)
        binding.refreshHome.setOnRefreshListener {
            if (viewModel.uiState.value.isLoading) {
                binding.refreshHome.isRefreshing = false
            } else if (!viewModel.refreshWeather()) {
                binding.refreshHome.isRefreshing = false
            }
        }

        binding.rvHourlyForecast.apply {
            adapter = hourlyAdapter
            setHasFixedSize(true)
            itemAnimator = null
        }

        binding.rvDailyForecast.apply {
            adapter = dailyAdapter
            itemAnimator = null
        }

        binding.locationToolbar.setOnLocationClickListener {
            requireContext().launchActivity<ManageCitiesActivity>()
        }

        binding.locationToolbar.setOnSearchClickListener {
            requireContext().launchActivity<ManageCitiesActivity>()
        }

        binding.locationToolbar.setOnSettingsClickListener {
            requireContext().launchActivity<SettingsActivity>()
        }

        binding.cardAlert.setOnClickListener {
            val weather = viewModel.uiState.value.weather ?: return@setOnClickListener
            requireContext().launchActivity<WeatherAlertActivity> {
                putString(
                    WeatherAlertActivity.EXTRA_LOCATION_QUERY,
                    "${weather.latitude},${weather.longitude}"
                )
            }
        }

        binding.headerHourly.setOnClickListener { viewModel.toggleHourlySection() }
        binding.headerDetails.setOnClickListener { viewModel.toggleDetailsSection() }
        binding.headerDaily.setOnClickListener { viewModel.toggleDailySection() }
        binding.headerSunrise.setOnClickListener { viewModel.toggleSunriseSection() }
        binding.headerRadar.setOnClickListener { viewModel.toggleRadarSection() }
        binding.headerAqi.setOnClickListener { viewModel.toggleAqiSection() }
        binding.contentAirQuality.setOnClickListener {
            val airQuality = viewModel.uiState.value.weather?.airQuality
                ?: return@setOnClickListener
            requireContext().launchActivity<AirQualityActivity> {
                putInt(AirQualityActivity.EXTRA_AQI_SCORE, airQuality.aqiScore)
                putString(AirQualityActivity.EXTRA_AQI_LEVEL, airQuality.level.name)
            }
        }

        binding.btnViewAllHourly.setOnClickListener {
            navigateToTab(R.id.nav_hourly)
        }

        binding.btnViewAllDaily.setOnClickListener {
            navigateToTab(R.id.nav_daily)
        }

        binding.btnViewFullRadar.setOnClickListener {
            navigateToTab(R.id.nav_radar)
        }

        binding.cardRadarMapPreview.setOnClickListener {
            navigateToTab(R.id.nav_radar)
        }
    }

    private fun observeUiState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        state.weather?.let { weather ->
                            bindWeather(weather)
                            showRateUsDialogIfNeeded()
                        }
                        with(binding) {
                            renderLoadState(state)
                            refreshHome.isRefreshing = state.isRefreshing

                            binding.hourlyContainer.applyExpanded(
                                state.isHourlyExpanded,
                                binding.ivHourlyExpand
                            )

                            if (state.isHourlyExpanded) {
                                val hourlyList = rvHourlyForecast
                                hourlyRelayoutRunnable?.let { hourlyList.removeCallbacks(it) }
                                val relayout = Runnable {
                                    if (!hourlyList.isAttachedToWindow) return@Runnable
                                    hourlyList.suppressLayout(false)
                                    hourlyList.requestLayout()
                                    hourlyList.adapter?.notifyDataSetChanged()
                                }
                                hourlyRelayoutRunnable = relayout
                                hourlyList.postDelayed(relayout, 250L)
                            }

                            gridWeatherDetails.applyExpanded(state.isDetailsExpanded, ivDetailsExpand)
                            rvDailyForecast.applyExpanded(state.isDailyExpanded, ivDailyExpand)
                            contentSunriseSunset.applyExpanded(state.isSunriseExpanded, ivSunriseExpand)
                            cardRadarMapPreview.applyExpanded(state.isRadarExpanded, ivRadarExpand)
                            contentAirQuality.applyExpanded(state.isAqiExpanded, ivAqiExpand)
                        }
                    }
                }
                launch {
                    viewModel.uiEvent.collect { event ->
                        when (event) {
                            HomeUiEvent.ShowLoadError -> {
                                NoInternetDialog.showIfOffline(
                                    context = requireContext(),
                                    fragmentManager = parentFragmentManager,
                                    cancelable = viewModel.uiState.value.weather != null
                                ) {
                                    showSnackbar(
                                        message = getString(R.string.weather_load_error),
                                        duration = Snackbar.LENGTH_LONG,
                                        actionText = getString(R.string.retry)
                                    ) {
                                        viewModel.retryLoadWeather()
                                    }
                                }
                            }
                            HomeUiEvent.ShowRefreshCooldown -> {
                                Toast.makeText(
                                    requireContext(),
                                    R.string.home_refresh_cooldown_message,
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun renderLoadState(state: HomeUiState) {
        val phase = if (state.weather == null && state.isLoading) {
            HomeLoadPhase.LOADING
        } else {
            HomeLoadPhase.CONTENT
        }
        if (phase == presentedLoadPhase) return
        presentedLoadPhase = phase
        val controller = loadStateController ?: return
        if (phase == HomeLoadPhase.LOADING) {
            binding.refreshHome.isVisible = false
            controller.render(LoadUiState.Loading)
        } else {
            controller.render(LoadUiState.Content(state.weather))
        }
    }

    private fun bindWeather(weather: WeatherOverview) {
        latestWeather = weather
        binding.locationToolbar.bindLocation(weather.cityRegionDisplay, weather.country)

        val updatedLabel = weather.lastUpdatedEpoch.takeIf { it > 0L }?.let {
            getString(
                R.string.weather_updated_as_of,
                WeatherDisplayFormatter.formatLastUpdated(
                    it,
                    weather.timeZoneId,
                    displaySettings
                )
            )
        }
        binding.tvUpdate.text = updatedLabel
        binding.tvUpdate.isVisible = updatedLabel != null

        binding.tvHeroTemp.text =
            WeatherDisplayFormatter.formatTemperature(requireContext(), weather.tempC, displaySettings)
        binding.tvCondition.text = weather.conditionText
        binding.tvHighLowFeels.text = WeatherDisplayFormatter.formatHighLowFeelsLike(
            requireContext(),
            weather.highC,
            weather.lowC,
            weather.feelsLikeC,
            displaySettings
        )
        binding.ivHeroWeather.setImageResource(
            WeatherConditionIconMapper.map(weather.conditionCode, weather.isDay)
        )

        val alert = weather.alert
        binding.cardAlert.isVisible = alert != null
        if (alert != null) {
            binding.tvAlertTitle.text = alert.title
        }

        hourlyAdapter.submitList(weather.hourlyForecast.take(HOME_HOURLY_ITEM_COUNT))
        dailyAdapter.submitList(weather.dailyForecast)
        hourlyAdapter.updateDisplaySettings(displaySettings, weather.timeZoneId)
        dailyAdapter.updateDisplaySettings(displaySettings)

        val details = weather.weatherDetails
        binding.tvPrecipitationValue.text = getString(R.string.percent_format, details.precipitationPct)
        binding.tvUvValue.text = String.format(Locale.getDefault(), "%d", details.uvIndex)
        binding.tvDewPointValue.text =
            WeatherDisplayFormatter.formatTemperature(requireContext(), details.dewPointC, displaySettings)
        binding.tvHumidityValue.text = getString(R.string.percent_format, details.humidityPct)
        binding.tvCloudCoverValue.text = getString(R.string.percent_format, details.cloudCoverPct)
        binding.tvVisibilityValue.text =
            WeatherDisplayFormatter.formatVisibility(requireContext(), details.visibilityKm, displaySettings)

        val sunriseSunset = weather.sunriseSunset
        binding.cardSunriseSunset.isVisible = sunriseSunset != null
        if (sunriseSunset != null) {
            binding.tvSunriseTime.text =
                WeatherDisplayFormatter.formatClock(sunriseSunset.sunrise, displaySettings)
            binding.tvSunsetTime.text =
                WeatherDisplayFormatter.formatClock(sunriseSunset.sunset, displaySettings)
            binding.tvDayLength.text = getString(
                R.string.length_of_day_format,
                sunriseSunset.dayLength
            )
        }

        val radar = weather.radarPreview
        binding.cardRadar.isVisible = radar != null
        if (radar != null) {
            val targetDotParams =
                binding.viewRadarTargetDot.layoutParams as ConstraintLayout.LayoutParams
            targetDotParams.horizontalBias = radar.pinOffsetXFrac
            targetDotParams.verticalBias = radar.pinOffsetYFrac
            binding.viewRadarTargetDot.layoutParams = targetDotParams

            binding.ivRadarBaseMap.load(radar.baseMapTileUrl) {
                crossfade(true)
                listener(
                    onError = { _, _ ->
                        radar.fallbackBaseMapTileUrl?.let { fallback ->
                            binding.ivRadarBaseMap.load(fallback) { crossfade(true) }
                        }
                    }
                )
            }
            val hasLiveRadar = radar.radarOverlayTileUrl != null
            binding.ivRadarOverlay.isVisible = hasLiveRadar
            binding.badgeLive.isVisible = hasLiveRadar
            if (hasLiveRadar) {
                binding.ivRadarOverlay.load(radar.radarOverlayTileUrl) { crossfade(true) }
                startLiveDotPulse()
            } else {
                stopLiveDotPulse()
            }
        } else {
            stopLiveDotPulse()
        }

        val airQuality = weather.airQuality
        binding.cardAirQuality.isVisible = airQuality != null
        if (airQuality != null) {
            bindAirQuality(airQuality)
        }
    }

    private fun bindAirQuality(airQuality: AirQualityInfo) {
        val context = requireContext()
        val category =  AirQualityCategories.forLevel(airQuality.level)
        binding.progressAqi.progress = airQuality.aqiScore.coerceIn(0, MAX_AQI_SCORE)
        binding.tvAqiScore.text = String.format(Locale.getDefault(), "%d", airQuality.aqiScore)

        val descRes = when (airQuality.level) {
            AirQualityLevel.GOOD -> R.string.aqi_good_desc
            AirQualityLevel.MODERATE -> R.string.aqi_moderate_desc
            AirQualityLevel.SENSITIVE -> R.string.aqi_sensitive_desc
            AirQualityLevel.UNHEALTHY -> R.string.aqi_unhealthy_desc
            AirQualityLevel.VERY_UNHEALTHY -> R.string.aqi_very_unhealthy_desc
            AirQualityLevel.HAZARDOUS -> R.string.aqi_hazardous_desc
        }

        val statusColor = ContextCompat.getColor(context, category.colorRes)
        binding.tvAqiStatus.setText(category.titleRes)
        binding.tvAqiStatus.setTextColor(statusColor)
        binding.tvAqiDescription.setText(descRes)
        binding.progressAqi.setIndicatorColor(statusColor)
        binding.progressAqi.trackColor =
            ContextCompat.getColor(context, category.trackColorRes)
    }

    private fun startLiveDotPulse() {
        if (liveDotAnimator?.isRunning == true) return
        liveDotAnimator = ObjectAnimator.ofFloat(
            binding.viewLiveDot,
            View.ALPHA,
            1.0f,
            0.35f
        ).apply {
            duration = 800L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }
    }

    private fun stopLiveDotPulse() {
        liveDotAnimator?.cancel()
        liveDotAnimator = null
    }

    private companion object {
        const val MAX_AQI_SCORE = 500
        const val HOME_HOURLY_ITEM_COUNT = 24
    }

    private enum class HomeLoadPhase {
        LOADING,
        CONTENT
    }

    override fun onDestroyView() {
        stopLiveDotPulse()
        hourlyRelayoutRunnable?.let { runnable ->
            binding.rvHourlyForecast.removeCallbacks(runnable)
        }
        hourlyRelayoutRunnable = null
        loadStateController?.release()
        loadStateController = null
        presentedLoadPhase = null
        super.onDestroyView()
    }
}
