package com.jaydippatel.liveweather.contactModule.presentation.settings

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.presentation.block.CallBlockActivity
import com.jaydippatel.liveweather.contactModule.presentation.quickcall.QuickCallActivity
import com.jaydippatel.liveweather.contactModule.presentation.recyclebin.RecycleBinActivity
import com.jaydippatel.liveweather.databinding.ActivityDialerSettingsBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class DialerSettingsActivity : BaseActivity<ActivityDialerSettingsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityDialerSettingsBinding
        get() = ActivityDialerSettingsBinding::inflate

    private val viewModel: DialerSettingsViewModel by viewModels()
    private var ignoreSwitchChange = false

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeSettings()
    }

    private fun setupViews() {
        with(binding) {
            toolbar.setTitle(R.string.contact_dialer_settings_title)
            toolbar.setDefaultButtonBackground(R.drawable.bg_sms_round_button)
            toolbar.hideRightAction1()
            toolbar.hideRightAction2()
            toolbar.hideRightAction3()
            switchAfterCall.setOnCheckedChangeListener { _, isChecked ->
                if (!ignoreSwitchChange) viewModel.setAfterCallEnabled(isChecked)
            }
            switchKeypadSound.setOnCheckedChangeListener { _, isChecked ->
                if (!ignoreSwitchChange) viewModel.setKeypadSoundEnabled(isChecked)
            }
            switchKeypadVibration.setOnCheckedChangeListener { _, isChecked ->
                if (!ignoreSwitchChange) viewModel.setKeypadVibrationEnabled(isChecked)
            }
            switchBlockUnknown.setOnCheckedChangeListener { _, isChecked ->
                if (!ignoreSwitchChange) viewModel.setBlockUnknownNumbers(isChecked)
            }
            switchFlashOnCall.setOnCheckedChangeListener { _, isChecked ->
                if (!ignoreSwitchChange) viewModel.setFlashOnCallEnabled(isChecked)
            }
            switchAutoDelete.setOnCheckedChangeListener { _, isChecked ->
                if (!ignoreSwitchChange) viewModel.setAutoDeleteRecycleBin(isChecked)
            }
            rowQuickResponse.setOnClickListener {
                launchActivity<QuickCallActivity>()
            }
            tvBlockedNumbers.setOnClickListener {
                startActivity(Intent(this@DialerSettingsActivity, CallBlockActivity::class.java))
            }
            tvRecycleBin.setOnClickListener {
                launchActivity<RecycleBinActivity>()
            }
        }
    }

    private fun observeSettings() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { renderState(it) }
            }
        }
    }

    private fun renderState(state: DialerSettingsUiState) {
        with(binding) {
            ignoreSwitchChange = true
            switchAfterCall.isChecked = state.afterCallEnabled
            switchKeypadSound.isChecked = state.keypadSoundEnabled
            switchKeypadVibration.isChecked = state.keypadVibrationEnabled
            switchBlockUnknown.isChecked = state.blockUnknownNumbers
            switchFlashOnCall.isChecked = state.flashOnCallEnabled
            switchAutoDelete.isChecked = state.autoDeleteRecycleBin
            ignoreSwitchChange = false
        }
    }
}
