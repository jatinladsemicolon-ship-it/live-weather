package com.jaydippatel.liveweather.smsModule.presentation.privatevault

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityPrivateSettingsMsgBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class PrivateSettingsMsgActivity : BaseActivity<ActivityPrivateSettingsMsgBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityPrivateSettingsMsgBinding
        get() = ActivityPrivateSettingsMsgBinding::inflate

    private val viewModel: PrivateVaultViewModel by viewModels()
    private var isRenderingSwitch = false

    override fun onCreated(savedInstanceState: Bundle?) {
        setupToolbar()
        updateBiometricVisibility()
        setupActions()
        observeViewModel()
    }

    private fun setupToolbar() {
        with(binding.toolbar) {
            setTitle(R.string.sms_private_settings_title)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            hideRightAction1()
            hideRightAction2()
        }
    }

    private fun setupActions() {
        with(binding) {
            rowChangePin.setOnClickListener {
                startActivity(PinMsgActivity.createIntent(this@PrivateSettingsMsgActivity, PinMode.CHANGE))
            }
            rowBiometric.setOnClickListener {
                switchBiometric.toggle()
            }
            switchBiometric.setOnCheckedChangeListener { _, isChecked ->
                if (isRenderingSwitch) return@setOnCheckedChangeListener
                if (isChecked && !canUseBiometrics()) {
                    isRenderingSwitch = true
                    switchBiometric.isChecked = false
                    isRenderingSwitch = false
                    showSnackbar(getString(R.string.sms_private_biometric_unavailable))
                    return@setOnCheckedChangeListener
                }
                viewModel.setBiometricEnabled(isChecked)
            }
            rowSecurityQuestion.setOnClickListener {
                startActivity(
                    SecurityQuestionMsgActivity.createIntent(
                        context = this@PrivateSettingsMsgActivity,
                        mode = SecurityQuestionMode.SETUP,
                        openVaultAfter = false
                    )
                )
            }
            rowRecoveryEmail.setOnClickListener {
                startActivity(
                    RecoveryEmailMsgActivity.createIntent(
                        context = this@PrivateSettingsMsgActivity,
                        mode = RecoveryEmailMode.EDIT
                    )
                )
            }
            rowDisableVault.setOnClickListener {
                showDisableConfirmation()
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.vaultStatus.collect { status ->
                        if (status == null) return@collect
                        with(binding) {
                            isRenderingSwitch = true
                            switchBiometric.isChecked = status.isBiometricEnabled
                            isRenderingSwitch = false

                            tvSecurityQuestionValue.text = status.securityQuestion.orEmpty()
                            tvSecurityQuestionValue.isVisible = !status.securityQuestion.isNullOrBlank()

                            tvRecoveryEmailValue.text = status.recoveryEmail.orEmpty()
                            tvRecoveryEmailValue.isVisible = !status.recoveryEmail.isNullOrBlank()
                        }
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        if (event is PrivateVaultEvent.VaultCleared) {
                            setResult(RESULT_VAULT_CLEARED)
                            finish()
                        }
                    }
                }
            }
        }
    }

    private fun updateBiometricVisibility() {
        val supported = isBiometricSupported()
        binding.rowBiometric.isVisible = supported
        binding.dividerBiometric.isVisible = supported
    }

    private fun isBiometricSupported(): Boolean {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        val result = BiometricManager.from(this).canAuthenticate(authenticators)
        return result != BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE &&
            result != BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED
    }

    private fun canUseBiometrics(): Boolean {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        return BiometricManager.from(this).canAuthenticate(authenticators) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun showDisableConfirmation() {
        GenericDialog.newInstance(
            title = getString(R.string.sms_private_disable_confirm_title),
            message = getString(R.string.sms_private_disable_confirm_message),
            positiveLabel = getString(R.string.sms_private_disable_confirm_action),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.clearVault() })
        }.show(supportFragmentManager, TAG_DISABLE_DIALOG)
    }

    companion object {
        const val RESULT_VAULT_CLEARED = 2001
        private const val TAG_DISABLE_DIALOG = "tag_private_disable_dialog"
    }
}
