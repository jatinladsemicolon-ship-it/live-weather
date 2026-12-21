package com.jaydippatel.liveweather.presentation.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseFragment
import com.jaydippatel.liveweather.databinding.FragmentPlaceholderTabBinding
import com.jaydippatel.liveweather.presentation.cities.ManageCitiesActivity
import com.jaydippatel.liveweather.presentation.search.SearchLocationActivity
import com.jaydippatel.liveweather.presentation.settings.SettingsActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import com.jaydippatel.liveweather.R

@AndroidEntryPoint
class PlaceholderTabFragment : BaseFragment<FragmentPlaceholderTabBinding>() {

    private val viewModel: HomeViewModel by activityViewModels()

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentPlaceholderTabBinding
        get() = FragmentPlaceholderTabBinding::inflate

    override fun onCreated(savedInstanceState: Bundle?) {
        val label = arguments?.getString(ARG_LABEL).orEmpty()
        binding.tvPlaceholderTitle.text = getString(R.string.coming_soon_format, label)
        binding.locationToolbar.apply {
            setOnLocationClickListener {
                requireContext().launchActivity<ManageCitiesActivity>()
            }
            setOnSearchClickListener {
                requireContext().launchActivity<SearchLocationActivity>()
            }
            setOnSettingsClickListener {
                requireContext().launchActivity<SettingsActivity>()
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    state.weather?.let { weather ->
                        binding.locationToolbar.bindLocation(
                            weather.cityRegionDisplay,
                            weather.country
                        )
                    }
                }
            }
        }
    }

    companion object {
        private const val ARG_LABEL = "arg_label"

        fun newInstance(label: String): PlaceholderTabFragment =
            PlaceholderTabFragment().apply {
                arguments = bundleOf(ARG_LABEL to label)
            }
    }
}
