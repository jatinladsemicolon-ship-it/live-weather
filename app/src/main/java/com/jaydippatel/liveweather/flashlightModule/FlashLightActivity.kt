package com.jaydippatel.liveweather.flashlightModule

import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityFlashLightBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class FlashLightActivity : BaseActivity<ActivityFlashLightBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityFlashLightBinding
        get() = ActivityFlashLightBinding::inflate

    private val viewModel: FlashlightViewModel by viewModels()

    override fun onCreated(savedInstanceState: Bundle?) {
        setupClickListeners()
        observeViewModel()
    }

    private fun setupClickListeners() {
        binding.appToolbar.setTitle(getString(R.string.flashlight_title))
        binding.btnPower.setOnClickListener { viewModel.onPowerClicked() }
        binding.btnSos.setOnClickListener { viewModel.onSosClicked() }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect(::render) }
                launch { viewModel.events.collect(::handleEvent) }
            }
        }
    }

    private fun render(state: FlashlightUiState) {
        // isSelected drives the background / tint selectors of the buttons and their children.
        binding.btnPower.isSelected = state.isLit
        binding.btnSos.isSelected = state.isSosActive

        binding.tvSos.setText(
            if (state.isSosActive) R.string.flashlight_disable_sos else R.string.flashlight_enable_sos
        )
        binding.tvHint.setText(
            when {
                !state.isAvailable -> R.string.flashlight_unavailable
                state.isSosActive -> R.string.flashlight_tap_to_stop_sos
                state.isLit -> R.string.flashlight_tap_to_turn_off
                else -> R.string.flashlight_tap_to_turn_on
            }
        )

        val percent = state.batteryPercent
        binding.tvBattery.isVisible = percent != null
        if (percent != null) {
            binding.tvBattery.text = getString(R.string.flashlight_battery, percent)
        }

        val controlsAlpha = if (state.isAvailable) 1f else DISABLED_ALPHA
        binding.btnPower.alpha = controlsAlpha
        binding.btnSos.alpha = controlsAlpha
    }

    private fun handleEvent(event: FlashlightEvent) {
        when (event) {
            is FlashlightEvent.ShowMessage -> showSnackbar(getString(event.messageRes))
        }
    }

    companion object {
        const val DISABLED_ALPHA = 0.4f
    }
}
