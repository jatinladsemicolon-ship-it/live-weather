package com.jaydippatel.liveweather.presentation.alert

import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.snackbar.Snackbar
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.NoInternetDialog
import com.jaydippatel.liveweather.databinding.ActivityWeatherAlertBinding
import com.jaydippatel.liveweather.presentation.settings.WeatherSettingsPreferences
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import com.jaydippatel.liveweather.R

@AndroidEntryPoint
class WeatherAlertActivity : BaseActivity<ActivityWeatherAlertBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityWeatherAlertBinding
        get() = ActivityWeatherAlertBinding::inflate

    private val viewModel: WeatherAlertViewModel by viewModels()
    private val weatherSettings by lazy { WeatherSettingsPreferences(appPreferences) }
    private val alertAdapter: WeatherAlertAdapter by lazy { WeatherAlertAdapter() }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeUiState()
        observeDisplaySettings()
        supportFragmentManager.setFragmentResultListener(
            NoInternetDialog.REQUEST_KEY,
            this
        ) { _, result ->
            if (result.getString(NoInternetDialog.RESULT_ACTION) == NoInternetDialog.ACTION_REFRESH) {
                viewModel.retry()
            }
        }
        val query = intent.getStringExtra(EXTRA_LOCATION_QUERY)
        viewModel.loadAlerts(query)
    }

    private fun setupViews() {
        binding.btnBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        binding.rvAlerts.apply {
            adapter = alertAdapter
            itemAnimator = null
        }
    }

    private fun observeDisplaySettings() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                weatherSettings.observeDisplaySettings().collect(alertAdapter::updateDisplaySettings)
            }
        }
    }

    private fun observeUiState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        binding.progressLoading.isVisible = state.isLoading
                        binding.rvAlerts.isVisible = !state.isLoading && !state.isEmpty
                        binding.tvEmptyAlerts.isVisible = !state.isLoading && state.isEmpty
                        alertAdapter.submitList(state.alerts)
                    }
                }
                launch {
                    viewModel.uiEvent.collect { event ->
                        when (event) {
                            WeatherAlertUiEvent.ShowLoadError -> {
                                NoInternetDialog.showIfOffline(
                                    context = this@WeatherAlertActivity,
                                    fragmentManager = supportFragmentManager,
                                    cancelable = viewModel.uiState.value.alerts.isNotEmpty()
                                ) {
                                    showSnackbar(
                                        message = getString(R.string.weather_alerts_load_error),
                                        duration = Snackbar.LENGTH_LONG,
                                        actionText = getString(R.string.retry)
                                    ) {
                                        viewModel.retry()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_LOCATION_QUERY = "extra_location_query"
    }
}
