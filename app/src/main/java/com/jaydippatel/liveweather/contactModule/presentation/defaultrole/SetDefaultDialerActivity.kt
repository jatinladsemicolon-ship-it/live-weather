package com.jaydippatel.liveweather.contactModule.presentation.defaultrole

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.presentation.dialer.DialerActivity
import com.jaydippatel.liveweather.databinding.ActivitySetDefaultDialerBinding
import com.jaydippatel.liveweather.presentation.common.PermissionRequiredDialog
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SetDefaultDialerActivity : BaseActivity<ActivitySetDefaultDialerBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySetDefaultDialerBinding
        get() = ActivitySetDefaultDialerBinding::inflate

    private val viewModel: SetDefaultDialerViewModel by viewModels()

    private val requestDialerRoleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.onRolePickerResult()
    }

    override fun onBackPress(): Boolean = true

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeViewModel()
        supportFragmentManager.setFragmentResultListener(
            PermissionRequiredDialog.REQUEST_KEY,
            this
        ) { _, bundle ->
            if (bundle.getBoolean(PermissionRequiredDialog.RESULT_CONTINUE)) {
                viewModel.onPermissionRequiredContinue()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDefaultDialerStatus()
    }

    private fun setupViews() {
        with(binding) {
            btnSetDefaultApp.setOnClickListener {
                viewModel.onSetDefaultClicked()
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        renderState(state)
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        handleEvent(event)
                    }
                }
            }
        }
    }

    private fun renderState(state: SetDefaultDialerUiState) {
        with(binding) {
            btnSetDefaultApp.isEnabled = !state.isRequestInProgress && !state.isDefaultDialer
        }
    }

    private fun handleEvent(event: SetDefaultDialerEvent) {
        when (event) {
            SetDefaultDialerEvent.ShowPermissionRequired -> showPermissionRequiredDialog()

            is SetDefaultDialerEvent.LaunchRoleIntent -> {
                try {
                    requestDialerRoleLauncher.launch(event.intent)
                } catch (_: ActivityNotFoundException) {
                    viewModel.onRoleLaunchFailed()
                }
            }

            SetDefaultDialerEvent.OpenDialerHome -> {
                val startTab = intent.getStringExtra(DialerActivity.EXTRA_START_TAB)
                launchActivity<DialerActivity>(finishCurrent = true) {
                    if (!startTab.isNullOrBlank()) {
                        putString(DialerActivity.EXTRA_START_TAB, startTab)
                    }
                }
            }

            SetDefaultDialerEvent.OpenDefaultAppsSettings -> {
                try {
                    requestDialerRoleLauncher.launch(
                        Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                    )
                } catch (_: ActivityNotFoundException) {
                    showSnackbar(getString(R.string.contact_default_app_unavailable))
                }
            }
        }
    }

    private fun showPermissionRequiredDialog() {
        if (supportFragmentManager.findFragmentByTag(PermissionRequiredDialog.TAG) != null) return
        PermissionRequiredDialog.newInstance(
            title = getString(R.string.contact_action_required_title),
            message = getString(R.string.contact_action_required_message),
            cancelLabel = getString(R.string.contact_action_required_cancel),
            continueLabel = getString(R.string.contact_action_required_continue)
        ).show(supportFragmentManager, PermissionRequiredDialog.TAG)
    }
}
