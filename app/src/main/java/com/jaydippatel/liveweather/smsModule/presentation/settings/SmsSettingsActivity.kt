package com.jaydippatel.liveweather.smsModule.presentation.settings

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.BuildConfig
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivitySmsSettingsBinding
import com.jaydippatel.liveweather.presentation.dialog.RateUsDialogFragment
import com.jaydippatel.liveweather.presentation.language.LanguageActivity
import com.jaydippatel.liveweather.smsModule.presentation.archive.ArchiveActivity
import com.jaydippatel.liveweather.smsModule.presentation.recycle.RecycleBinActivity
import com.jaydippatel.liveweather.smsModule.presentation.spam.SpamBlockActivity
import com.jaydippatel.liveweather.smsModule.presentation.starred.StarredMessagesActivity
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsUiPrefs
import com.jaydippatel.liveweather.smsModule.presentation.privatevault.PinMode
import com.jaydippatel.liveweather.smsModule.presentation.privatevault.PinMsgActivity
import com.jaydippatel.liveweather.smsModule.presentation.scheduled.ScheduledMessagesActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SmsSettingsActivity : BaseActivity<ActivitySmsSettingsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySmsSettingsBinding
        get() = ActivitySmsSettingsBinding::inflate

    private val viewModel: SmsSettingsViewModel by viewModels()

    private val defaultSmsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshDefaultSms()
    }

    private val requestOverlayLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val granted = Settings.canDrawOverlays(this)
        if (!granted) {
            viewModel.setQuickOtpEnabled(false)
            bindQuickOtpSwitch(enabled = false)
        }
    }

    private val afterCallPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.READ_PHONE_STATE] == true ||
            hasAfterCallPermissions()
        if (granted) {
            viewModel.setAfterCallEnabled(true)
        } else {
            viewModel.setAfterCallEnabled(false)
            bindAfterCallSwitch(enabled = false)
            showSnackbar(getString(R.string.sms_after_call_permission_denied))
        }
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupToolbar()
        setupRows()
        observeViewModel()
        viewModel.refreshDefaultSms()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDefaultSms()
        bindColoredSwitch()
    }

    private fun setupToolbar() {
        binding.toolbar.setTitle(R.string.sms_settings_title)
    }

    private fun setupRows() {
        with(binding) {
            tvVersion.text = getString(R.string.settings_version, BuildConfig.VERSION_NAME)
            rowLanguage.setOnClickListener {
                launchActivity<LanguageActivity> {
                    putBoolean(LanguageActivity.EXTRA_RETURN_TO_SETTINGS, true)
                    putInt(LanguageActivity.EXTRA_ACCENT_COLOR_RES, R.color.sms_primary)
                    putInt(LanguageActivity.EXTRA_ACCENT_RIPPLE_COLOR_RES, R.color.sms_primary_light)
                }
            }
            rowQuickOtp.setOnClickListener { switchQuickOtp.toggle() }
            rowAfterCall.setOnClickListener { switchAfterCall.toggle() }
            rowSpam.setOnClickListener { launchActivity<SpamBlockActivity>() }
            rowBin.setOnClickListener { launchActivity<RecycleBinActivity>() }
            rowStarred.setOnClickListener { launchActivity<StarredMessagesActivity>() }
            rowDefaultSms.setOnClickListener { viewModel.onDefaultSmsClicked() }
            rowPrivate.setOnClickListener { viewModel.onPrivateVaultClicked() }
            rowArchive.setOnClickListener { launchActivity<ArchiveActivity>() }
            rowScheduled.setOnClickListener { launchActivity<ScheduledMessagesActivity>() }
            rowShare.setOnClickListener { shareApp() }
            rowRate.setOnClickListener { rateApp() }
            rowPrivacy.setOnClickListener { openPrivacyPolicy() }
            rowColored.setOnClickListener { switchColored.toggle() }
        }
        bindColoredSwitch()
    }

    private fun bindColoredSwitch() {
        val enabled = getSharedPreferences(SmsUiPrefs.NAME, MODE_PRIVATE)
            .getBoolean(SmsUiPrefs.KEY_COLORED_AVATAR, true)
        with(binding.switchColored) {
            setOnCheckedChangeListener(null)
            isChecked = enabled
            setOnCheckedChangeListener { _, isChecked ->
                getSharedPreferences(SmsUiPrefs.NAME, MODE_PRIVATE)
                    .edit()
                    .putBoolean(SmsUiPrefs.KEY_COLORED_AVATAR, isChecked)
                    .apply()
                viewModel.setColoredAvatarsEnabled(isChecked)
            }
        }
    }

    private fun bindQuickOtpSwitch(enabled: Boolean) {
        val effectiveEnabled = enabled && Settings.canDrawOverlays(this)
        with(binding.switchQuickOtp) {
            setOnCheckedChangeListener(null)
            isChecked = effectiveEnabled
            setOnCheckedChangeListener { _, isChecked ->
                viewModel.setQuickOtpEnabled(isChecked)
                if (isChecked && !Settings.canDrawOverlays(this@SmsSettingsActivity)) {
                    requestOverlayPermission()
                }
            }
        }
    }

    private fun requestOverlayPermission() {
        val packageIntent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            "package:$packageName".toUri()
        )
        try {
            requestOverlayLauncher.launch(packageIntent)
        } catch (_: Exception) {
            runCatching {
                requestOverlayLauncher.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION))
            }
        }
        lifecycleScope.launch {
            delay(400)
            if (isFinishing || isDestroyed || Settings.canDrawOverlays(this@SmsSettingsActivity)) {
                return@launch
            }
            startActivity(OverlayInstructionActivity.createIntent(this@SmsSettingsActivity))
        }
    }

    private fun bindAfterCallSwitch(enabled: Boolean) {
        val effectiveEnabled = enabled && hasAfterCallPermissions()
        with(binding.switchAfterCall) {
            setOnCheckedChangeListener(null)
            isChecked = effectiveEnabled
            setOnCheckedChangeListener { _, isChecked ->
                if (!isChecked) {
                    viewModel.setAfterCallEnabled(false)
                    return@setOnCheckedChangeListener
                }
                if (hasAfterCallPermissions()) {
                    viewModel.setAfterCallEnabled(true)
                } else {
                    binding.switchAfterCall.isChecked = false
                    afterCallPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.READ_PHONE_STATE,
                            Manifest.permission.READ_CALL_LOG
                        )
                    )
                }
            }
        }
    }

    private fun hasAfterCallPermissions(): Boolean =
        ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        binding.rowDefaultSms.isVisible = !state.isDefaultSms
                        binding.dividerDefaultSms.isVisible = !state.isDefaultSms
                        bindQuickOtpSwitch(state.quickOtpEnabled)
                        bindAfterCallSwitch(state.afterCallEnabled)
                        binding.tvDefaultSmsStatus.setText(
                            if (state.isDefaultSms) {
                                R.string.sms_settings_default_on
                            } else {
                                R.string.sms_settings_default_off
                            }
                        )
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            SmsSettingsEvent.RequestDefaultSmsRole -> requestDefaultSms()
                            is SmsSettingsEvent.OpenPrivateVault -> {
                                val mode = if (event.isPinSet) PinMode.UNLOCK else PinMode.SETUP
                                startActivity(PinMsgActivity.createIntent(this@SmsSettingsActivity, mode))
                            }
                            is SmsSettingsEvent.ShowMessage -> showToast(getString(event.messageResId))
                        }
                    }
                }
            }
        }
    }

    private fun requestDefaultSms() {
        val intent = viewModel.createDefaultSmsIntent()
        if (intent == null) {
            showToast(getString(R.string.sms_default_app_unavailable))
            return
        }
        defaultSmsLauncher.launch(intent)
    }

    private fun shareApp() {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                getString(
                    R.string.share_app_message,
                    "https://play.google.com/store/apps/details?id=$packageName"
                )
            )
        }
        startActivity(Intent.createChooser(shareIntent, getString(R.string.share_app)))
    }

    private fun rateApp() {
        if (supportFragmentManager.findFragmentByTag(RateUsDialogFragment.TAG) != null) return
        RateUsDialogFragment().show(supportFragmentManager, RateUsDialogFragment.TAG)
    }

    private fun openPrivacyPolicy() {
        val uri = getString(R.string.privacy_policy_url).toUri()
        runCatching {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        }.onFailure {
            showToast(getString(R.string.open_link_error))
        }
    }

    private fun showInProgress() {
        showToast(getString(R.string.sms_settings_in_progress))
    }
}
