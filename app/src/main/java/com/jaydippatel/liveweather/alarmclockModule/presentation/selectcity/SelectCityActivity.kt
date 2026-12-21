package com.jaydippatel.liveweather.alarmclockModule.presentation.selectcity

import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.presentation.adapter.SelectCityAdapter
import com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel.SelectCityViewModel
import com.jaydippatel.liveweather.databinding.ActivitySelectCityBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SelectCityActivity : BaseActivity<ActivitySelectCityBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySelectCityBinding
        get() = ActivitySelectCityBinding::inflate

    private val viewModel: SelectCityViewModel by viewModels()
    private lateinit var listAdapter: SelectCityAdapter

    override fun onCreated(savedInstanceState: Bundle?) {
        with(binding) {
            listAdapter = SelectCityAdapter(viewModel::onCitySelected)
            rvCities.layoutManager = LinearLayoutManager(this@SelectCityActivity)
            rvCities.adapter = listAdapter

            appToolbar.setLeftIcon(R.drawable.ic_back)
            appToolbar.setConfirmAction { viewModel.onConfirmClicked() }
            appToolbar.showSearch(getString(R.string.alarm_clock_search), viewModel::onQueryChanged)

            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    launch { viewModel.uiState.collect(::render) }
                    launch {
                        viewModel.events.collect { event ->
                            if (event is SelectCityViewModel.Event.Saved) {
                                setResult(RESULT_OK)
                                finish()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun render(state: SelectCityUiState) {
        listAdapter.submit(state.cities, state.selectedTimezoneId)
        binding.appToolbar.setConfirmEnabled(
            state.selectedTimezoneId != null && !state.isSaving
        )
    }
}
