package com.jaydippatel.liveweather.presentation.cities

import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.NoInternetDialog
import com.jaydippatel.liveweather.databinding.ActivityManageCitySearchBinding
import com.jaydippatel.liveweather.presentation.search.LocationResultAdapter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import com.jaydippatel.liveweather.R

@AndroidEntryPoint
class ManageCitySearchActivity : BaseActivity<ActivityManageCitySearchBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityManageCitySearchBinding
        get() = ActivityManageCitySearchBinding::inflate

    private val viewModel: ManageCitySearchViewModel by viewModels()

    private val resultAdapter by lazy {
        LocationResultAdapter(viewModel::onCitySelected)
    }

    override fun onCreated(savedInstanceState: android.os.Bundle?) {
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.rvSearchResults.adapter = resultAdapter
        binding.etSearchCity.doAfterTextChanged { editable ->
            viewModel.onQueryChanged(editable?.toString().orEmpty())
        }
        observeState()
        observeEvents()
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

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    resultAdapter.submitList(state.results)
                    binding.progressLoading.isVisible = state.isLoading
                    binding.rvSearchResults.isVisible =
                        state.results.isNotEmpty() && !state.isLoading
                    binding.tvEmptyResults.isVisible = state.isEmpty && !state.isLoading
                }
            }
        }
    }

    private fun observeEvents() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiEvent.collect { event ->
                    when (event) {
                        is ManageCitySearchUiEvent.CityAdded -> {
                            launchActivity<CityAddedActivity>(
                                finishCurrent = true
                            ) {
                                putString(CityAddedActivity.EXTRA_CITY_ID, event.cityId)
                                putString(CityAddedActivity.EXTRA_CITY_NAME, event.cityName)
                            }
                        }
                        ManageCitySearchUiEvent.CityAlreadySaved ->
                            showSnackbar(getString(R.string.city_already_saved))
                        ManageCitySearchUiEvent.SearchFailed ->
                            NoInternetDialog.showIfOffline(
                                context = this@ManageCitySearchActivity,
                                fragmentManager = supportFragmentManager,
                                cancelable = true
                            ) {
                                showSnackbar(getString(R.string.search_location_error))
                            }
                        ManageCitySearchUiEvent.AddFailed ->
                            showSnackbar(getString(R.string.manage_cities_action_error))
                    }
                }
            }
        }
    }
}
