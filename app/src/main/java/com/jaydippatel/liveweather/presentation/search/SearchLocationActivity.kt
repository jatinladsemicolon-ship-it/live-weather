package com.jaydippatel.liveweather.presentation.search

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.NoInternetDialog
import com.jaydippatel.liveweather.databinding.ActivitySearchLocationBinding
import com.jaydippatel.liveweather.domain.model.LocationSearchItem
import com.jaydippatel.liveweather.presentation.common.LocationAcquiringController
import com.jaydippatel.liveweather.presentation.home.MainActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import com.jaydippatel.liveweather.R

@AndroidEntryPoint
class SearchLocationActivity : BaseActivity<ActivitySearchLocationBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySearchLocationBinding
        get() = ActivitySearchLocationBinding::inflate

    private val viewModel: SearchLocationViewModel by viewModels()

    private val recentSearchAdapter: RecentSearchAdapter by lazy {
        RecentSearchAdapter(::onLocationSelected)
    }

    private val locationResultAdapter: LocationResultAdapter by lazy {
        LocationResultAdapter(::onLocationSelected)
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.onPermissionResult(granted)
    }

    private val locationAcquiringController by lazy {
        LocationAcquiringController(
            activity = this,
            onCoordinatesAcquired = viewModel::resolveLocationFromCoordinates,
            onErrorMessage = ::showSnackbar
        )
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        locationAcquiringController
        setupViews()
        observeUiState()
        supportFragmentManager.setFragmentResultListener(
            NoInternetDialog.REQUEST_KEY,
            this
        ) { _, result ->
            if (result.getString(NoInternetDialog.RESULT_ACTION) == NoInternetDialog.ACTION_REFRESH) {
                val query = viewModel.uiState.value.query
                if (query.isNotBlank()) {
                    viewModel.onQueryChanged(query)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        locationAcquiringController.onResume()
    }

    override fun onDestroy() {
        locationAcquiringController.destroy()
        super.onDestroy()
    }

    private fun setupViews() {
        binding.btnBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        binding.rvRecentSearches.apply {
            adapter = recentSearchAdapter
            itemAnimator = null
        }

        binding.rvSearchResults.apply {
            adapter = locationResultAdapter
            itemAnimator = null
        }

        binding.etSearchCity.doAfterTextChanged { editable ->
            viewModel.onQueryChanged(editable?.toString().orEmpty())
        }

        binding.btnClearAll.setOnClickListener {
            viewModel.onClearAllClicked()
        }

        binding.chipLocation.setOnClickListener {
            locationAcquiringController.start()
        }
    }

    private fun observeUiState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        val hasRecents = state.recentSearches.isNotEmpty()
                        binding.groupRecentSearches.isVisible = !state.isSearchMode && hasRecents
                        binding.progressLoading.isVisible = state.isSearchMode && state.isLoading
                        binding.rvSearchResults.isVisible =
                            state.isSearchMode && !state.isLoading && !state.isEmptyResults
                        binding.tvEmptyResults.isVisible =
                            state.isSearchMode && !state.isLoading && state.isEmptyResults

                        recentSearchAdapter.submitList(state.recentSearches)
                        locationResultAdapter.submitList(state.searchResults)
                    }
                }
                launch {
                    viewModel.uiEvent.collect { event ->
                        when (event) {
                            is SearchLocationUiEvent.NavigateToMain -> {
                                if (intent.getBooleanExtra(EXTRA_RETURN_TO_RADAR, false)) {
                                    setResult(
                                        Activity.RESULT_OK,
                                        Intent().apply {
                                            putExtra(
                                                EXTRA_RADAR_LOCATION_NAME,
                                                listOf(
                                                    event.location.name,
                                                    event.location.region,
                                                    event.location.country
                                                ).filter(String::isNotBlank).joinToString(", ")
                                            )
                                            putExtra(EXTRA_RADAR_LATITUDE, event.location.lat)
                                            putExtra(EXTRA_RADAR_LONGITUDE, event.location.lon)
                                        }
                                    )
                                    finish()
                                } else {
                                    navigateToMain {
                                        putString(EXTRA_CITY_NAME, event.location.name)
                                        putDouble(EXTRA_LAT, event.location.lat)
                                        putDouble(EXTRA_LON, event.location.lon)
                                    }
                                }
                            }
                            is SearchLocationUiEvent.GpsLocationResolved -> {
                                locationAcquiringController.showResolvedAndDismiss(event.displayName) {
                                    onLocationSelected(event.location)
                                }
                            }
                            SearchLocationUiEvent.GpsResolveFailed -> {
                                locationAcquiringController.dismissAcquiringDialog()
                                showSearchConnectionError()
                            }
                            SearchLocationUiEvent.NavigateToMainWithCurrentLocation -> {
                                if (intent.getBooleanExtra(EXTRA_RETURN_TO_RADAR, false)) {
                                    setResult(
                                        Activity.RESULT_OK,
                                        Intent().putExtra(
                                            EXTRA_RADAR_USE_CURRENT_WEATHER_LOCATION,
                                            true
                                        )
                                    )
                                    finish()
                                } else {
                                    navigateToMain()
                                }
                            }
                            SearchLocationUiEvent.RequestLocationPermission -> {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                            SearchLocationUiEvent.ShowSearchError -> {
                                showSearchConnectionError()
                            }
                            SearchLocationUiEvent.ShowCitySaveError -> {
                                showSnackbar(getString(R.string.search_save_city_error))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun showSearchConnectionError() {
        NoInternetDialog.showIfOffline(
            context = this,
            fragmentManager = supportFragmentManager,
            cancelable = true
        ) {
            showSnackbar(getString(R.string.search_location_error))
        }
    }

    private fun navigateToMain(extras: Bundle.() -> Unit = {}) {
        val intent = Intent(this, MainActivity::class.java).apply {
            val bundle = Bundle().apply(extras)
            if (!bundle.isEmpty) {
                putExtras(bundle)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        startActivity(intent)
        finish()
    }

    private fun onLocationSelected(item: LocationSearchItem) {
        val isRadarLookup = intent.getBooleanExtra(EXTRA_RETURN_TO_RADAR, false)
        viewModel.onLocationSelected(item, saveAsDefault = !isRadarLookup)
    }

    private fun hasLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    companion object {
        const val EXTRA_RETURN_TO_RADAR = "extra_return_to_radar"
        const val EXTRA_RADAR_USE_CURRENT_WEATHER_LOCATION =
            "extra_radar_use_current_weather_location"
        const val EXTRA_RADAR_LOCATION_NAME = "extra_radar_location_name"
        const val EXTRA_RADAR_LATITUDE = "extra_radar_latitude"
        const val EXTRA_RADAR_LONGITUDE = "extra_radar_longitude"
        const val EXTRA_CITY_NAME = "extra_city_name"
        const val EXTRA_LAT = "extra_lat"
        const val EXTRA_LON = "extra_lon"
    }
}
