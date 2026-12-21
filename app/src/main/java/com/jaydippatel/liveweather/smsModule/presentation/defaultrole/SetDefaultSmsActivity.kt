package com.jaydippatel.liveweather.smsModule.presentation.defaultrole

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
import com.jaydippatel.liveweather.databinding.ActivitySetDefaultSmsBinding
import com.jaydippatel.liveweather.presentation.common.PermissionRequiredDialog
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsInboxActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SetDefaultSmsActivity : BaseActivity<ActivitySetDefaultSmsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySetDefaultSmsBinding
        get() = ActivitySetDefaultSmsBinding::inflate

    private val viewModel: SetDefaultSmsViewModel by viewModels()

    private val requestSmsRoleLauncher = registerForActivityResult(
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
        viewModel.refreshDefaultSmsStatus()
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

    private fun renderState(state: SetDefaultSmsUiState) {
        with(binding) {
            btnSetDefaultApp.isEnabled = !state.isRequestInProgress && !state.isDefaultSmsApp
        }
    }

    private fun handleEvent(event: SetDefaultSmsEvent) {
        when (event) {
            SetDefaultSmsEvent.ShowPermissionRequired -> showPermissionRequiredDialog()

            is SetDefaultSmsEvent.LaunchRoleIntent -> {
                try {
                    requestSmsRoleLauncher.launch(event.intent)
                } catch (_: ActivityNotFoundException) {
                    viewModel.onRoleLaunchFailed()
                }
            }

            SetDefaultSmsEvent.OpenDefaultAppsSettings -> {
                try {
                    requestSmsRoleLauncher.launch(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                } catch (_: ActivityNotFoundException) {
                    showSnackbar(getString(R.string.sms_default_app_unavailable))
                }
            }

            SetDefaultSmsEvent.CompleteRoleGrant -> {
                setResult(RESULT_OK)
                launchActivity<SmsInboxActivity>(finishCurrent = true)
            }

            is SetDefaultSmsEvent.ShowMessage -> {
                showSnackbar(getString(event.messageResId))
            }
        }
    }

    private fun showPermissionRequiredDialog() {
        if (supportFragmentManager.findFragmentByTag(PermissionRequiredDialog.TAG) != null) return
        PermissionRequiredDialog.newInstance(
            title = getString(R.string.sms_action_required_title),
            message = getString(R.string.sms_action_required_message),
            cancelLabel = getString(R.string.sms_action_required_cancel),
            continueLabel = getString(R.string.sms_action_required_continue)
        ).show(supportFragmentManager, PermissionRequiredDialog.TAG)
    }
}
