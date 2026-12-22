package com.jaydippatel.liveweather.presentation.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.snackbar.Snackbar
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseFragment
import com.jaydippatel.common.presentation.dialog.NoInternetDialog
import com.jaydippatel.liveweather.databinding.FragmentHourlyForecastBinding
import com.jaydippatel.liveweather.domain.model.WeatherOverview
import com.jaydippatel.liveweather.presentation.cities.ManageCitiesActivity
import com.jaydippatel.liveweather.presentation.search.SearchLocationActivity
import com.jaydippatel.liveweather.presentation.settings.SettingsActivity
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplayFormatter
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplaySettings
import com.jaydippatel.liveweather.presentation.settings.WeatherSettingsPreferences
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import com.jaydippatel.liveweather.R

@AndroidEntryPoint
class HourlyForecastFragment : BaseFragment<FragmentHourlyForecastBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentHourlyForecastBinding
        get() = FragmentHourlyForecastBinding::inflate

    private val viewModel: HomeViewModel by activityViewModels()
    private val weatherSettings by lazy { WeatherSettingsPreferences(appPreferences) }
    private val hourlyAdapter = FullHourlyForecastAdapter()
    private var displaySettings = WeatherDisplaySettings()
    private var latestWeather: WeatherOverview? = null

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeWeather()
        observeDisplaySettings()
        parentFragmentManager.setFragmentResultListener(
            NoInternetDialog.REQUEST_KEY,
            viewLifecycleOwner
        ) { _, result ->
            if (result.getString(NoInternetDialog.RESULT_ACTION) == NoInternetDialog.ACTION_REFRESH) {
                viewModel.retryLoadWeather()
            }
        }
    }

    private fun setupViews() {
        hourlyAdapter.setToolbarActions(
            onLocationClick = {
                requireContext().launchActivity<ManageCitiesActivity>()
            },
            onSearchClick = {
                requireContext().launchActivity<SearchLocationActivity>()
            },
            onSettingsClick = {
                requireContext().launchActivity<SettingsActivity>()
            }
        )
        binding.rvHourlyFull.apply {
            adapter = hourlyAdapter
            itemAnimator = null
        }
    }

    private fun observeWeather() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        binding.progressLoading.isVisible = state.isLoading && state.weather == null
                        binding.rvHourlyFull.isVisible = state.weather != null
                        state.weather?.let(::bindWeather)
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
                            HomeUiEvent.ShowRefreshCooldown -> Unit
                        }
                    }
                }
            }
        }
    }

    private fun observeDisplaySettings() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                weatherSettings.observeDisplaySettings().collect { settings ->
                    displaySettings = settings
                    latestWeather?.let(::bindWeather)
                }
            }
        }
    }

    private fun bindWeather(weather: WeatherOverview) {
        latestWeather = weather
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
        hourlyAdapter.submitForecast(
            weather.hourlyForecast,
            weather.timeZoneId,
            displaySettings,
            weather.cityRegionDisplay,
            weather.country,
            updatedLabel
        )
    }
}
