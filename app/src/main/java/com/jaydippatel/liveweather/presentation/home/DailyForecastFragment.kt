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
import com.google.gson.Gson
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseFragment
import com.jaydippatel.common.presentation.dialog.NoInternetDialog
import com.jaydippatel.liveweather.databinding.FragmentDailyForecastBinding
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
class DailyForecastFragment : BaseFragment<FragmentDailyForecastBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentDailyForecastBinding
        get() = FragmentDailyForecastBinding::inflate

    private val viewModel: HomeViewModel by activityViewModels()
    private val gson by lazy(LazyThreadSafetyMode.NONE) { Gson() }
    private val weatherSettings by lazy { WeatherSettingsPreferences(appPreferences) }
    private val dailyAdapter = DailyTabForecastAdapter(::openDetails)
    private var displaySettings = WeatherDisplaySettings()
    private var latestWeather: WeatherOverview? = null

    override fun onCreated(savedInstanceState: Bundle?) {
        dailyAdapter.setToolbarActions(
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
        binding.rvDailyFull.adapter = dailyAdapter
        binding.rvDailyFull.itemAnimator = null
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

    private fun observeWeather() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        binding.progressLoading.isVisible = state.isLoading && state.weather == null
                        binding.rvDailyFull.isVisible = state.weather != null
                        binding.tvDailyEmpty.isVisible =
                            !state.isLoading && state.weather?.dailyForecast.isNullOrEmpty()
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
        binding.rvDailyFull.isVisible = weather.dailyForecast.isNotEmpty()
        binding.tvDailyEmpty.isVisible = weather.dailyForecast.isEmpty() && !viewModel.uiState.value.isLoading
        dailyAdapter.submitForecast(
            items = weather.dailyForecast,
            cityRegion = weather.cityRegionDisplay,
            country = weather.country,
            updatedLabel = weather.lastUpdatedEpoch.takeIf { it > 0L }?.let {
                getString(
                    R.string.weather_updated_as_of,
                    WeatherDisplayFormatter.formatLastUpdated(
                        it,
                        weather.timeZoneId,
                        displaySettings
                    )
                )
            },
            settings = displaySettings
        )
    }

    private fun openDetails(date: String) {
        val forecast = latestWeather ?: return
        requireContext().launchActivity<DailyDetailsActivity> {
            putString(DailyDetailsActivity.EXTRA_SELECTED_DATE, date)
            putString(DailyDetailsActivity.EXTRA_WEATHER_JSON, gson.toJson(forecast))
        }
    }
}
